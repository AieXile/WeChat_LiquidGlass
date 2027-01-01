package io.github.liuran001.mmliquidglass;

import java.io.*;
import java.nio.file.*;
import java.util.List;

public final class ReleaseArtifactPolicyTest {
    private static int n;
    private static void yes(boolean value) { n++; if (!value) throw new AssertionError("Check "+n); }
    public static void main(String[] args) throws Exception {
        yes(ReleaseArtifactPolicy.installedFile("update-v0.3.1-3-1024.part","0.3.2",false));
        yes(ReleaseArtifactPolicy.installedFile("update-0.3.2-3-1024.etag","0.3.2",false));
        yes(ReleaseArtifactPolicy.installedFile("update-v0.3.2-3-1024.apk","v0.3.2",true));
        yes(!ReleaseArtifactPolicy.installedFile("update-v0.3.3-3-1024.apk","0.3.2",true));
        yes(!ReleaseArtifactPolicy.installedFile("update-v0.3.3-3-1024.part","0.3.2",false));
        yes(!ReleaseArtifactPolicy.installedFile("update-v0.3.2-3-1024.apk","0.3.2",false));
        yes(!ReleaseArtifactPolicy.installedFile("update-v0.3.2-3-1024.part","0.3.2",true));
        yes(!ReleaseArtifactPolicy.installedFile("update-v0.3.2-3-1024.apk.bak","0.3.2",true));
        yes(!ReleaseArtifactPolicy.installedFile("update-v0.3.2-0-1024.apk","0.3.2",true));
        yes(!ReleaseArtifactPolicy.installedFile("update-v0.3.2-3-134217729.apk","0.3.2",true));
        yes(!ReleaseArtifactPolicy.installedFile("update-v0.3.2-3-1024.apk","0.3.2-beta",true));
        yes(!ReleaseArtifactPolicy.installedFile("update-v0.3.2-3-1024.apk","",true));
        Path root=Files.createTempDirectory("liquidglass-owned-fixture");
        Path parts=Files.createDirectory(root.resolve("parts")), verified=Files.createDirectory(root.resolve("verified"));
        List<Path> removed=List.of(
                parts.resolve("update-v0.3.1-3-1024.part"),
                parts.resolve("update-v0.3.1-3-1024.etag"),
                verified.resolve("update-v0.3.2-4-1024.apk"));
        List<Path> preserved=List.of(
                parts.resolve("update-v0.3.3-5-1024.part"),
                parts.resolve("update-v0.3.3-5-1024.etag"),
                verified.resolve("update-v0.3.3-5-1024.apk"),
                verified.resolve("update-v0.3.1-6-1024.apk.bak"),
                parts.resolve("update-v0.3.1-6-1024.apk"),
                verified.resolve("unrelated.apk"));
        Path innocentDir=Files.createDirectory(verified.resolve("update-v0.3.1-5-1024.apk"));
        try {
            for(Path f:removed) Files.writeString(f,"obsolete");
            for(Path f:preserved) Files.writeString(f,"preserve");
            yes(ReleaseArtifactPolicy.cleanupInstalled(parts.toFile(),verified.toFile(),"0.3.0")==0);
            yes(ReleaseArtifactPolicy.cleanupInstalled(parts.toFile(),verified.toFile(),"0.3.2")==3);
            for(Path f:removed) yes(!Files.exists(f));
            for(Path f:preserved) yes(Files.readString(f).equals("preserve"));
            yes(Files.isDirectory(innocentDir));
            yes(ReleaseArtifactPolicy.cleanupInstalled(parts.toFile(),verified.toFile(),"0.3.2")==0);
        } finally {
            for(Path f:removed) Files.deleteIfExists(f);
            for(Path f:preserved) Files.deleteIfExists(f);
            Files.delete(innocentDir);Files.delete(verified);Files.delete(parts);Files.delete(root);
        }

        yes(ReleaseArtifactPolicy.strongValidator("\"strong\""));
        yes(!ReleaseArtifactPolicy.strongValidator("W/\"weak\""));
        yes(!ReleaseArtifactPolicy.strongValidator("unquoted"));
        yes(!ReleaseArtifactPolicy.strongValidator("\"bad\r\nvalue\""));
        yes(!ReleaseArtifactPolicy.strongValidator(""));
        yes(ReleaseArtifactPolicy.corruption(new ReleaseArtifactPolicy.Integrity("digest")));
        yes(ReleaseArtifactPolicy.corruption(new AssetTransfer.Incomplete()));
        yes(ReleaseArtifactPolicy.corruption(new AssetTransfer.Oversize()));
        yes(!ReleaseArtifactPolicy.corruption(new ReleaseArtifactPolicy.Identity("signature")));
        yes(!ReleaseArtifactPolicy.corruption(new InterruptedIOException("network interrupted")));
        yes(!ReleaseArtifactPolicy.corruption(new EOFException("stream unexpectedly disconnected")));
        ReleaseArtifactPolicy.RetryBudget budget=new ReleaseArtifactPolicy.RetryBudget(1);
        yes(!budget.take(new ReleaseArtifactPolicy.Identity("wrong package"),true));
        yes(!budget.take(new AssetTransfer.Oversize(),false));
        yes(!budget.take(new IOException("network interrupted"),true));
        yes(budget.take(new ReleaseArtifactPolicy.Integrity("invalid archive"),true));
        yes(!budget.take(new AssetTransfer.Incomplete(),true));
        yes(!new ReleaseArtifactPolicy.RetryBudget(0).take(new ReleaseArtifactPolicy.Integrity("digest"),true));
        yes(new ReleaseArtifactPolicy.RetryBudget(99).take(new AssetTransfer.Oversize(),true));
        try {
            AssetTransfer.copy(new ByteArrayInputStream(new byte[]{1,2}),new ByteArrayOutputStream(),0,3,()->{},n->{});
            throw new AssertionError("truncated body allowed");
        } catch(AssetTransfer.Incomplete expected) { yes(ReleaseArtifactPolicy.corruption(expected)); }
        InputStream broken=new InputStream(){
            private boolean first=true;
            @Override public int read(){throw new UnsupportedOperationException();}
            @Override public int read(byte[] b,int off,int size)throws IOException {
                if(first){first=false;b[off]=7;return 1;}
                throw new EOFException("abrupt network read");
            }
        };
        ByteArrayOutputStream partial=new ByteArrayOutputStream();
        try { AssetTransfer.copy(broken,partial,0,3,()->{},n->{});throw new AssertionError(); }
        catch(EOFException e){yes(!ReleaseArtifactPolicy.corruption(e));yes(partial.size()==1);}
        System.out.println("ReleaseArtifactPolicy: "+n+" assertions passed");
    }
}
