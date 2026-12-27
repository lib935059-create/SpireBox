package io.spirebox.mobile;

import android.app.Activity;
import android.os.Bundle;
import android.content.Context;
import android.graphics.Color;
import android.widget.*;
import android.system.Os;
import org.json.*;
import java.io.*;
import java.nio.channels.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;

// Offline model test only. No game commands, socket, Torch, user-save access or server autostart.
public final class Sts1LabActivity extends Activity {
    TextView result; Button run;
    static final String CACHE="sts1-probe-v1"; // bump for a changed runtime or fixture pack
    static boolean busy(Context c){
        try(RandomAccessFile f=new RandomAccessFile(new File(c.getFilesDir(),"sts1lab.lock"),"rw");
            FileLock l=f.getChannel().tryLock()){return l==null;}catch(Exception e){return true;}
    }
    String report(File root)throws Exception {
        JSONObject o=new JSONObject(EngineService.read(new FileInputStream(new File(root,"probe-result.json"))));
        if(!"offline_fixture_only".equals(o.optString("scope")) || o.optBoolean("live_game",true))return "自检报告无效";
        if(!o.optBoolean("ok"))return "未通过 · "+o.optString("error","至少一项动作或分数未对齐");
        return "通过 · "+o.getInt("matched")+"/"+o.getInt("n")+" 种决策与官方样本一致（"+o.getDouble("wall_s")+" 秒）\n仅代表这台设备的离线模型计算，不代表游戏实测。";
    }
    public void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);l.setFitsSystemWindows(true);int p=(int)(getResources().getDisplayMetrics().density*20);
        l.setPadding(p,p,p,p);l.setBackgroundColor(Color.rgb(248,249,252));
        TextView h=new TextView(this);h.setTextSize(24);h.setText("塔1 · 铁甲战士模型自检");l.addView(h);
        TextView desc=new TextView(this);desc.setPadding(0,p,0,p);
        desc.setText("原版 Apotheosis pi3c10 / greedy，不启用搜索。请先在控制台准备出牌模型。自检全程离线。本页只执行离线自检，不读取存档，也不修改塔2配置。");l.addView(desc);
        result=new TextView(this); result.setTextIsSelectable(true);l.addView(result);
        File root=new File(getFilesDir(),CACHE);
        try{result.setText("上次自检："+report(root));}catch(Exception no){result.setText("本机尚未完成自检。");}
        run=new Button(this);run.setText("开始本机自检");l.addView(run);
        run.setOnClickListener(v->{run.setEnabled(false);result.setText("正在准备并运行 14 种决策样本…");new Thread(()->work(root),"pi3c10-probe").start();});
        Button back=new Button(this);back.setText("返回控制台");back.setOnClickListener(v->finish());l.addView(back);
        ScrollView sc=new ScrollView(this);sc.addView(l);setContentView(sc);
    }
    static boolean needed(String path){
        String lib="lib/python3.14/", site=lib+"site-packages/";
        if(!path.startsWith(lib))return false;
        return !path.startsWith(site)||path.startsWith(site+"numpy/")||path.startsWith(site+"numpy.libs/");
    }
    File checked(File root,String name)throws IOException{
        File f=new File(root,name);if(!f.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator))throw new IOException("运行库路径不合法");return f;
    }
    void unpack(File r,String asset,boolean core)throws Exception{
        try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(getAssets().open(asset),262144))){
            ZipEntry e;while((e=z.getNextEntry())!=null){
                String n=e.getName();if(e.isDirectory() || (core&&!needed(n)))continue;
                File d=checked(r,n);d.getParentFile().mkdirs();
                try(OutputStream o=new BufferedOutputStream(new FileOutputStream(d))){EngineService.copy(z,o);}
            }
        }
    }
    void work(File root){
        String msg;
        try(RandomAccessFile f=new RandomAccessFile(new File(getFilesDir(),"sts1lab.lock"),"rw");
            FileLock lock=f.getChannel().tryLock();
            RandomAccessFile engine=new RandomAccessFile(new File(getFilesDir(),"running.lock"),"rw");FileLock common=engine.getChannel().tryLock()){
            if(lock==null || common==null)throw new IOException("已有自检任务");
            if(Sts1LiveService.busy(this)||new RecoveryPlan(getFilesDir()).requested())throw new IOException("请先停止塔2服务");
            if(!root.isDirectory() && !root.mkdirs())throw new IOException("不能创建塔1专用目录");
            File marker=new File(root,".installed");
            if(!marker.exists()){
                unpack(root,"core.bin",true); unpack(root,"sts1lab.bin",false);
                marker.createNewFile();
            }
            Sts1Models models=new Sts1Models(Sts1LiveService.home(this));
            if(!models.verified(0))throw new IOException("请先在控制台校验出牌模型");
            File policy=new File(root,"models/pi3c10/agent.npz");
            policy.getParentFile().mkdirs();
            Files.deleteIfExists(policy.toPath());
            Os.symlink(models.raw(0).getAbsolutePath(),policy.toString());
            // Link packaged extensions afresh; Android can change nativeLibraryDir on reinstall.
            JSONObject links=new JSONObject(EngineService.read(getAssets().open("links.json")));
            for(Iterator<String> it=links.keys();it.hasNext();){
                String k=it.next(); if(!needed(k))continue;
                File d=new File(root,k), lib=new File(getApplicationInfo().nativeLibraryDir,links.getString(k));
                if(!lib.isFile())throw new IOException("运行库缺失 "+lib.getName());
                d.getParentFile().mkdirs();Files.deleteIfExists(d.toPath());Os.symlink(lib.toString(),d.toString());
            }
            Os.setenv("HOME",root.toString(),true);Os.setenv("TMPDIR",getCacheDir().toString(),true);
            Os.setenv("SB_ROOT",root.toString(),true);Os.setenv("PYTHONPATH",root.toString(),true);
            Files.deleteIfExists(new File(root,"probe-result.json").toPath());
            System.loadLibrary("spirebox");int code=EngineService.runNative();
            if(code!=0)throw new IOException("Python 运行库启动失败 "+code);
            msg=report(root);
        }catch(Throwable e){msg="自检未完成 · "+e.getClass().getSimpleName()+"："+e.getMessage();}
        final String out=msg; runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){result.setText(out);run.setText("如需重测，请返回再打开本页");}});
    }
    protected void onDestroy(){super.onDestroy();if(isFinishing())android.os.Process.killProcess(android.os.Process.myPid());}
}
