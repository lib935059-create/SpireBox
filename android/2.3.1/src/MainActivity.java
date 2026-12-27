package io.spirebox.mobile;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import android.graphics.Color;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import org.json.*;

public class MainActivity extends Activity {
    WebView web;
    FrameLayout root;
    RecoveryPlan plan;
    JSONObject catalog;
    JSONArray rows;
    File models;
    SharedPreferences prefs;
    volatile String version;
    volatile long starting,starting1;
    volatile int tower=1;
    volatile String startSession1="";
    static volatile String progress="",modelNote="";
    static volatile boolean pauseRequested=false,gettingOne=false;
    static final int PICK_ONE=38;
    Sts1Models one(){return new Sts1Models(Sts1LiveService.home(this));}
    boolean canChangeModels(){
        return tower==1&&!active()&&!Sts1LabActivity.busy(this)&&!Sts1LiveService.busy(this)
                &&!plan.requested()&&progress.isEmpty();
    }
    void jobUpdate(String title)throws IOException{
        if(pauseRequested)throw new InterruptedIOException("已暂停");
        progress=title;
    }
    void oneTask(int selected,ArrayList<Uri> input){
        if(!canChangeModels()){say("请先停止当前任务");return;}
        if(input==null&&(selected<1||selected>7))return;
        modelNote="";pauseRequested=false;gettingOne=true;progress="准备塔一模型…";
        pool.execute(()->{
            int stored=0;
            try{
                Sts1Models set=one();
                if(input==null){
                    for(int i=0;i<3;i++)if((selected&(1<<i))!=0){
                        set.fetch(i,this::jobUpdate);stored++;
                    }
                }else{
                    for(Uri u:input){
                        if(u==null||!"content".equals(u.getScheme()))throw new IOException("请选择本机文件");
                        try(InputStream in=getContentResolver().openInputStream(u)){
                            if(in==null)throw new IOException("无法打开所选文件");
                            set.accept(in,this::jobUpdate);stored++;
                        }
                    }
                }
                modelNote=stored+" 份模型已校验，可以离线使用。";
            }catch(Exception ex){
                String detail=ex.getMessage();
                modelNote=pauseRequested?"已暂停。再点下载会尝试续传。":
                    ((stored>0?"已完成 "+stored+" 份。":"")+
                    (ex instanceof IOException&&detail!=null&&detail.matches(".*[一-龥].*")?detail:"连接或读取失败，请重试或导入本地 NPZ。"));
            }finally{gettingOne=false;progress="";}
        });
    }
    static final ExecutorService pool=Executors.newSingleThreadExecutor();
    static final int PICK=30,MODNEW=31,MODOLD=32,LICENSE=33,DIAG=34;
    String pendingDiagnostic=null;
    String readAsset(String name)throws Exception{return EngineService.read(getAssets().open(name));}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        returnToGuide=b!=null&&b.getBoolean("returnToGuide",false);
        try{
            plan=new RecoveryPlan(getFilesDir());
            prefs=getSharedPreferences("settings",0);
            version=prefs.getString("version","1.9.0");
            tower=prefs.getInt("tower",1)==2?2:1;
            catalog=new JSONObject(readAsset("catalog.json"));
            rows=catalog.getJSONArray("models");
            models=new File(getFilesDir(),"models");models.mkdirs();
            root=new FrameLayout(this);
            if(Build.VERSION.SDK_INT>=35){
                root.setOnApplyWindowInsetsListener((v,ins)->{
                    android.graphics.Insets safe=ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                    v.setPadding(safe.left,safe.top,safe.right,safe.bottom);
                    return WindowInsets.CONSUMED;
                });
            }
            setContentView(root);
            buildWeb();
        }catch(Exception e){TextView t=new TextView(this);t.setText("初始化失败 "+e);setContentView(t);}
    }
    void buildWeb()throws Exception{
        WebView v=new WebView(this);
        v.setBackgroundColor(Color.rgb(248,249,252));
        WebSettings s=v.getSettings();s.setJavaScriptEnabled(true);s.setBlockNetworkLoads(true);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setDomStorageEnabled(false);
        v.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){return true;}
        });
        v.addJavascriptInterface(new Bridge(),"Box");
        root.addView(v,new FrameLayout.LayoutParams(-1,-1));
        web=v;
        v.loadDataWithBaseURL("https://spirebox.invalid/",readAsset("app.html"),"text/html","UTF-8",null);
    }
    @Override public void onStart(){
        super.onStart();
        if(web==null&&root!=null){
            try{buildWeb();}
            catch(Exception e){TextView t=new TextView(this);t.setText("页面加载失败 "+e);setContentView(t);}
        }
    }
    // 游戏在前台时系统内存很紧。服务已运行就主动释放 WebView，便于系统回收渲染进程，
    // 只保留 :engine 服务；回到本应用时会重建页面。
    @Override public void onStop(){
        super.onStop();
        if(web!=null&&(active()||Sts1LiveService.busy(this)))releaseWeb();
    }
    void releaseWeb(){
        if(web==null)return;
        try{
            web.removeJavascriptInterface("Box");
            ViewParent parent=web.getParent();
            if(parent instanceof ViewGroup)((ViewGroup)parent).removeView(web);
            web.destroy();
        }catch(Throwable ignored){}
        web=null;
    }
    public void onBackPressed(){
        if(web!=null)web.evaluateJavascript("window.homePage ? homePage() : false",value->{if(!"true".equals(value))moveTaskToBack(true);});
        else super.onBackPressed();
    }
    @Override public void onDestroy(){releaseWeb();super.onDestroy();}
    void say(String v){runOnUiThread(()->Toast.makeText(getApplicationContext(),v,Toast.LENGTH_LONG).show());}
    File file(int i)throws Exception{return new File(models,rows.getJSONObject(i).getString("name"));}
    boolean pending1(){return SystemClock.elapsedRealtime()<starting1;}
    boolean active(){return EngineService.active(this)||SystemClock.elapsedRealtime()<starting||pending1();}
    String selfCheck(){
        try{
            File p=new File(new File(getFilesDir(),Sts1LabActivity.CACHE),"probe-result.json");
            JSONObject r=new JSONObject(EngineService.read(new FileInputStream(p)));
            if("offline_fixture_only".equals(r.optString("scope"))&&!r.optBoolean("live_game",true)
                    &&r.optBoolean("ok")&&r.optInt("matched")==14&&r.optInt("n")==14)
                return "本机自检 14/14 · "+r.optDouble("wall_s")+" 秒";
            return "自检未通过；可重新检测";
        }catch(Exception e){return "本机尚未自检";}
    }
    private static final String GUIDE_SEEN="backgroundGuideSeen231",GUIDE_CHOICE="backgroundGuideChoice";
    private final String deviceFamily=BackgroundGuide.detect(Build.BRAND,Build.MANUFACTURER);
    private volatile int dozeExemption=-1;
    private volatile boolean returnToGuide;
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        out.putBoolean("returnToGuide",returnToGuide);
    }
    @Override public void onResume(){
        super.onResume();
        dozeExemption=BackgroundSettings.exemption(this);
    }
    private int guideChoice(){
        int i=prefs.getInt(GUIDE_CHOICE,0);
        return BackgroundGuide.valid(i)?i:0;
    }
    private boolean guideSeen(){
        return BackgroundGuide.alreadySeen(deviceFamily,prefs.getBoolean("backgroundGuideSeen",false),
                prefs.getBoolean(GUIDE_SEEN,false));
    }
    JSONObject common(JSONObject s)throws Exception{
        JSONArray a=new JSONArray();
        for(int i=0;i<rows.length();i++)a.put(file(i).isFile()?file(i).length():0L);
        return s.put("installed",a).put("tower",tower)
                .put("guideSeen",guideSeen()).put("returnToGuide",returnToGuide).put("deviceFamily",deviceFamily)
                .put("guideChoice",guideChoice()).put("dozeExemption",dozeExemption)
                .put("paired",new PairStore(this).load()!=null).put("selfcheck",selfCheck())
                .put("probeActive",!Sts1LiveService.busy(this)&&Sts1LabActivity.busy(this));
    }
    static String shortSts1(String m){
        if(m.contains("Fresh game menu changed before user activation"))return "确认开始前游戏状态已变化；本次未开局。";
        if(m.contains("User activation timed out"))return "等待开始自动超时；本次未开局。";
        if(m.contains("Invalid activation marker")||m.contains("Activation marker existed"))return "本次授权无效；未开局。";
        if(m.contains("Game disconnected"))return "游戏连接已断开，AI 已停止。";
        if(m.contains("agent exception"))return "本次校验异常已停止，详情见复制诊断。";
        if(m.toLowerCase(java.util.Locale.ROOT).contains("divergence"))return "游戏与模型状态不一致，已安全停止；请复制诊断。";
        if(m.contains("Canonical recovery"))return "游戏状态未能安全同步，已停止；请复制诊断。";
        if(m.contains("Open the stable main menu")||m.contains("Main menu no longer stable")||m.contains("Main menu has not settled"))return "请返回紫水晶稳定主菜单，停止后重试。";
        if(m.contains("Unable to verify")||m.contains("Cannot verify"))return "游戏档位或解锁状态无法安全确认，已停止。请复制诊断。";
        if(m.contains("等待本机游戏连接超时"))return "未能重新连接。请检查游戏与配对 MOD，然后手动启动。";
        if(m.contains("认证失败"))return "配对不匹配，请确认使用本机导出的新版通信 MOD。";
        return m;
    }
    JSONObject state()throws Exception{
        boolean live=Sts1LiveService.busy(this),pendingLive=pending1();
        boolean probe=!live&&Sts1LabActivity.busy(this);
        boolean running=EngineService.active(this);
        JSONObject s=new JSONObject();
        if(live){if(!pending1())startSession1="";starting1=0;tower=1;}
        else if(running&&!probe&&!pendingLive)tower=2;
        if(tower==1 || live || pendingLive){
            String phase="off",message="模型就绪后可启动服务，等待游戏连接。";
            boolean connected=false;int actions=0;
            try{
                JSONObject f=new JSONObject(EngineService.read(new FileInputStream(new File(Sts1LiveService.home(this),"status.json"))));
                String p=f.optString("phase");
                boolean current=startSession1.isEmpty()?live:startSession1.equals(f.optString("session"));
                if(current||(!live&&!pendingLive&&p.matches("error|ended|stopped"))){
                    phase=p;message=f.optString("message",message);actions=f.optInt("actions",0);
                    connected=live&&f.optBoolean("connected",false);
                    if(connected&&!f.isNull("floor")){
                        for(String k:new String[]{"floor","ascension","heart","hint","synced"})s.put(k,f.opt(k));
                        File modeFile=new File(Sts1LiveService.home(this),"runs/"+f.getString("session")+"/control");
                        int mode=0;
                        if(modeFile.isFile())try{mode=Integer.parseInt(EngineService.read(new FileInputStream(modeFile)).trim());}catch(Exception ignored){}
                        s.put("mode",mode);
                    }
                }
                if(!live&&!pendingLive&&!phase.matches("error|ended|stopped")){phase="off";connected=false;actions=0;}
            }catch(Exception ignored){}
            if(pendingLive&&!live){phase="preparing";message="正在启动塔1服务…";connected=false;actions=0;}
            if(probe&&!live&&!pendingLive){phase="checking";message="正在运行模型自检…";}
            String display=message;
            if("error".equals(phase)&&message.contains("agent exception")){
                JSONObject result=latestSts1Diagnostic().optJSONObject("result");
                if(result!=null&&!result.optString("last_exception_line").isEmpty())display=result.optString("last_exception_line");
            }
            return common(s.put("phase",phase).put("msg",shortSts1(display)).put("detail",message).put("running",live||pendingLive)
                .put("online",connected?1:0).put("actions",actions).put("live",live||pendingLive)
                .put("target",version).put("progress",progress).put("interrupted",plan.requested())
                .put("oneMask",one().mask()).put("oneJob",gettingOne).put("oneNote",modelNote)
                .put("modelReady",one().ready(0)));
        }
        try{s=new JSONObject(EngineService.read(new FileInputStream(new File(getFilesDir(),"status.json"))));}catch(Exception e){}
        boolean pending=!running&&SystemClock.elapsedRealtime()<starting;
        if(running){starting=0;if(!s.has("phase"))s.put("phase","loading");}
        if(!running){
            if(pending){s=new JSONObject().put("phase","loading").put("msg","正在启动服务");}
            else if(!s.optString("phase").equals("error")){
                if(s.optString("phase").matches("ready|loading"))s.put("msg","服务已中断，请检查后台权限或内存").put("phase","error");
                else s.put("phase","off");
            }
            s.put("online",0);
        }
        boolean capped=s.optString("phase").equals("error")&&s.optString("msg").contains("5 分钟内");
        s.put("recoveries",capped?plan.previousAttempts():plan.count()).put("interrupted",!running&&!pending&&plan.requested());
        s.put("running",running||pending).put("target",version).put("progress",progress);
        return common(s);
    }
    public final class Bridge {
        @JavascriptInterface public String get(){try{return state().toString();}catch(Exception e){return "{}";}}
        @JavascriptInterface public void act(String op,int i){
            runOnUiThread(()->{try{action(op,i);}catch(Exception e){say("操作失败 · "+e.getClass().getSimpleName());}});
        }
    }
    void action(String op,int i)throws Exception{
        if(tower==1&&"onePause".equals(op)){if(gettingOne)pauseRequested=true;return;}
        if(tower==1&&"oneDownload".equals(op)){oneTask(i,null);return;}
        if(tower==1&&"oneImport".equals(op)){
            if(!canChangeModels()){say("请先停止当前任务");return;}
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true),PICK_ONE);
            return;
        }
        // Settings and help stay accessible during both engines' sessions.
        if("guideChoice".equals(op)){
            if(BackgroundGuide.valid(i))prefs.edit().putInt(GUIDE_CHOICE,i).apply();
            return;
        }
        if("battery".equals(op)||"optimization".equals(op)||"appInfo".equals(op)||
                "startup".equals(op)||"guideSeen".equals(op)){
            prefs.edit().putBoolean(GUIDE_SEEN,true).apply();
            // When a running service causes onStop to release the WebView, restore just this dialog.
            returnToGuide=!"guideSeen".equals(op);
            if(returnToGuide)
                new BackgroundSettings(this).open(op,BackgroundGuide.select(deviceFamily,guideChoice()));
            return;
        }
        if("selectMode".equals(op)){
            if(active()||plan.requested()||!progress.isEmpty()){say("请先停止当前服务、自检或恢复任务");return;}
            String[] choices={"塔1 · Apotheosis","塔2 · 0.115.0","塔2 · 0.114.0"};
            int current=tower==1?0:version.equals("1.7.4")?2:1;
            new AlertDialog.Builder(this).setTitle("选择游戏与引擎")
                .setSingleChoiceItems(choices,current,(dialog,which)->{
                    if(active()||plan.requested()||!progress.isEmpty()){say("请先停止当前任务");dialog.dismiss();return;}
                    tower=which==0?1:2;
                    SharedPreferences.Editor editor=prefs.edit().putInt("tower",tower);
                    if(tower==2){String newVersion=which==2?"1.7.4":"1.9.0";
                        if(!version.equals(newVersion)){version=newVersion;new File(getFilesDir(),"status.json").delete();}
                        editor.putString("version",version);
                    }
                    editor.apply();dialog.dismiss();
                }).setNegativeButton("取消",null).show();return;
        }
        if("tower".equals(op)){
            if(i!=1&&i!=2)return;
            if(active()||plan.requested()||!progress.isEmpty()){say("请先停止当前服务、自检或恢复任务");return;}
            tower=i;prefs.edit().putInt("tower",i).apply();return;
        }
        if(("report".equals(op)||"exportdiag".equals(op))&&tower==1){
            JSONObject st=state();st.remove("installed");st.remove("progress");
            for(String k:new String[]{"msg","detail"})if(st.has(k))st.put(k,redactDiagnosticText(st.optString(k)));
            st.put("capturedMs",System.currentTimeMillis());
            ExitReport.add(this,st);st.put("diagnostic",latestSts1Diagnostic());
            String content=st.toString(1);
            if("exportdiag".equals(op)){
                pendingDiagnostic=content;
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                  .setType("application/json").putExtra(Intent.EXTRA_TITLE,"SpireBox-STS1-diagnostic.json"),DIAG);
            }else{
                ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("SpireBox 塔1",content));
                say("塔1脱敏诊断已复制，不含密钥或完整存档");
            }
            return;
        }
        if("mode".equals(op)){
            if(i<0||i>2||tower!=1||!Sts1LiveService.busy(this))return;
            JSONObject data=new JSONObject(EngineService.read(new FileInputStream(new File(Sts1LiveService.home(this),"status.json"))));
            String sid=data.optString("session");
            if(!sid.matches("[0-9a-f-]{36}")||(!startSession1.isEmpty()&&!startSession1.equals(sid))){
                say("会话已更换，请等面板刷新");return;
            }
            if(i>0&&(!data.optBoolean("connected")||!data.optBoolean("synced"))){
                say("请等待当前对局同步");return;
            }
            // The service independently checks session identity, mode and synchronization.
            startService(Sts1LiveService.control(this,sid,i));return;
        }
        if("mini".equals(op)&&tower==1){
            if(!Sts1LiveService.busy(this)){say("请先启动塔1本机服务");return;}
            try{
                JSONObject data=new JSONObject(EngineService.read(new FileInputStream(new File(Sts1LiveService.home(this),"status.json"))));
                String session=data.optString("session");
                if(!session.matches("[0-9a-f-]{36}"))throw new IOException("尚未生成会话");
                startActivity(new Intent(this,Sts1MiniActivity.class).putExtra("session",session));
            }catch(Exception e){say("服务准备中，请稍后开启小窗");}
            return;
        }
        if(Sts1LiveService.busy(this)||pending1()){
            if("stop".equals(op)){starting1=0;stopService(new Intent(this,Sts1LiveService.class));return;}
            say("塔1会话正在进行，请先停止");return;
        }
        if(tower==1){
            switch(op){
              case "pair":case "sts1live":
                if(active()||plan.requested()){say("请先停止当前服务");return;}
                startActivity(new Intent(this,Sts1LiveActivity.class));return;
              case "start":
                confirmSts1();return;
              case "stop":
                if(plan.requested()){plan.cancel();stopService(new Intent(this,EngineService.class));}
                stopService(new Intent(this,Sts1LiveService.class));return;
              case "version":case "pick":case "get":case "delete":case "mod":case "mini":
                say("请切换塔2后再管理塔2引擎");return;
            }
        }else if("sts1live".equals(op)||"pair".equals(op)||"sts1lab".equals(op)||"heart".equals(op)||"ascension".equals(op)){
            say("请先切换塔1");return;
        }
        if("sts1lab".equals(op)){
            if(!one().ready(0)){say("请先准备塔一出牌模型");return;}
            if(active() || plan.requested() || !progress.isEmpty()){say("请先停止塔2服务并等待当前任务结束");return;}
            startActivity(new Intent(this,Sts1LabActivity.class));return;
        }
        if("mini".equals(op)){
            String token=plan.target(null);
            if(token==null||!EngineService.active(this)||!"ready".equals(state().optString("phase"))){
                say("请等本机就绪后再开启小窗");return;
            }
            startActivity(new Intent(this,MiniActivity.class).putExtra("session",token));
            return;
        }
        if("report".equals(op)){
            JSONObject s=state();s.remove("installed");s.remove("progress");
            s.put("lastRecordedAttempts",plan.previousAttempts()).put("capturedMs",System.currentTimeMillis());
            try{s.put("lastWindow",new JSONObject(EngineService.read(new FileInputStream(new File(getFilesDir(),"last-mini.json")))));}catch(Exception ignored){}
            ExitReport.add(this,s);
            ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("SpireBox", "SpireBox Android 2.3.1\n"+s.toString(1)));
            say("诊断摘要已复制");return;
        }
        if("stop".equals(op)){
            starting=0;
            plan.cancel();
            stopService(new Intent(this,EngineService.class));
            new File(getFilesDir(),"status.json").delete();return;
        }
        if("mod".equals(op)||"license".equals(op)){
            boolean notice="license".equals(op);
            Intent j=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(notice?"text/plain":"application/zip").putExtra(Intent.EXTRA_TITLE,notice?"SpireBox-Notices.txt":catalog.getJSONObject("bundles").getJSONObject(version).getString("zip"));
            startActivityForResult(j,notice?LICENSE:version.equals("1.9.0")?MODNEW:MODOLD);return;
        }
        if(active()||progress.length()>0){say("请先停止服务或等待当前任务完成");return;}
        if(plan.requested()&&!"start".equals(op)){say("请先取消自动恢复，再管理版本或模型");return;}
        switch(op){
          case "version":
            if(i!=0 && i!=1){say("未知塔2版本");return;}
            version=i==1?"1.7.4":"1.9.0";
            prefs.edit().putString("version",version).apply();
            new File(getFilesDir(),"status.json").delete();break;
          case "start":
            boolean has=false;
            for(int k=0;k<rows.length();k++)if(file(k).isFile())has=true;
            if(!has){say("请先下载或导入至少一个角色");return;}
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0 && !prefs.getBoolean("asked",false)){
                prefs.edit().putBoolean("asked",true).apply();
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},88);return;
            }
            startEngine();break;
          case "pick":
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true),PICK);
            break;
          case "get":
            if(i>=0&&i<6){progress="正在连接 GitHub…";pool.execute(()->download(i));}
            break;
          case "delete":
            if(i>=0&&i<6){
                File f=file(i);
                new AlertDialog.Builder(this).setTitle("移除"+rows.getJSONObject(i).getString("label")+"模型？").setMessage("只移除本应用的副本，原始下载文件会保留。")
                 .setPositiveButton("移除",(d,w)->{if(!active()&&progress.isEmpty())say(f.delete()?"已移除":"未能移除");}).setNegativeButton("取消",null).show();
            }break;
        }
    }
    void confirmSts1(){
        if(!one().ready(0)){say("请先下载或导入出牌模型");return;}
        if(active()||plan.requested()||!progress.isEmpty()){say("请停止其他引擎、自检和恢复任务");return;}
        if(new PairStore(this).load()==null){say("首次需导出并导入配对通信 MOD");startActivity(new Intent(this,Sts1LiveActivity.class));return;}
        if(Build.VERSION.SDK_INT>=33&&!prefs.getBoolean("askedNotify",false)&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
            prefs.edit().putBoolean("askedNotify",true).apply();requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},89);say("允许通知后可快速停止服务");return;
        }
        startSts1();
    }
    void startSts1(){
        if(!one().ready(0))return;
        if(tower!=1||active()||plan.requested()||!progress.isEmpty())return;
        String key=new PairStore(this).load();
        if(!PairStore.valid(key)){say("请先完成本机配对");return;}
        try{
            startSession1=UUID.randomUUID().toString();starting1=SystemClock.elapsedRealtime()+7000;
            startForegroundService(new Intent(this,Sts1LiveService.class).setAction("start")
                .putExtra("session",startSession1).putExtra("key",key).putExtra("consent",true));
        }catch(Exception e){starting1=0;say("塔1启动失败："+e.getClass().getSimpleName());}
    }
    void startEngine(){
        if(Sts1LiveService.busy(this)){say("请先停止塔1");return;}
        if(Sts1LabActivity.busy(this)){say("塔1自检正在进行，请稍后再启动塔2");return;}
        if(active()||!progress.isEmpty())return;
        new File(getFilesDir(),"status.json").delete();
        starting=SystemClock.elapsedRealtime()+4500;
        try{
            String session=plan.begin(version);
            startForegroundService(new Intent(this,EngineService.class).putExtra("session",session));
        }
        catch(Exception e){plan.cancel();starting=0;say("启动失败 · "+e.getClass().getSimpleName());}
    }
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] grant){
        super.onRequestPermissionsResult(code,p,grant);
        if(code==88&&tower==2)startEngine();
        if(code==89&&tower==1)startSts1();
    }
    static String redactDiagnosticText(String text){
        return text.replaceAll("(?i)\\b[0-9a-f]{64,}\\b","[redacted-hex]")
            .replaceAll("(?i)(?:https?://|content://|file://)[^\\s]+","[redacted-url]")
            .replaceAll("(?i)(?:/data/|/storage/|/sdcard/|/home/|/workspace/|/tmp/|[A-Z]:[\\\\/])[^\\s,;]+","[redacted-path]");
    }
    JSONObject latestSts1Diagnostic(){
        try{
            File root=Sts1LiveService.home(this);
            JSONObject status=new JSONObject(EngineService.read(new FileInputStream(new File(root,"status.json"))));
            String session=status.optString("session");
            if(!session.matches("[0-9a-f-]{36}"))return new JSONObject().put("available",false);
            File run=new File(new File(root,"runs"),session);
            File f=new File(run,"diagnostic.json");
            if(!f.getCanonicalPath().startsWith(new File(root,"runs").getCanonicalPath()+File.separator)||
                !f.isFile()||f.length()>12000)return new JSONObject().put("available",false);
            JSONObject d=new JSONObject(EngineService.read(new FileInputStream(f)));
            if(!"local_sts1_run_diagnostic_v1".equals(d.optString("scope")))return new JSONObject().put("available",false);
            return d;
        }catch(Exception e){return new JSONObject();}
    }
    @Override public void onActivityResult(int request,int result,Intent intent){
        super.onActivityResult(request,result,intent);
        if(request==DIAG){
            String content=pendingDiagnostic;pendingDiagnostic=null;
            if(result!=RESULT_OK||intent==null||intent.getData()==null||content==null)return;
            try(OutputStream out=getContentResolver().openOutputStream(intent.getData(),"wt")){
                if(out==null)throw new IOException("无法打开输出");
                out.write(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));say("脱敏诊断已保存");
            }catch(Exception e){say("诊断导出失败");}
            return;
        }
        if(result!=RESULT_OK||intent==null)return;
        Uri uri=intent.getData();
        if(request==PICK_ONE){
            ArrayList<Uri> chosen=new ArrayList<>();
            if(intent.getClipData()!=null){
                ClipData c=intent.getClipData();
                for(int n=0;n<Math.min(3,c.getItemCount());n++)chosen.add(c.getItemAt(n).getUri());
            }else if(uri!=null)chosen.add(uri);
            if(!chosen.isEmpty())oneTask(0,chosen);
            return;
        }
        if(request==PICK){
            if(active()||!progress.isEmpty()){say("请先停止服务");return;}
            ArrayList<Uri> items=new ArrayList<>();
            if(intent.getClipData()!=null){
                ClipData d=intent.getClipData();
                for(int i=0;i<Math.min(d.getItemCount(),12);i++)items.add(d.getItemAt(i).getUri());
            }else if(uri!=null)items.add(uri);
            progress="检查文件…";
            pool.execute(()->{
                int n=0;
                try{for(Uri item:items)n+=pick(item);say(n>0?"已校验 "+n+" 份模型":"没有匹配的 SpireNet 2.2 权重");}
                catch(Exception e){say("已导入 "+n+" 份，其他文件读取失败，请选择原始 PT 文件");}
                finally{progress="";}
            });
        }else if(uri!=null&&(request==MODNEW||request==MODOLD||request==LICENSE)){
            String asset=request==LICENSE?"notices.txt":request==MODNEW?"1.9.0.bin":"1.7.4.bin";
            pool.execute(()->{try(InputStream in=getAssets().open(asset);OutputStream out=getContentResolver().openOutputStream(uri,"w")){
                 EngineService.copy(in,out);say(request==LICENSE?"声明已保存":"已导出 ZIP，请在启动器中导入");
            }catch(Exception e){say("导出失败，请检查保存位置");}});
        }
    }
    int pick(Uri uri)throws Exception{
        if(uri==null||!"content".equals(uri.getScheme()))return 0;
        try(InputStream in=getContentResolver().openInputStream(uri)){
            if(store(in,-1,0))return 1;
        }
        int count=0,total=0;
        try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(getContentResolver().openInputStream(uri)))){
            ZipEntry e;
            while((e=z.getNextEntry())!=null && ++total<=20){
                if(e.isDirectory())continue;
                if(e.getName().toLowerCase(Locale.ROOT).endsWith(".pt")){
                    if(store(z,-1,e.getSize()))count++;
                }else{
                    int skipped=0,n;byte[] b=new byte[32768];
                    while((n=z.read(b))>0){if((skipped+=n)>2097152)return count;}
                }
            }
        }
        return count;
    }
    boolean store(InputStream in,int expected,long size)throws Exception{
        if(in==null)throw new IOException();
        File tmp=new File(models,"incoming.part");
        try{
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            long got=0;int n;
            try(FileOutputStream out=new FileOutputStream(tmp)){
                byte[] b=new byte[131072];
                while((n=in.read(b))!=-1){
                    got+=n;
                    if(got>160L*1024*1024){if(in instanceof ZipInputStream)throw new IOException("oversize");return false;}
                    progress=(expected<0?"正在导入":"下载中")+"  "+got/1048576+" MB"+(size>0?" / "+size/1048576+" MB":"");
                    hash.update(b,0,n);out.write(b,0,n);
                }
            }
            StringBuilder hex=new StringBuilder();
            for(byte b:hash.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
            for(int k=0;k<6;k++)if((expected==-1||expected==k)&&hex.toString().equals(rows.getJSONObject(k).getString("sha256"))){
                android.system.Os.rename(tmp.toString(),file(k).toString());return true;
            }
            return false;
        }finally{tmp.delete();}
    }
    void download(int i){
        HttpURLConnection con=null;
        try{
            URL link=new URL("https://github.com/YuuLuo/spirenet/releases/download/v2.2/"+rows.getJSONObject(i).getString("name"));
            for(int j=0;j<6;j++){
                if(!link.getProtocol().equals("https"))throw new IOException();
                con=(HttpURLConnection)link.openConnection();
                con.setInstanceFollowRedirects(false);con.setConnectTimeout(18000);con.setReadTimeout(35000);
                int rc=con.getResponseCode();
                if(rc>=300&&rc<400){link=new URL(link,con.getHeaderField("Location"));con.disconnect();continue;}
                if(rc!=200)throw new IOException();
                try(InputStream in=new BufferedInputStream(con.getInputStream())){
                    if(!store(in,i,con.getContentLengthLong()))throw new IOException();
                }
                say("下载完成，校验通过");return;
            }
            throw new IOException();
        }catch(Exception e){say("下载或校验失败，可改用本地 PT 导入");}
        finally{if(con!=null)con.disconnect();progress="";}
    }
}
