package io.spirebox.mobile;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import android.system.Os;
import java.io.*;
import java.nio.channels.*;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.json.*;

public class EngineService extends Service {
    static volatile boolean isLoadedProcess;
    static native int runNative();
    private RandomAccessFile guard;
    private FileLock lock;
    private volatile boolean stopping;
    private boolean launched;
    private volatile boolean finished;
    final String channel="inference";
    public IBinder onBind(Intent i){return null;}
    static boolean active(Context ctx){
        try(RandomAccessFile f=new RandomAccessFile(new File(ctx.getFilesDir(),"running.lock"),"rw")){
            try(FileLock l=f.getChannel().tryLock()){return l==null;}
        }catch(Exception ex){return true;}
    }
    static String read(InputStream input)throws IOException{
        try(InputStream in=input; ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[16384]; int n;
            while((n=in.read(b))!=-1)out.write(b,0,n);
            return out.toString("UTF-8");
        }
    }
    static void copy(InputStream in,OutputStream out)throws IOException{
        byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
    }
    void status(String phase,String msg){
        try{
            File f=new File(getFilesDir(),"java.tmp");
            Files.write(f.toPath(),new JSONObject().put("phase",phase).put("msg",msg).toString().getBytes(StandardCharsets.UTF_8));
            Os.rename(f.toString(),new File(getFilesDir(),"status.json").toString());
        }catch(Exception ignored){}
    }
    private RecoveryPlan plan;
    private String session;
    private void endRequest(){
        if(session!=null && session.equals(plan.target(session)))plan.cancel();
    }
    private void fail(String why){
        finished=true;
        endRequest();
        status("error",why);
        stopSelf();
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(plan==null)plan=new RecoveryPlan(getFilesDir());
        if(intent!=null && "stop".equals(intent.getAction())){
            plan.cancel();
            stopSelf();
            return START_NOT_STICKY;
        }
        if(launched)return START_REDELIVER_INTENT;
        session=plan.target(intent==null?null:intent.getStringExtra("session"));
        if(session==null){stopSelf();return START_NOT_STICKY;}
        final String v=session.substring(0,5);
        launched=true;
        ExitReport.mark(this);
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(channel,"本机推理",NotificationManager.IMPORTANCE_LOW));
        PendingIntent home=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,EngineService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,channel).setSmallIcon(R.drawable.notify).setContentTitle("SpireBox · 本机推理")
            .setContentText("点按查看连接状态，结束游戏后可停止服务").setOngoing(true).setContentIntent(home)
            .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"停止服务",stop).build()).build();
        try{
            if(Build.VERSION.SDK_INT>=34)startForeground(42,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            else startForeground(42,n);
        }catch(Throwable t){
            fail("无法进入前台服务 · "+t.getClass().getSimpleName());
            return START_NOT_STICKY;
        }
        new Thread(null,()->prepare(v),"sb-engine",16*1024*1024).start();
        return START_REDELIVER_INTENT;
    }
    void prepare(String v){
        try{
            guard=new RandomAccessFile(new File(getFilesDir(),"running.lock"),"rw");
            long deadline=SystemClock.uptimeMillis()+1500;
            while(!stopping){
                lock=guard.getChannel().tryLock();
                if(lock!=null)break;
                if(SystemClock.uptimeMillis()>=deadline){fail("引擎锁忙，请稍后重试");return;}
                Thread.sleep(50);
            }
            if(stopping || plan.target(session)==null){stopSelf();return;}
            int count=plan.record(session,SystemClock.elapsedRealtime());
            if(count<0){fail("5 分钟内已尝试恢复 3 次。请释放内存后手动启动。");return;}
            status("loading",count==0?"正在准备本机引擎":"正在恢复本机引擎");
            if(stopping || plan.target(session)==null){stopSelf();return;}
        }catch(Exception e){
            fail("准备引擎失败 · "+e.getClass().getSimpleName());return;
        }
        isLoadedProcess=true;
        runEngine(v);
    }
    void runEngine(String v){
        try {
            File home=getFilesDir(), root=new File(home,"runtime201");
            if(!root.isDirectory()&&!root.mkdirs())throw new IOException("无法创建运行目录");
            new File(home,"stop").delete();
            File ok=new File(root,".installed");
            if(!ok.isFile()){
                status("loading","首次启动，正在解压运行环境");
                try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(getAssets().open("core.bin"),262144))){
                    ZipEntry en;
                    String base=root.getCanonicalPath()+"/";
                    while((en=z.getNextEntry())!=null){
                        File dst=new File(root,en.getName());
                        if(!dst.getCanonicalPath().startsWith(base))throw new IOException("路径异常");
                        if(en.isDirectory()){dst.mkdirs();continue;}
                        dst.getParentFile().mkdirs();
                        try(FileOutputStream out=new FileOutputStream(dst)){copy(z,out);}
                    }
                }
                ok.createNewFile();
            }
            JSONObject links=new JSONObject(read(getAssets().open("links.json")));
            Iterator<String> it=links.keys();
            while(it.hasNext()){
                String k=it.next();File link=new File(root,k),lib=new File(getApplicationInfo().nativeLibraryDir,links.getString(k));
                if(!lib.isFile())throw new IOException("缺少运行库 "+lib.getName());
                link.getParentFile().mkdirs();
                Files.deleteIfExists(link.toPath());
                Os.symlink(lib.toString(),link.toString());
            }
            try(InputStream src=getAssets().open("sb_engine.py");OutputStream out=new FileOutputStream(new File(root,"sb_engine.py"))){copy(src,out);}
            Os.setenv("HOME",home.toString(),true);
            Os.setenv("TMPDIR",getCacheDir().toString(),true);
            Os.setenv("SB_HOME",home.toString(),true);
            Os.setenv("SB_ROOT",root.toString(),true);
            Os.setenv("SB_VERSION",v,true);
            Os.setenv("PYTHONPATH",root.toString(),true);
            System.loadLibrary("spirebox");
            int rc=runNative();
            if(rc!=0)status("error","本机引擎启动异常 · "+rc);
        } catch(Throwable e){
            String s=String.valueOf(e.getMessage());
            status("error",e.getClass().getSimpleName()+" · "+s.substring(0,Math.min(155,s.length())));
        } finally {finished=true;endRequest();if(!stopping)stopSelf();}
    }
    @Override public void onDestroy(){
        stopping=true;
        isLoadedProcess=false;
        if(!finished)status("off","服务已停止");
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
        // This service runs alone in :engine. Release its native runtime on stop.
        android.os.Process.killProcess(android.os.Process.myPid());
    }
}
