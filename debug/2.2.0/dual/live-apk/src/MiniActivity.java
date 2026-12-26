package io.spirebox.mobile;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.*;
import android.util.Rational;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.Locale;
import org.json.JSONObject;

/** Lives with the inference process. Do not open running.lock here. */
public final class MiniActivity extends Activity {
    private final Handler main=new Handler(Looper.getMainLooper());
    private Meter meter;
    private LinearLayout controls;
    private boolean requested;
    private boolean open;
    private String session;
    private RecoveryPlan plan;

    public void onCreate(Bundle state){
        super.onCreate(state);
        plan=new RecoveryPlan(getFilesDir());
        session=getIntent().getStringExtra("session");
        if(session==null||plan.target(session)==null||!EngineService.isLoadedProcess){
            finish();return;
        }
        requested=state!=null;
        FrameLayout shell=new FrameLayout(this);
        shell.setBackgroundColor(0xff0c1419);
        meter=new Meter(this);
        shell.addView(meter,new FrameLayout.LayoutParams(-1,-1));
        controls=new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        addControl("返回控制台",v->finish());
        addControl("进入画中画",v->pin());
        FrameLayout.LayoutParams bar=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);
        bar.bottomMargin=Math.round(32*getResources().getDisplayMetrics().density);
        shell.addView(controls,bar);
        setContentView(shell);
        layoutMode(isInPictureInPictureMode());
    }
    void addControl(String text,View.OnClickListener action){
        Button b=new Button(this);b.setText(text);b.setTextColor(0xff92eccb);b.setOnClickListener(action);
        controls.addView(b);
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused&&!requested&&!isFinishing()&&meter!=null&&!isInPictureInPictureMode()){
            requested=true;meter.post(this::pin);
        }
    }
    void pin(){
        if(isFinishing()||isDestroyed()||isInPictureInPictureMode())return;
        if(getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)){
            try{
                PictureInPictureParams.Builder p=new PictureInPictureParams.Builder().setAspectRatio(new Rational(2,1));
                if(Build.VERSION.SDK_INT>=33)p.setTitle("SpireBox · 本机推理");
                if(enterPictureInPictureMode(p.build()))return;
            }catch(RuntimeException ignored){}
        }
        layoutMode(false);
        Toast.makeText(this,"画中画不可用，请允许画中画，或用手机自带小窗打开这个页面",Toast.LENGTH_LONG).show();
    }
    @Override public void onPictureInPictureModeChanged(boolean mini,Configuration conf){
        super.onPictureInPictureModeChanged(mini,conf);
        layoutMode(mini);
    }
    void layoutMode(boolean mini){
        if(controls!=null)controls.setVisibility(mini?View.GONE:View.VISIBLE);
        if(open)logWindow(mini?"pip":"expanded");
    }
    private String last="";
    private void logWindow(String mode){
        if(last.equals(mode))return;
        last=mode;
        try{
            JSONObject row=new JSONObject().put("mode",mode).put("timeMs",System.currentTimeMillis());
            java.nio.file.Files.write(new File(getFilesDir(),"last-mini.json").toPath(),
                row.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }catch(Exception ignored){}
    }
    @Override protected void onStart(){
        super.onStart();
        if(meter!=null){open=true;layoutMode(isInPictureInPictureMode());main.post(tick);}
    }
    @Override protected void onStop(){
        open=false;
        logWindow("hidden");
        main.removeCallbacks(tick);
        super.onStop();
    }
    private final Runnable tick=new Runnable(){
        public void run(){
            if(!open||isFinishing())return;
            if(!EngineService.isLoadedProcess||plan.target(session)==null){finish();return;}
            try(FileInputStream in=new FileInputStream(new File(getFilesDir(),"status.json"))){
                JSONObject data=new JSONObject(EngineService.read(in));
                long age=System.currentTimeMillis()/1000-data.optLong("updated");
                String phase=data.optString("phase");
                boolean ready="ready".equals(phase);
                boolean slow=ready&&age>12;
                boolean live=ready&&!slow&&data.optInt("online")>0;
                int n=data.optInt("reply");
                meter.state=slow?"状态未刷新":live?"游戏已连接":ready?"等待游戏":"error".equals(phase)?"启动失败":"正在加载";
                meter.value=live&&n>0?String.format(Locale.ROOT,"%d 次   ·   %d ms",n,data.optInt("ms")):
                    live?"等待推理":slow?"检查控制台":ready?"本机已就绪":"SpireBox";
                meter.accent=live?0xff90efc8:slow||!ready?0xfff9cb93:0xffabd8ff;
                meter.invalidate();
            }catch(Exception ignored){meter.state="读取状态中";meter.value="SpireBox";meter.invalidate();}
            main.postDelayed(this,1000);
        }
    };
    static class Meter extends View {
        String state="本机推理",value="SpireBox";
        int accent=0xff90efc8;
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        Meter(Context c){super(c);}
        protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();
            float scale=Math.min(Math.min(w/300f,h/150f),1.14f*getResources().getDisplayMetrics().density);
            if(scale<=0)return;
            c.save();c.translate((w-300*scale)/2,(h-150*scale)/2);c.scale(scale,scale);
            pen.setColor(0xff122829);c.drawRoundRect(4,4,296,146,22,22,pen);
            pen.setColor(accent);c.drawCircle(34,39,7,pen);
            pen.setTypeface(Typeface.DEFAULT_BOLD);pen.setTextSize(25);c.drawText(state,54,49,pen);
            pen.setColor(0xffe5faf0);pen.setTextSize(32);
            float tw=pen.measureText(value);if(tw>252)pen.setTextSize(32*252/tw);
            c.drawText(value,26,108,pen);
            c.restore();
        }
    }
}
