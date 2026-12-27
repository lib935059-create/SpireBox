package io.spirebox.mobile;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.regex.*;

public class GuideCheck {
    static void check(boolean result,String detail){
        if(!result)throw new AssertionError(detail);
    }
    public static void main(String[] args)throws Exception{
        String[][] cases={
            {"iQOO","vivo","vivo"},{"vivo","BBK","vivo"},{"XIAOMI","Xiaomi","xiaomi"},
            {"Redmi","Xiaomi","xiaomi"},{"POCO","Xiaomi","xiaomi"},{"Mi","unknown","xiaomi"},
            {"One Plus","OPPO","oneplus"},{"Realme","OPPO","realme"},{"OPPO","BBK","oppo"},
            {"一加","oppo","oneplus"},{"真我","","realme"},{"华为","","huawei"},
            {"HONOR","HUAWEI","honor"},{"HUAWEI","HUAWEI","huawei"},{"荣耀","Huawei","honor"},
            {"Samsung","Samsung Electronics","samsung"},{"unknown","Samsung Electronics","samsung"},
            {"MEIZU","Meizu","meizu"},{"mblu","Meizu","meizu"},{"魅蓝","魅族","meizu"},
            {"Google","Google","android"},{"motorola","Lenovo","android"},{"","OnePlus","oneplus"},
            {"unknown","Redmi","xiaomi"},{"Pixel","unknown","android"},{null,null,"android"}
        };
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        for(String[] row:cases)check(BackgroundGuide.detect(row[0],row[1]).equals(row[2]),row[0]);
        check(BackgroundGuide.select("android",2).equals("xiaomi"),"manual choice");
        for(int id:new int[]{-1,0,11,1000})check(BackgroundGuide.select("vivo",id).equals("vivo"),"fallback");
        for(String f:BackgroundGuide.FAMILIES){
            check(BackgroundGuide.alreadySeen(f,false,true),"dismiss");
            check(!BackgroundGuide.alreadySeen(f,false,false),"fresh");
            boolean old="vivo".equals(f)||"android".equals(f);
            check(BackgroundGuide.alreadySeen(f,true,false)==old,"2.3.0 migration");
        }
        String html=Files.readString(Paths.get("assets/app.html"));
        String manifest=Files.readString(Paths.get("AndroidManifest.xml"));
        Matcher option=Pattern.compile("<option value=\"([a-z]+)\"").matcher(html);
        int count=0;
        while(option.find())check(option.group(1).equals(BackgroundGuide.FAMILIES[count++]),"picker contract");
        check(count==BackgroundGuide.FAMILIES.length,"picker length");
        for(String family:BackgroundGuide.FAMILIES){
            for(String page:BackgroundGuide.startupPages(family)){
                check(manifest.contains("<package android:name=\""+page.split("/")[0]+"\""),"missing query "+page);
            }
        }
        check(!manifest.contains("QUERY_ALL_PACKAGES")&&!manifest.contains("REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"),"permissions");
        System.out.println("PASS "+cases.length+" brand and manufacturer cases, migration, picker IDs, scoped settings");
    }
}
