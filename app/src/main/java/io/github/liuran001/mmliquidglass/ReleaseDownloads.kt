package io.github.liuran001.mmliquidglass

import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.*
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection

internal enum class DownloadPhase { IDLE, DOWNLOADING, PAUSED, VERIFYING, READY, FAILED, CANCELLED }
internal data class DownloadView(
    val assetTag:String?=null,val assetName:String?=null,val totalBytes:Long=0,
    val completedBytes:Long=0,val phase:DownloadPhase=DownloadPhase.IDLE,
    val message:String?=null,val skipped:Boolean=false,val ready:Boolean=phase==DownloadPhase.READY
)
private data class ReleaseAsset(val tag:String,val name:String,val url:String,val size:Long,val id:Long,val digest:String) {
    val key get()="update-$tag-$id-$size"
}
internal object ReleaseDownloads {
    private val flow=MutableStateFlow(DownloadView())
    val state:StateFlow<DownloadView> = flow
    private val executor=Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    private var active:ReleaseAsset?=null
    private var running=false
    private var integrityRetries=0
    @Volatile private var stop=0 // pause=1, cancel=2
    private fun prefs(c:Context)=c.getSharedPreferences("releases",Context.MODE_PRIVATE)
    private fun asset(c:Context):ReleaseAsset?=runCatching {
        val tag=ReleaseCheck.available(c)?:return null
        val json=JSONObject(prefs(c).getString("apk_asset",null)?:return null)
        ReleaseAsset(tag,json.getString("name"),json.getString("browser_download_url"),
            json.getLong("size"),json.getLong("id"),if(json.isNull("digest"))"" else json.optString("digest")).takeIf{
            AssetRules.valid(it.tag,it.name,it.url,it.size,it.id,it.digest)
        }
    }.getOrNull()
    private fun part(c:Context,a:ReleaseAsset)=File(c.noBackupFilesDir,a.key+".part")
    private fun validator(c:Context,a:ReleaseAsset)=File(c.noBackupFilesDir,a.key+".etag")
    private fun verified(c:Context,a:ReleaseAsset)=File(File(c.filesDir,"verified_updates"),a.key+".apk")
    private fun skipped(c:Context,tag:String)=ReleaseNoticePolicy.containsVersion(
        prefs(c).getStringSet("skipped_tags",emptySet()),tag)
    private fun deleteFile(file:File):Boolean = !file.exists() || (file.isFile && file.delete()) || !file.exists()
    private fun discard(c:Context,a:ReleaseAsset):Boolean {
        val p=deleteFile(part(c,a)); val v=deleteFile(validator(c,a)); val f=deleteFile(verified(c,a))
        return p&&v&&f
    }
    private fun resumeBytes(c:Context,a:ReleaseAsset):Long {
        val p=part(c,a);val v=validator(c,a);val n=p.length()
        // A fully received part is still untrusted but can be re-verified without a network append.
        if(n==a.size&&p.isFile)return n
        val tag=if(v.isFile&&v.length()<=1024)runCatching{v.readText()}.getOrDefault("") else ""
        if(p.isFile&&n>0&&n<a.size&&ReleaseArtifactPolicy.strongValidator(tag))return n
        if(n>0)deleteFile(p)
        deleteFile(v)
        return 0L
    }
    @Synchronized fun cleanupInstalled(context:Context) {
        val c=context.applicationContext
        val installed=runCatching{c.packageManager.getPackageInfo(c.packageName,0).versionName}.getOrNull()?:return
        // Only filenames produced by the updater, in its two private namespaces.
        // A successful package replacement or a later launch makes <=installed versions obsolete.
        // Never prune future/unapplied versions and never delete merely because the installer was opened.
        ReleaseArtifactPolicy.cleanupInstalled(c.noBackupFilesDir,File(c.filesDir,"verified_updates"),installed)
    }
    private fun publish(c:Context,a:ReleaseAsset,phase:DownloadPhase,bytes:Long=0,msg:String?=null) {
        flow.value=DownloadView(a.tag,a.name,a.size,bytes.coerceIn(0,a.size),phase,msg,skipped(c,a.tag))
    }
    @Synchronized fun refresh(context:Context) {
        val c=context.applicationContext
        if(running)return
        cleanupInstalled(c)
        val a=asset(c)
        if(a==null){flow.value=DownloadView(assetTag=ReleaseCheck.available(c),skipped=ReleaseCheck.available(c)?.let{skipped(c,it)}==true);return}
        val final=verified(c,a)
        if(final.exists() && (!final.isFile || final.length()!=a.size)) {
            val removed=discard(c,a)
            publish(c,a,DownloadPhase.FAILED,0,if(removed)"缓存安装包大小异常，已清理。请重新下载。" else "缓存清理失败，请重试。")
            return
        }
        if(final.isFile && final.length()==a.size) {
            if(active==a && flow.value.phase==DownloadPhase.READY)return
            running=true;active=a;stop=0
            publish(c,a,DownloadPhase.VERIFYING,a.size)
            executor.execute {
                var error:String?=null
                try{verify(c,a,final)}catch(e:Exception){
                    val removed=discard(c,a)
                    error=if(!removed)"缓存清理失败，请重试。" else e.message?: "安装包校验失败，请重新下载。"
                }
                synchronized(this){
                    if(stop==2)discard(c,a)
                    running=false
                    publish(c,a,if(stop==2)DownloadPhase.CANCELLED else if(error==null)DownloadPhase.READY else DownloadPhase.FAILED,
                        if(stop==0&&error==null)a.size else 0,if(stop==2)null else error)
                    if(asset(c)!=a)refresh(c)
                }
            }
        }else {
            val n=resumeBytes(c,a)
            publish(c,a,if(n>0)DownloadPhase.PAUSED else DownloadPhase.IDLE,n)
        }
    }
    @Synchronized fun start(context:Context) {
        val c=context.applicationContext
        val a=asset(c)?:return
        if(running||skipped(c,a.tag))return
        begin(c,a,1,null)
    }
    private fun begin(c:Context,a:ReleaseAsset,retries:Int,message:String?) {
        active=a;running=true;stop=0;integrityRetries=retries
        publish(c,a,DownloadPhase.DOWNLOADING,resumeBytes(c,a),message)
        try { c.startForegroundService(Intent(c,ReleaseDownloadService::class.java)) }
        catch(e:Exception){running=false;publish(c,a,DownloadPhase.FAILED,resumeBytes(c,a),"无法启动下载服务，请重试。")}
    }
    @Synchronized internal fun runService(s:ReleaseDownloadService,startId:Int) {
        val a=active?:run{s.stopSelf();return}
        if(!running){s.stopSelf();return}
        val budget=ReleaseArtifactPolicy.RetryBudget(integrityRetries)
        val initialMessage=flow.value.message
        executor.execute {
            val c=s.applicationContext
            var phase=DownloadPhase.FAILED;var message:String?=null
            var retrying=initialMessage
            try {
                while(true) {
                    try {
                        download(c,a,retrying)
                        checkActive()
                        publish(c,a,DownloadPhase.VERIFYING,a.size,retrying)
                        val p=part(c,a)
                        verify(c,a,p)
                        checkActive()
                        val f=verified(c,a)
                        f.parentFile?.mkdirs()
                        // Both files are in the app's private filesystem. Rename is atomic, never expose a partial.
                        if(!p.renameTo(f))throw IOException("Cannot publish verified APK")
                        validator(c,a).delete()
                        phase=DownloadPhase.READY
                        break
                    } catch(e:Exception) {
                        if(ReleaseArtifactPolicy.corruption(e) || e is ReleaseArtifactPolicy.Identity) {
                            // No unsafe bytes survive any known integrity/identity failure.
                            if(!discard(c,a))
                                throw IOException("损坏缓存清理失败，请重试。",e)
                            if(budget.take(e,stop==0&&asset(c)==a&&!skipped(c,a.tag))) {
                                retrying="安装包完整性校验失败，正在从头重新下载（仅重试一次）"
                                publish(c,a,DownloadPhase.DOWNLOADING,0,retrying)
                                continue
                            }
                        }
                        throw e
                    }
                }
            } catch(e:Exception){
                phase=when(stop){1->DownloadPhase.PAUSED;2->DownloadPhase.CANCELLED;else->DownloadPhase.FAILED}
                if(phase==DownloadPhase.FAILED)message=when {
                    e is ReleaseArtifactPolicy.Identity -> e.message
                    ReleaseArtifactPolicy.corruption(e) -> "安装包完整性校验失败，已清理损坏缓存，请手动重试。"
                    else -> e.message?.take(200)?: "下载失败，请重试。"
                }
            } finally {
                main.post {
                    synchronized(this){
                        if(stop==2){discard(c,a);phase=DownloadPhase.CANCELLED}
                        else if(stop==1 && phase!=DownloadPhase.READY)phase=DownloadPhase.PAUSED
                        // Complete service teardown before allowing another explicit start.
                        s.stopForeground(Service.STOP_FOREGROUND_REMOVE);s.stopSelfResult(startId)
                        running=false
                        publish(c,a,phase,if(phase==DownloadPhase.READY)a.size else resumeBytes(c,a),message)
                        if(asset(c)!=a)refresh(c)
                    }
                }
            }
        }
    }
    @Synchronized fun pause(){if(running&&flow.value.phase==DownloadPhase.DOWNLOADING)stop=1}
    @Synchronized fun cancel(context:Context){
        if(running){stop=2;return}
        val c=context.applicationContext;val a=asset(c)?:return
        if(discard(c,a))publish(c,a,DownloadPhase.CANCELLED)
        else publish(c,a,DownloadPhase.FAILED,0,"缓存清理失败，请重试。")
    }
    @Synchronized fun skip(context:Context,tag:String) {
        if(!ReleaseVersion.valid(tag))return
        val p=prefs(context);val set=p.getStringSet("skipped_tags",emptySet()).orEmpty().toMutableSet()
        set.add(tag);p.edit().putStringSet("skipped_tags",set).apply()
        if(flow.value.assetTag==tag){flow.value=flow.value.copy(skipped=true);pause()}
        ReleaseNotifications.reconcile(context,false)
    }
    @Synchronized fun unskip(context:Context,tag:String){
        val p=prefs(context);val set=p.getStringSet("skipped_tags",emptySet()).orEmpty().toMutableSet()
        set.removeAll{ReleaseNoticePolicy.key(it)==ReleaseNoticePolicy.key(tag)}
        p.edit().putStringSet("skipped_tags",set).apply()
        if(flow.value.assetTag==tag)flow.value=flow.value.copy(skipped=false)
    }
    private fun checkActive(){if(stop!=0)throw InterruptedIOException("Stopped")}
    private fun download(c:Context,a:ReleaseAsset,retryMessage:String?){
        val p=part(c,a);val v=validator(c,a)
        val offset=resumeBytes(c,a)
        if(offset==a.size)return
        val etag=if(offset>0&&v.isFile&&v.length()<=1024)v.readText() else ""
        var address=a.url
        repeat(5){hop->
            checkActive()
            val con=URL(address).openConnection() as HttpsURLConnection
            try {
                con.instanceFollowRedirects=false;con.connectTimeout=12000;con.readTimeout=15000
                con.setRequestProperty("Accept-Encoding","identity");con.setRequestProperty("User-Agent","LiquidGlass-Android")
                if(offset>0){con.setRequestProperty("Range","bytes=$offset-");con.setRequestProperty("If-Range",etag)}
                val code=con.responseCode
                if(code in listOf(301,302,303,307,308)){
                    val next=con.getHeaderField("Location")?:throw IOException("Missing redirect")
                    if(!AssetRules.redirectAllowed(next))throw IOException("Untrusted download redirect")
                    address=next
                    return@repeat
                }
                val responseTag=con.getHeaderField("ETag").orEmpty()
                val append=code==206
                if(append && !AssetRules.validRange(con.getHeaderField("Content-Range"),offset,a.size,etag,responseTag)){
                    throw ReleaseArtifactPolicy.Integrity("Resume response validation failed")
                }
                if(code==416)throw ReleaseArtifactPolicy.Integrity("Resume offset invalid")
                if(code!=200 && code!=206)throw IOException("Download HTTP $code")
                val start=if(append)offset else 0L
                val contentLength=con.contentLengthLong
                if(contentLength>=0 && contentLength!=a.size-start)throw ReleaseArtifactPolicy.Integrity("Unexpected response length")
                if(con.contentEncoding?.let{it!="identity"}==true)throw IOException("Unexpected content encoding")
                FileOutputStream(p,append).use { out ->
                    if(ReleaseArtifactPolicy.strongValidator(responseTag)) v.writeText(responseTag) else v.delete()
                    con.inputStream.use { input->
                        var last=0L
                        AssetTransfer.copy(input,out,start,a.size,{checkActive()}){nTotal->
                            val now=SystemClock.elapsedRealtime()
                            if(now-last>=200){publish(c,a,DownloadPhase.DOWNLOADING,nTotal,retryMessage);last=now}
                        }
                    }
                    out.fd.sync()
                }
                if(p.length()!=a.size)throw ReleaseArtifactPolicy.Integrity("Incomplete APK")
                return
            }finally{con.disconnect()}
        }
        throw IOException("Too many redirects")
    }
    @Suppress("DEPRECATION")
    private fun verify(c:Context,a:ReleaseAsset,f:File){
        if(!f.isFile||f.length()!=a.size)throw ReleaseArtifactPolicy.Integrity("APK size mismatch")
        val hash=MessageDigest.getInstance("SHA-256")
        f.inputStream().use{input->
            val buf=ByteArray(65536)
            while(true){checkActive();val n=input.read(buf);if(n<0)break;hash.update(buf,0,n)}
        }
        val digest=hash.digest().joinToString(""){"%02x".format(it)}
        if(a.digest.isNotEmpty()&&!a.digest.equals("sha256:$digest",true))throw ReleaseArtifactPolicy.Integrity("APK SHA-256 mismatch")
        val pm=c.packageManager
        val flags=if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val candidate=pm.getPackageArchiveInfo(f.absolutePath,flags)?:throw ReleaseArtifactPolicy.Integrity("Invalid APK")
        val installed=pm.getPackageInfo(c.packageName,flags)
        if(candidate.packageName!=c.packageName)throw ReleaseArtifactPolicy.Identity("安装包包名不匹配，已阻止安装。")
        val cv=if(Build.VERSION.SDK_INT>=28)candidate.longVersionCode else candidate.versionCode.toLong()
        val iv=if(Build.VERSION.SDK_INT>=28)installed.longVersionCode else installed.versionCode.toLong()
        if(cv<=iv||!ReleaseVersion.newer(candidate.versionName,installed.versionName)||
            a.tag.removePrefix("v")!=candidate.versionName?.removePrefix("v"))throw ReleaseArtifactPolicy.Identity("安装包版本不匹配或不是更新版本，已阻止安装。")
        fun signers(info:android.content.pm.PackageInfo):Set<String> =
            (if(Build.VERSION.SDK_INT>=28)info.signingInfo?.apkContentsSigners else info.signatures)
                ?.map{it.toCharsString()}?.toSet().orEmpty()
        val certs=signers(candidate)
        if(!AssetRules.matchingSigners(certs,signers(installed)))throw ReleaseArtifactPolicy.Identity("更新包签名与当前安装版本不一致，已阻止安装。")
    }
    @Synchronized fun install(context:Context){
        val c=context.applicationContext;val a=asset(c)?:return
        if(running||skipped(c,a.tag)||flow.value.phase!=DownloadPhase.READY)return
        if(!c.packageManager.canRequestPackageInstalls()){
            runCatching{context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+c.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
            return // User must tap Install again after returning.
        }
        running=true;stop=0;publish(c,a,DownloadPhase.VERIFYING,a.size)
        executor.execute{
            var failure:Exception?=null
            val f=verified(c,a)
            try{verify(c,a,f)}catch(e:Exception){failure=e}
            main.post {
                synchronized(this){
                    val cancelled=stop==2
                    val removed=if(cancelled||failure!=null)discard(c,a) else true
                    val usable=failure==null&&stop==0&&asset(c)==a
                    running=false
                    // User explicitly requested installation. If local bytes are corrupt,
                    // one fresh download is permitted while the Activity remains foreground.
                    // Do not re-open the installer without the next deliberate Install tap.
                    if(!cancelled&&removed&&failure!=null&&ReleaseArtifactPolicy.corruption(failure)&&
                        asset(c)==a&&!skipped(c,a.tag)&&context is Activity&&
                        !context.isFinishing&&!context.isDestroyed&&context.hasWindowFocus()){
                        begin(c,a,0,"安装前校验发现损坏，正在重新下载。完成后请再次点击安装。")
                        return@post
                    }
                    val error=when {
                        !removed -> "缓存清理失败，请重试。"
                        failure is ReleaseArtifactPolicy.Identity -> failure.message
                        failure!=null -> "安装包校验失败，已清理缓存，请重新下载。"
                        else -> null
                    }
                    publish(c,a,if(cancelled&&removed)DownloadPhase.CANCELLED else if(usable)DownloadPhase.READY else DownloadPhase.FAILED,
                        if(usable)a.size else 0,if(cancelled&&removed)null else error)
                    if(usable && (context !is Activity || (!context.isFinishing && !context.isDestroyed)))try{
                        val uri=FileProvider.getUriForFile(c,c.packageName+".updatefiles",f)
                        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
                    }catch(e:Exception){Toast.makeText(c,"Cannot open package installer",Toast.LENGTH_LONG).show()}
                    if(asset(c)!=a)refresh(c)
                }
            }
        }
    }
}

class ReleaseFileProvider : FileProvider()

class ReleaseDownloadService:Service(){
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        val manager=getSystemService(NotificationManager::class.java)
        val channel="release_downloads"
        manager.createNotificationChannel(NotificationChannel(channel,"Release downloads",NotificationManager.IMPORTANCE_LOW))
        val launch=PendingIntent.getActivity(this,0,Intent(this,SettingsActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification=Notification.Builder(this,channel).setContentTitle("LiquidGlass")
            .setContentText("Downloading update").setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentIntent(launch).setOngoing(true).build()
        startForeground(496,notification)
        ReleaseDownloads.runService(this,startId)
        return START_NOT_STICKY
    }
}
