package io.spirebox.mobile;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.Toast;

/** Read standard Doze state only. App-specific and OEM settings are always changed by the user. */
final class BackgroundSettings {
    static int exemption(Activity a){
        try{
            PowerManager power=a.getSystemService(PowerManager.class);
            if(power!=null)return power.isIgnoringBatteryOptimizations(a.getPackageName())?1:0;
        }catch(RuntimeException unavailable){/* Unknown is separate from restricted. */}
        return -1;
    }

    private final Activity activity;
    private final Uri app;
    BackgroundSettings(Activity activity){
        this.activity=activity;
        app=Uri.fromParts("package",activity.getPackageName(),null);
    }
    private void note(String msg){Toast.makeText(activity,msg,Toast.LENGTH_LONG).show();}
    private boolean launch(Intent page){
        try{activity.startActivity(page);return true;}
        catch(RuntimeException blocked){return false;}
    }
    // Some vendor apps are not visible, not exported, or require a signature permission.
    private boolean startup(String family){
        for(String key:BackgroundGuide.startupPages(family)){
            try{
                ComponentName component=ComponentName.unflattenFromString(key);
                if(component==null)continue;
                ActivityInfo info=activity.getPackageManager().getActivityInfo(component,0);
                int system=ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP;
                if(!info.exported||!info.enabled||(info.applicationInfo.flags&system)==0)continue;
                if(info.permission!=null&&activity.checkSelfPermission(info.permission)!=PackageManager.PERMISSION_GRANTED)continue;
                if(launch(new Intent().setComponent(component)))return true;
            }catch(PackageManager.NameNotFoundException|RuntimeException unavailable){/* Next candidate. */}
        }
        return false;
    }
    void open(String action,String family){
        switch(action){
            case "battery":
                if("huawei".equals(family)||"honor".equals(family)){
                    open("startup",family);
                    return;
                }
                // Optional AOSP detail pages. Always supply this app's own package URI.
                for(String name:new String[]{"android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL",
                        "android.settings.APP_BATTERY_SETTINGS"}){
                    if(launch(new Intent(name,app).setPackage("com.android.settings")))return;
                }
                if(launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,app))){
                    note("请在应用信息里打开「电池」或「应用耗电」");return;
                }
                break;
            case "appInfo":
                if(launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,app)))return;
                break;
            case "optimization":
                if(launch(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)))return;
                if(launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,app))){
                    note("此机型未开放优化名单，请查看应用的电池设置");return;
                }
                break;
            case "startup":
                if(startup(family))return;
                if(launch(new Intent(Settings.ACTION_SETTINGS))){
                    note("请搜索「自启动」或「应用启动管理」，找到 SpireBox");return;
                }
                if(launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,app)))return;
                break;
            default:return;
        }
        if(launch(new Intent(Settings.ACTION_SETTINGS)))note("请在设置中搜索「应用耗电」或「启动管理」");
        else note("请手动打开手机设置，按后台设置指南找到 SpireBox");
    }
}
