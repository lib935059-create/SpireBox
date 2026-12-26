package io.spirebox.mobile;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.drawable.Icon;
import android.util.Rational;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.Collections;
import org.json.JSONObject;

/** User-opened PiP meter in the tower1 service process; never starts inference. */
public final class Sts1MiniActivity extends Activity {
    final Handler main=new Handler(Looper.getMainLooper());
    MiniActivity.Meter meter;LinearLayout controls;
    String session;boolean requested,open,awaiting;int mode=-1;
    boolean validSession(){return session!=null&&session.equals(Sts1LiveService.activeSession);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);session=getIntent().getStringExtra("session");
        if(!validSession()){finish();return;}
        requested=state!=null;
        FrameLayout shell=new FrameLayout(this);shell.setBackgroundColor(0xff0c1419);
        meter=new MiniActivity.Meter(this);shell.addView(meter,new FrameLayout.LayoutParams(-1,-1));
        controls=new LinearLayout(this);controls.setGravity(Gravity.CENTER);controls.setOrientation(LinearLayout.HORIZONTAL);
        add("返回控制台",v->{startActivity(new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));finish();});
        add("进入画中画",v->pin());
        add("辅助",v->change(0));add("战斗",v->change(1));add("托管",v->change(2));
        add("停止塔1",v->{stopService(new Intent(this,Sts1LiveService.class));finish();});
        FrameLayout.LayoutParams bar=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);bar.bottomMargin=Math.round(22*getResources().getDisplayMetrics().density);
        shell.addView(controls,bar);setContentView(shell);layoutMode(isInPictureInPictureMode());
    }
    Button add(String text,View.OnClickListener onClick){Button b=new Button(this);b.setText(text);b.setMinWidth(0);b.setMinimumWidth(0);b.setTextSize(13);b.setPadding(5,0,5,0);b.setTextColor(0xff92eccb);b.setOnClickListener(onClick);controls.addView(b);return b;}
    void change(int m){if(validSession())startService(Sts1LiveService.control(this,session,m));}
    PictureInPictureParams params(){
        PictureInPictureParams.Builder pp=new PictureInPictureParams.Builder().setAspectRatio(new Rational(2,1));
        if(Build.VERSION.SDK_INT>=33)pp.setTitle("SpireBox · 塔1本机推理");
        java.util.ArrayList<RemoteAction> actions=new java.util.ArrayList<>();
        if(awaiting){
            String[] names={"手动辅助","自动战斗","全程托管"};
            int[] icons={android.R.drawable.ic_media_pause,android.R.drawable.ic_media_play,android.R.drawable.ic_media_ff};
            for(int m=0;m<3;m++){
                PendingIntent pi=PendingIntent.getService(this,100+m,Sts1LiveService.control(this,session,m),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
                actions.add(new RemoteAction(Icon.createWithResource(this,icons[m]),names[m],names[m],pi));
            }
            return pp.setActions(actions).build();
        }
        PendingIntent stop=PendingIntent.getService(this,91,new Intent(this,Sts1LiveService.class).setAction("stop").setData(android.net.Uri.parse("spirebox-control://stop/"+session)).putExtra("stopSession",session),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        actions.add(new RemoteAction(Icon.createWithResource(this,android.R.drawable.ic_media_pause),"停止塔1","停止本次AI并断开",stop));
        return pp.setActions(actions).build();
    }
    void setAwaiting(boolean value){
        if(awaiting!=value){awaiting=value;if(isInPictureInPictureMode())try{setPictureInPictureParams(params());}catch(RuntimeException ignored){}}
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused&&!requested&&!isFinishing()&&meter!=null&&!isInPictureInPictureMode()){requested=true;meter.post(this::pin);}
    }
    void pin(){
        if(isFinishing()||isDestroyed()||isInPictureInPictureMode()||!validSession())return;
        if(getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE))try{
            if(enterPictureInPictureMode(params()))return;
        }catch(RuntimeException ignored){}
        layoutMode(false);
        Toast.makeText(this,"系统画中画不可用；可尝试手机自带小窗打开此页或通过常驻通知停止。",Toast.LENGTH_LONG).show();
    }
    @Override public void onPictureInPictureModeChanged(boolean mini,Configuration c){super.onPictureInPictureModeChanged(mini,c);layoutMode(mini);}
    void layoutMode(boolean mini){if(controls!=null)controls.setVisibility(mini?View.GONE:View.VISIBLE);}
    @Override protected void onStart(){super.onStart();if(meter!=null){open=true;layoutMode(isInPictureInPictureMode());main.post(tick);}}
    @Override protected void onStop(){open=false;main.removeCallbacks(tick);super.onStop();}
    final Runnable tick=new Runnable(){
        public void run(){
            if(!open||isFinishing())return;
            if(!validSession()){finish();return;}
            try{
                JSONObject s=new JSONObject(EngineService.read(new FileInputStream(new File(Sts1LiveService.home(Sts1MiniActivity.this),"status.json"))));
                if(!session.equals(s.optString("session"))){setAwaiting(false);meter.state="塔1准备中";meter.value="等待状态";}
                else{
                    String phase=s.optString("phase");boolean connected=s.optBoolean("connected",false);
                    int count=s.optInt("actions");setAwaiting(connected&&s.optBoolean("synced"));
                    switch(phase){
                      case "playing":meter.state=connected?"游戏已接入":"连接已断开";break;
                      case "starting_run":meter.state="等待新局确认";break;
                      case "awaiting_user":meter.state="等待开始自动";break;
                      case "recovering":case "repairing":meter.state="同步状态中";break;
                      case "connected":meter.state="配对已认证";break;
                      case "waiting":meter.state="等待游戏连接";break;
                      case "pair_rejected":meter.state="配对未通过";break;
                      case "closed":case "stopped":case "ended":meter.state="服务已停止";break;
                      case "error":meter.state="需要检查";break;
                      default:meter.state="塔1准备中";
                    }
                    meter.value=connected?"等待对局":"打开紫水晶";
                    if(awaiting){
                        File control=new File(Sts1LiveService.home(Sts1MiniActivity.this),"runs/"+session+"/control");
                        mode=control.isFile()?Integer.parseInt(EngineService.read(new FileInputStream(control)).trim()):0;
                        meter.state="A"+s.optInt("ascension")+" · "+s.optInt("floor")+"层 · "+new String[]{"辅助","战斗","托管"}[mode];
                        String tip=s.optString("hint");
                        meter.value=mode!=2&&!tip.isEmpty()?tip.substring(0,Math.min(tip.length(),22)):"已执行 "+count+" 次";
                    }else if(phase.equals("repairing"))meter.value="等待可读画面";
                    meter.accent=connected?0xff90efc8:0xfff9cb93;
                }
                meter.invalidate();
            }catch(Exception ignored){setAwaiting(false);meter.state="读取状态中";meter.value="塔1";meter.invalidate();}
            main.postDelayed(this,400);
        }
    };
}
