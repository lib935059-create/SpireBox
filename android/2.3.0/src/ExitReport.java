package io.spirebox.mobile;

import android.app.*;
import android.content.Context;
import android.os.Build;
import org.json.*;
import java.nio.charset.StandardCharsets;

final class ExitReport {
    static void add(Context c,JSONObject out){
        if(Build.VERSION.SDK_INT>=30){
            try{Api30.read(c,out);}catch(Exception ignored){}
        }
    }
    static void mark(Context c){
        if(Build.VERSION.SDK_INT>=30){
            try{c.getSystemService(ActivityManager.class).setProcessStateSummary("SpireBox-230".getBytes(StandardCharsets.UTF_8));}
            catch(RuntimeException ignored){}
        }
    }
    private static class Api30 {
        static void read(Context c,JSONObject out)throws Exception{
            JSONArray rows=new JSONArray();
            for(ApplicationExitInfo item:c.getSystemService(ActivityManager.class).getHistoricalProcessExitReasons(c.getPackageName(),0,24)){
                if(!(c.getPackageName()+":sts1play").equals(item.getProcessName())&&!(c.getPackageName()+":engine").equals(item.getProcessName()))continue;
                byte[] tag=item.getProcessStateSummary();
                boolean thisBuild=tag!=null&&"SpireBox-230".equals(new String(tag,StandardCharsets.UTF_8));
                int code=item.getReason();
                String name;
                switch(code){
                    case ApplicationExitInfo.REASON_LOW_MEMORY:name="LOW_MEMORY";break;
                    case ApplicationExitInfo.REASON_USER_REQUESTED:name="USER_REQUESTED";break;
                    case ApplicationExitInfo.REASON_CRASH_NATIVE:name="CRASH_NATIVE";break;
                    case ApplicationExitInfo.REASON_CRASH:name="CRASH";break;
                    case ApplicationExitInfo.REASON_ANR:name="ANR";break;
                    case ApplicationExitInfo.REASON_SIGNALED:name="SIGNALED";break;
                    case 17:name="MEMORY_LIMITER";break; // 37.2+, compile SDK 35
                    default:name="OTHER";
                }
                String desc=item.getDescription();
                if(code==ApplicationExitInfo.REASON_OTHER&&desc!=null&&desc.contains("MemoryLimiter:AnonSwap"))
                    name="MEMORY_LIMITER";
                // Keep raw system descriptions (possibly including private paths) out of exports.
                rows.put(new JSONObject().put("pid",item.getPid()).put("status",item.getStatus())
                    .put("process",item.getProcessName()).put("timeMs",item.getTimestamp()).put("reason",name)
                    .put("code",code).put("importance",item.getImportance()).put("rssKB",item.getRss())
                    .put("build",thisBuild?"230":"unmarked"));
                if(rows.length()>=4)break;
            }
            out.put("engineExitHistory",rows);
        }
    }
}
