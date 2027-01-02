package io.github.liuran001.mmliquidglass;

import java.util.HashMap;
import java.util.Map;

public final class AppearanceProtocolTest {
    private static int checks;
    private static void yes(boolean result){checks++;if(!result)throw new AssertionError("Check "+checks);}
    public static void main(String[] args) {
        yes(AppearanceProtocol.host("com.tencent.mm"));
        yes(AppearanceProtocol.host("com.tencent.mobileqq"));
        yes(!AppearanceProtocol.host("com.tencent.mm.other"));
        yes(AppearanceProtocol.index("floating_tabs")==0);
        yes(AppearanceProtocol.index("floating_chat")==1);
        yes(AppearanceProtocol.index("tab_color")==2);
        int title=AppearanceProtocol.index("title_capsule");
        yes(title==3 && AppearanceProtocol.COUNT==5);
        yes(Boolean.FALSE.equals(AppearanceProtocol.defaultValue(title)));
        yes(AppearanceProtocol.valid(title,true) && !AppearanceProtocol.valid(title,1));
        yes(!AppearanceProtocol.namespace("com.tencent.mm",title)
                .equals(AppearanceProtocol.namespace("com.tencent.mobileqq",title)));
        AppearanceProtocol.Merge migrated=AppearanceProtocol.merge(title,null,0,false,0,false);
        yes(migrated.value.equals(false) && migrated.revision==1);
        AppearanceProtocol.Merge toggle=AppearanceProtocol.merge(title,false,1,true,1,true);
        yes(toggle.value.equals(true) && toggle.revision==2 && toggle.acceptedNativeEdit);
        yes(AppearanceProtocol.acknowledge(title,true,2,true,2));
        yes(!AppearanceProtocol.merge(title,true,2,false,1,true).acceptedNativeEdit);
        int offset=AppearanceProtocol.index("home_bar_offset_dp");
        yes(offset==4 && Integer.valueOf(18).equals(AppearanceProtocol.defaultValue(offset)));
        yes(AppearanceProtocol.valid(offset,0)&&AppearanceProtocol.valid(offset,18)&&AppearanceProtocol.valid(offset,48));
        yes(!AppearanceProtocol.valid(offset,-1)&&!AppearanceProtocol.valid(offset,49));
        yes(!AppearanceProtocol.valid(offset,true)&&!AppearanceProtocol.valid(offset,"18"));
        yes(AppearanceProtocol.validSyncSize(9)&&AppearanceProtocol.validSyncSize(12)&&AppearanceProtocol.validSyncSize(15));
        yes(AppearanceProtocol.validLegacySyncSize(9)&&AppearanceProtocol.validLegacySyncSize(12)&&!AppearanceProtocol.validLegacySyncSize(15));
        yes(!AppearanceProtocol.validSyncSize(14)&&!AppearanceProtocol.validSyncSize(18));
        yes(!AppearanceProtocol.namespace("com.tencent.mm",offset).equals(AppearanceProtocol.namespace("com.tencent.mobileqq",offset)));
        AppearanceProtocol.Merge offsetEdit=AppearanceProtocol.merge(offset,18,4,7,4,true);
        yes(offsetEdit.value.equals(7)&&offsetEdit.revision==5&&offsetEdit.acceptedNativeEdit);
        yes(AppearanceProtocol.acknowledge(offset,7,5,7,5));
        yes(!AppearanceProtocol.merge(offset,7,5,18,4,true).acceptedNativeEdit);
        yes(TabGeometry.homeBottomMargin(18,3f,24,36)==66);
        yes(TabGeometry.homeBottomMargin(0,3f,24,36)==12);
        yes(TabGeometry.homeBottomMargin(48,3f,24,36)==156);
        yes(TabGeometry.homeBottomMargin(18,3f,24,0)==30);
        yes(TabGeometry.homeBottomMargin(99,3f,24,36)==66);
        yes(AppearanceProtocol.index("home_bar_height_dp")==-1);
        yes(AppearanceProtocol.index("barOffsetDp")==-1);
        yes(AppearanceProtocol.valid(0,true));
        yes(!AppearanceProtocol.valid(0,1));
        yes(!AppearanceProtocol.valid(1,"true"));
        yes(!AppearanceProtocol.valid(2,Boolean.TRUE));
        yes(!AppearanceProtocol.valid(2,0x66445566));
        yes(AppearanceProtocol.valid(2,0xff445566));
        yes(AppearanceProtocol.valid(2,0));
        yes(!AppearanceProtocol.valid(-1,true));
        Map<String,Object> states=new HashMap<>();
        String wx=AppearanceProtocol.namespace("com.tencent.mm",0);
        String qq=AppearanceProtocol.namespace("com.tencent.mobileqq",0);
        states.put(wx,false);states.put(qq,true);
        yes(!wx.equals(qq)&&states.size()==2&&states.get(wx).equals(false)&&states.get(qq).equals(true));
        yes(!AppearanceProtocol.namespace("com.tencent.mm",0).equals(AppearanceProtocol.namespace("com.tencent.mm",1)));
        AppearanceProtocol.Merge m=AppearanceProtocol.merge(0,null,0,false,0,false);
        yes(m.value.equals(false)&&m.revision==1);
        m=AppearanceProtocol.merge(0,true,1,false,0,false); // explicit standalone choice wins migration
        yes(m.value.equals(true)&&m.revision==1&&!m.acceptedNativeEdit);
        m=AppearanceProtocol.merge(1,null,0,false,0,true); // other missing key independently migrates
        yes(m.value.equals(false)&&m.revision==1&&m.acceptedNativeEdit);
        m=AppearanceProtocol.merge(0,true,3,false,3,true); // native edit with observed rev
        yes(m.value.equals(false)&&m.revision==4&&m.acceptedNativeEdit);
        m=AppearanceProtocol.merge(0,true,4,false,3,true); // offline stale edit after standalone change
        yes(m.value.equals(true)&&m.revision==4&&!m.acceptedNativeEdit);
        m=AppearanceProtocol.merge(2,0xff112233,9,0xffaabbcc,9,true);
        yes(m.value.equals(0xffaabbcc)&&m.revision==10);
        m=AppearanceProtocol.merge(2,0xff112233,9,0xff112233,9,true); // idempotent retry
        yes(m.value.equals(0xff112233)&&m.revision==9);
        yes(!AppearanceProtocol.acknowledge(0,false,4,false,3));
        yes(!AppearanceProtocol.acknowledge(0,false,4,true,4));
        yes(AppearanceProtocol.acknowledge(0,false,4,false,4));
        yes(!AppearanceProtocol.acknowledge(2,0xff112233,4,0x00112233,4));
        try {AppearanceProtocol.merge(0,null,0,1,0,true);throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}
        System.out.println("Appearance protocol passed: "+checks+" checks");
    }
}
