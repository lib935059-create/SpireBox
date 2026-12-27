package io.spirebox.mobile;

import java.util.Locale;

/** Only a family identifier is passed to the local WebView. No model or serial number. */
final class BackgroundGuide {
    // Stable IDs for saved choices and the settings picker. Keep existing positions when adding a brand.
    static final String[] FAMILIES={"auto","vivo","xiaomi","oppo","oneplus","realme",
                                    "huawei","honor","samsung","meizu","android"};
    static boolean valid(int id){return id>=0&&id<FAMILIES.length;}
    static String select(String detected,int choice){
        return valid(choice)&&choice>0 ? FAMILIES[choice] : detected;
    }
    static String detect(String brand,String manufacturer){
        String family=lookup(brand);
        return family.equals("android")?lookup(manufacturer):family;
    }
    private static String lookup(String value){
        if(value==null)return "android";
        String key=value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u4e00-\\u9fff]+","");
        if(key.startsWith("iqoo")||key.startsWith("vivo"))return "vivo";
        if(key.startsWith("xiaomi")||key.startsWith("redmi")||key.startsWith("poco")||
                key.equals("mi")||key.startsWith("小米")||key.startsWith("红米"))return "xiaomi";
        if(key.startsWith("oneplus")||key.startsWith("一加"))return "oneplus";
        if(key.startsWith("realme")||key.startsWith("真我"))return "realme";
        if(key.startsWith("oppo"))return "oppo";
        if(key.startsWith("honor")||key.startsWith("荣耀"))return "honor";
        if(key.startsWith("huawei")||key.startsWith("华为"))return "huawei";
        if(key.startsWith("samsung")||key.startsWith("三星"))return "samsung";
        if(key.startsWith("meizu")||key.startsWith("meilan")||key.startsWith("魅族")||
                key.startsWith("魅蓝")||key.equals("mblu"))return "meizu";
        return "android";
    }
    // Upgraders who previously saw generic instructions can see the new device-specific help once.
    static boolean alreadySeen(String family,boolean seenBefore,boolean seenNew){
        return seenNew||(seenBefore&&("vivo".equals(family)||"android".equals(family)));
    }
    // Optional OEM shortcuts. Never launch an activity supplied by the WebView.
    static String[] startupPages(String family){
        switch(family){
            case "vivo":return new String[]{"com.vivo.permissionmanager/.activity.BgStartUpManagerActivity"};
            case "xiaomi":return new String[]{"com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity"};
            case "huawei":return new String[]{"com.huawei.systemmanager/.startupmgr.ui.StartupNormalAppListActivity",
                    "com.huawei.systemmanager/.appcontrol.activity.StartupAppControlActivity"};
            case "honor":return new String[]{"com.hihonor.systemmanager/.startupmgr.ui.StartupNormalAppListActivity",
                    "com.huawei.systemmanager/.startupmgr.ui.StartupNormalAppListActivity"};
            case "oneplus":
            case "realme":
            case "oppo":return new String[]{
                    "com.coloros.safecenter/.permission.startup.StartupAppListActivity",
                    "com.coloros.safecenter/.startupapp.StartupAppListActivity",
                    "com.oppo.safe/.permission.startup.StartupAppListActivity"};
            default:return new String[0];
        }
    }
    private BackgroundGuide(){}
}
