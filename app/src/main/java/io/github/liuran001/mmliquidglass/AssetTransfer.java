package io.github.liuran001.mmliquidglass;

import java.io.*;

final class AssetTransfer {
    interface Check { void run() throws IOException; }
    interface Progress { void update(long bytes); }
    static final class Oversize extends IOException {
        Oversize(){super("Oversize APK");}
    }
    /** Distinguish a clean, insufficient response from a network read exception. */
    static final class Incomplete extends EOFException {
        Incomplete(){super("Incomplete APK");}
    }
    /** The caller owns streams and decides whether an HTTP response may be appended. */
    static long copy(InputStream in, OutputStream out,long offset,long size,Check check,Progress progress)
            throws IOException {
        if(offset<0||size<=0||offset>size)throw new IOException("Invalid transfer bounds");
        byte[] buffer=new byte[65536];long total=offset;
        while(true){
            check.run();
            int n=in.read(buffer);
            check.run();
            if(n<0)break;
            if(n==0)continue;
            if(n>size-total)throw new Oversize();
            out.write(buffer,0,n);total+=n;progress.update(total);
        }
        if(total!=size)throw new Incomplete();
        return total;
    }
}
