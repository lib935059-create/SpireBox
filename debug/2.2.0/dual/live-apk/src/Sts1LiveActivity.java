package io.spirebox.mobile;
import android.app.*;
import android.os.*;
import android.content.*;
import android.widget.*;
import android.graphics.Color;
import java.io.*;
import java.util.zip.*;

// Pairing guide only; actual game authorization & start live on the common dashboard.
public final class Sts1LiveActivity extends Activity {
    TextView result; Button export,revoke,companion,importPair;
    PairStore pair;
    String pendingKey=null;
    final Handler h=new Handler(Looper.getMainLooper());
    final Runnable tick=new Runnable(){public void run(){refresh();h.postDelayed(this,800);}};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);pair=new PairStore(this);
        
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setFitsSystemWindows(true);
        int p=(int)(20*getResources().getDisplayMetrics().density);l.setPadding(p,p,p,p);l.setBackgroundColor(Color.rgb(248,249,252));
        TextView title=new TextView(this);title.setTextSize(24);title.setText("塔1 · 紫水晶接入");l.addView(title);
        TextView explanation=new TextView(this);
        explanation.setText("只需首次导入两个 JAR，后续无需重新导入。配对持续有效直到卸载本应用或主动解除配对。\n"
                +"本次使用新版状态同步协议，Recover4 通信 MOD 须替换一次，不同时启用多个同 ID 的 CommunicationMod。勿分享私人配对 JAR。\n"
                +"紫水晶需支持桌面 Java 模组；原生商店版不适用。请先启动盒子，再打开游戏。"
                +"在游戏里自行开局或继续铁甲战士对局。同步完成后可通过小窗切换模式。"
                +"塔1真机接入仍待验证；桥接不会替用户解锁难度或终章，也不会覆盖现有对局。");
        l.addView(explanation);
        companion=new Button(this);companion.setText("导出 SelfStsBridge.jar（首次）");l.addView(companion);
        companion.setOnClickListener(v->document(50,"SelfStsBridge.jar"));
        export=new Button(this);export.setText("导出配对通信 MOD");l.addView(export);
        export.setOnClickListener(v->{
            pendingKey=pair.load();if(pendingKey==null)pendingKey=PairStore.generate();
            document(51,"CommunicationMod-SpireBox-Pilot213.jar");
        });
        importPair=new Button(this);importPair.setText("导入本版本已有配对文件（本机）");l.addView(importPair);
        importPair.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("沿用原配对")
            .setMessage("仅请选择本机本版本导出的 CommunicationMod-SpireBox-Pilot213.jar，旧 Recover4/V2 不兼容。仅在本机逐项校验模板后读取配对资源；不执行 JAR，不上传，不读取游戏存档。需先停止旧版服务。")
            .setNegativeButton("取消",null).setPositiveButton("选择本机文件",(d,w)->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                  .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),53)).show());
        revoke=new Button(this);revoke.setText("解除配对 / 换新密钥");l.addView(revoke);
        revoke.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("解除本机配对？")
            .setMessage("撤销后，曾导入的通信 MOD 将无法连接。下一次需生成并导入新的配对 MOD；不会删除游戏或存档。")
            .setNegativeButton("取消",null).setPositiveButton("解除配对",(d,w)->{
                if(Sts1LiveService.busy(this)){message("请先停止塔1");return;}
                if(pair.revoke()){pendingKey=null;message("已解除配对");}else message("无法解除配对");refresh();
            }).show());
        result=new TextView(this);result.setTextIsSelectable(true);l.addView(result);
        Button back=new Button(this);back.setText("返回控制台");l.addView(back);back.setOnClickListener(v->finish());
        ScrollView sc=new ScrollView(this);sc.addView(l);setContentView(sc);refresh();
    }
    void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    void document(int code,String name){
        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/java-archive").putExtra(Intent.EXTRA_TITLE,name),code);
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);/* pending key never goes to saved instance state. */}
    @Override public void onActivityResult(int code,int resultCode,Intent data){
        super.onActivityResult(code,resultCode,data);
        if(resultCode!=RESULT_OK||data==null||data.getData()==null){pendingKey=null;return;}
        if(code==53){
            if(Sts1LiveService.busy(this)||EngineService.active(this)){message("请先停止本机服务");return;}
            try(InputStream template=getAssets().open("CommunicationMod-template.jar");
                InputStream candidate=getContentResolver().openInputStream(data.getData())){
                String key=PairedJar.readMatching(template,candidate),existing=pair.load();
                if(existing!=null&&!existing.equals(key))throw new IOException("已保存另一配对，请先主动解除");
                if(!pair.save(key))throw new IOException("无法保存本机配对");
                message("本版本配对已沿用；若紫水晶已启用该新版通信 MOD，无需再次导入。");
            }catch(Exception e){message("无法沿用：旧 Recover4/V2 不兼容，请首次导出新版通信 MOD");}
            refresh();return;
        }
        try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){
            if(out==null)throw new IOException("无法打开输出");
            if(code==51){
                if(Sts1LiveService.busy(this))throw new IOException("请先停止塔1");
                if(!PairStore.valid(pendingKey))throw new IOException("页面已被系统回收，请重新导出");
                String existing=pair.load();
                if(existing!=null&&!existing.equals(pendingKey))throw new IOException("配对已变化，请重试");
                try(InputStream in=getAssets().open("CommunicationMod-template.jar")){PairedJar.write(in,out,pendingKey);}
                if(!pair.save(pendingKey))throw new IOException("无法保存设备配对");
                message("已导出。首次导入紫水晶即可，后续不用重复导入。");
            }else if(code==50){
                try(InputStream in=getAssets().open("SelfStsBridge.jar")){EngineService.copy(in,out);}
                message("已导出 SelfStsBridge");
            }
        }catch(Exception e){message("导出失败："+e.getMessage());}
        pendingKey=null;refresh();
    }
    void refresh(){
        if(export==null)return;
        boolean busy=Sts1LiveService.busy(this),paired=pair.load()!=null;
        export.setEnabled(!busy);importPair.setEnabled(!busy);revoke.setEnabled(!busy&&paired);
        export.setText(paired?"重新导出同一个配对 MOD":"生成并导出配对 MOD（首次）");
        result.setText(paired?"本机已保存配对密钥；是否真正连接请看控制台。":"尚未配对；生成并导出通信 MOD。");
    }
    @Override protected void onStart(){super.onStart();h.post(tick);}
    @Override protected void onStop(){h.removeCallbacks(tick);super.onStop();}
}
