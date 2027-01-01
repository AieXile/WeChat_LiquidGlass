package io.github.liuran001.mmliquidglass;
import java.io.*;
import java.util.Arrays;
public final class AssetTransferTest {
    public static void main(String[] args)throws Exception{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write(new byte[]{1,2});
        assert AssetTransfer.copy(new ByteArrayInputStream(new byte[]{3,4,5}),out,2,5,()->{},n->{})==5;
        assert Arrays.equals(out.toByteArray(),new byte[]{1,2,3,4,5});
        out.reset();
        try{AssetTransfer.copy(new ByteArrayInputStream(new byte[]{1,2,3}),out,0,2,()->{},n->{});assert false;}
        catch(AssetTransfer.Oversize expected){assert out.size()==0;}
        out.reset();
        try{AssetTransfer.copy(new ByteArrayInputStream(new byte[]{1,2}),out,0,3,()->{},n->{});assert false;}
        catch(EOFException expected){assert out.size()==2;}
        out.reset();
        final int[] checks={0};
        try{AssetTransfer.copy(new ByteArrayInputStream(new byte[]{1,2}),out,0,2,
                ()->{if(++checks[0]==2)throw new InterruptedIOException("pause");},n->{});assert false;}
        catch(InterruptedIOException expected){assert out.size()==0;}
        out.reset();
        assert AssetTransfer.copy(new ByteArrayInputStream(new byte[0]),out,4,4,()->{},n->{})==4;
        System.out.println("AssetTransfer: resume, overflow, partial, cancel and complete tests passed");
    }
}
