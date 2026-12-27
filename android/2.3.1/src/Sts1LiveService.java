package io.spirebox.mobile;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.system.Os;
import java.io.*;
import java.nio.channels.*;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.json.*;

public final class Sts1LiveService extends Service {
    static final String DIR="sts1-live-vD",CH="sts1-play";
    static boolean busy(Context c){
        try(RandomAccessFile f=new RandomAccessFile(new File(c.getFilesDir(),"sts1live.lock"),"rw");
            FileLock l=f.getChannel().tryLock()){return l==null;}catch(Exception e){return true;}
    }
    static File home(Context c){return new File(c.getFilesDir(),DIR);}
    volatile String session="";
    static volatile String activeSession=null;
    int ascension=0;boolean heart=false;
    volatile boolean running=false,finished=false;
    public IBinder onBind(Intent i){return null;}
    void status(String phase,String msg){
        try{
            File d=home(this);d.mkdirs();
            File tmp=new File(d,"status.java.tmp");
            Files.write(tmp.toPath(),new JSONObject().put("session",session).put("phase",phase).put("message",msg).toString().getBytes(StandardCharsets.UTF_8));
            Os.rename(tmp.toString(),new File(d,"status.json").toString());
        }catch(Exception e){}
    }
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i!=null&&"mode".equals(i.getAction())){
            if(!running){stopSelf();return START_NOT_STICKY;}
            if(session.equals(i.getStringExtra("session")))setMode(i.getIntExtra("mode",0));
            return START_STICKY;
        }
        if(i!=null&&"stop".equals(i.getAction())){
            String from=i.getStringExtra("stopSession");
            if(!running||from==null||from.equals(session))stopSelf();
            return START_NOT_STICKY;
        }
        final boolean restored=i==null;
        SharedPreferences restart=getSharedPreferences("live-restart",0);
        if(i==null && restart.getBoolean("active",false)){
            long now=SystemClock.elapsedRealtime(),start=restart.getLong("since",0);
            int count=now>=start&&now-start<300000?restart.getInt("count",0):0;
            String saved=new PairStore(this).load();
            if(count>=3||!PairStore.valid(saved)||EngineService.active(this)||Sts1LabActivity.busy(this)){
                restart.edit().clear().commit();stopSelf();return START_NOT_STICKY;
            }
            restart.edit().putLong("since",count==0?now:start).putInt("count",count+1).commit();
            i=new Intent().setAction("start").putExtra("key",saved).putExtra("session",UUID.randomUUID().toString()).putExtra("consent",true);
        }else if(i!=null && !running)restart.edit().clear().commit();
        if(i==null || !"start".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        if(running)return START_STICKY;
        String sid=i.getStringExtra("session"),key=i.getStringExtra("key");
        if(!i.getBooleanExtra("consent",false)||sid==null||!sid.matches("[0-9a-f-]{36}")||key==null||!key.matches("[0-9a-f]{64}")){stopSelf();return START_NOT_STICKY;}
        restart.edit().putBoolean("active",true).commit();ExitReport.mark(this);session=sid;running=true;activeSession=sid;
        try {
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(CH,"塔1联调",NotificationManager.IMPORTANCE_LOW));
            PendingIntent open=PendingIntent.getActivity(this,44,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
            PendingIntent stop=PendingIntent.getService(this,45,new Intent(this,Sts1LiveService.class).setAction("stop").setData(android.net.Uri.parse("spirebox-control://stop/"+session)).putExtra("stopSession",session),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n=new Notification.Builder(this,CH).setSmallIcon(R.drawable.notify).setContentTitle("SpireBox 塔1 · 本机推理")
                .setContentText("默认手动辅助 · 点击打开控制台").setOngoing(true).setContentIntent(open)
                .addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"停止塔1",stop).build()).build();
            if(Build.VERSION.SDK_INT>=34)startForeground(45,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);else startForeground(45,n);
        }catch(Throwable e){status("error","无法进入前台服务");stopSelf();return START_NOT_STICKY;}
        status("preparing","正在准备塔1本机运行环境…");
        new Thread(null,()->work(key,restored),"sts1-live",16*1024*1024).start();
        return START_STICKY;
    }
    static Intent control(Context c,String token,int mode){
        return new Intent(c,Sts1LiveService.class).setAction("mode").setData(android.net.Uri.parse("spirebox-control://mode/"+token+"/"+mode)).putExtra("session",token).putExtra("mode",mode);
    }
    void setMode(int mode){
        try{
            if(mode<0||mode>2)return;
            JSONObject data=new JSONObject(EngineService.read(new FileInputStream(new File(home(this),"status.json"))));
            if(!session.equals(data.optString("session"))||mode>0&&(!data.optBoolean("synced")||!data.optBoolean("connected")))return;
            File run=checked(home(this),"runs/"+session);
            File tmp=new File(run,"control.tmp");
            Files.write(tmp.toPath(),Integer.toString(mode).getBytes(StandardCharsets.US_ASCII));
            Os.rename(tmp.toString(),new File(run,"control").toString());
        }catch(Exception e){android.widget.Toast.makeText(this,"模式切换失败，请停止服务后重试",0).show();}
    }
    static File checked(File root,String n)throws IOException{
        File f=new File(root,n);if(!f.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator))throw new IOException("bad path");return f;
    }
    static File linkLeaf(File root,String n)throws IOException{
        File f=new File(root,n);String parent=f.getParentFile().getCanonicalPath();
        if(!parent.startsWith(root.getCanonicalPath()+File.separator))throw new IOException("bad link parent");
        return f;
    }
    void unpack(File root,String asset,boolean core)throws Exception{
        try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(getAssets().open(asset),262144))){
            ZipEntry e;while((e=z.getNextEntry())!=null){
                String n=e.getName();if(e.isDirectory()||(core&&!Sts1LabActivity.needed(n)))continue;
                File d=checked(root,n);d.getParentFile().mkdirs();
                try(OutputStream o=new BufferedOutputStream(new FileOutputStream(d))){EngineService.copy(z,o);}
            }
        }
    }
    static FileLock take(RandomAccessFile f)throws Exception{
        FileLock l=f.getChannel().tryLock();if(l==null)throw new IOException("另一引擎正在运行");return l;
    }
    void work(String key,boolean restored){
        try(RandomAccessFile own=new RandomAccessFile(new File(getFilesDir(),"sts1live.lock"),"rw");FileLock live=take(own);
            RandomAccessFile other=new RandomAccessFile(new File(getFilesDir(),"running.lock"),"rw");FileLock engine=take(other);
            RandomAccessFile test=new RandomAccessFile(new File(getFilesDir(),"sts1lab.lock"),"rw");FileLock probe=take(test)){
            if(new RecoveryPlan(getFilesDir()).requested())throw new IOException("请取消塔2自动恢复");
            status("preparing","正在准备塔1独立运行环境（首次需解压）…");
            File root=home(this);root.mkdirs();
            Sts1Models data=new Sts1Models(root);
            if(!data.verified(0))throw new IOException("请到塔一模型页重新下载或导入出牌模型");
            File marker=new File(root,".installed230");
            if(!marker.exists()){
                if(!new File(root,".installed").exists())unpack(root,"core.bin",true);
                unpack(root,"sts1lab.bin",false);unpack(root,"sts1live.bin",false);marker.createNewFile();
            }
            JSONObject links=new JSONObject(EngineService.read(getAssets().open("links.json")));
            for(Iterator<String> it=links.keys();it.hasNext();){
                String k=it.next();if(!Sts1LabActivity.needed(k))continue;
                File d=linkLeaf(root,k),lib=new File(getApplicationInfo().nativeLibraryDir,links.getString(k));
                if(!lib.isFile())throw new IOException("运行库缺失 "+lib.getName());
                d.getParentFile().mkdirs();Files.deleteIfExists(d.toPath());Os.symlink(lib.toString(),d.toString());
            }
            File nativeLib=new File(getApplicationInfo().nativeLibraryDir,"libstsenv_native.so");
            if(!nativeLib.isFile())throw new IOException("缺少安卓塔1原生编码器");
            File nativeModule=linkLeaf(root,"sts_env/_native.abi3.so");
            Files.deleteIfExists(nativeModule.toPath());Os.symlink(nativeLib.toString(),nativeModule.toString());
            Os.setenv("HOME",root.toString(),true);Os.setenv("TMPDIR",getCacheDir().toString(),true);
            Os.setenv("SB_ROOT",root.toString(),true);Os.setenv("PYTHONPATH",root.toString(),true);
            Os.setenv("SB_STS1_RESTORED",restored?"1":"0",true);
            Os.setenv("SB_SESSION",session,true);Os.setenv("SB_PAIR_KEY",key,true);
            System.loadLibrary("spirebox");int rc=EngineService.runNative();
            if(rc!=0)status("error","本机 Python 运行结束，错误码 "+rc);
        }catch(Throwable e){status("error",e.getClass().getSimpleName()+": "+e.getMessage());}
        finally{finished=true;stopSelf();}
    }
    @Override public void onDestroy(){
        activeSession=null;getSharedPreferences("live-restart",0).edit().clear().commit();
        if(!finished)status("stopped","手动停止或服务被系统终止");
        stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
        android.os.Process.killProcess(android.os.Process.myPid());
    }
}
