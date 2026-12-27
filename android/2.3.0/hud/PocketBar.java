package communicationmod.loopback;
import java.lang.reflect.*;

import basemod.BaseMod;
import basemod.interfaces.ISubscriber;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.helpers.FontHelper;
import com.megacrit.cardcrawl.helpers.ImageMaster;
import com.megacrit.cardcrawl.helpers.input.InputHelper;
import communicationmod.CommandExecutor;

// CommunicationMod calls tick on the game thread in receivePostUpdate.
// Add only PRE update + render listeners here. Never modify the active list.
final class PocketBar implements InvocationHandler {
    private static final PocketBar BAR=new PocketBar();
    private static final String BASE="com.megacrit.cardcrawl.";
    private final HintChannel hints=new HintChannel();
    private boolean installed,local,online,painted;
    private SocketProcess peer;
    private long next,reportAt,retryAt;
    private String note="",last="",pendingLocal;
    private BitmapFont font;
    private Texture pixel;
    private static final int MAIN=1,DECK=2,WIN=3,DETAIL=1,SETTINGS=2;
    private static final float WIDTH=616,HEADER=78,CONTROLS=306,MINI=436;
    private static final String[] MODES={"手动辅助","自动战斗","自动选牌","战斗选牌","自动路线","战斗路线","选牌路线","全程托管"};
    private static final String[] TASKS={"战斗","选牌","路线"};
    private static final String[] SIZES={"标准","大号","特大"},SPEEDS={"慢速","正常","快速"};
    private static final String[] TABS={"近期","牌组","随机","状态"};
    private static final float[] ZOOMS={.88f,1f,1.17f};
    private static Color rgb(int hex){return new Color(((hex>>16)&255)/255f,((hex>>8)&255)/255f,(hex&255)/255f,1f);}
    private Color ink,gold,white,green,muted,amber,edge,track,on,onText,strip,shade,alert,dim,accent;
    private boolean folded,deckOpen,winFolded;
    // One surface, one hit box, one anchor. Preserve the separate windows' preferences.
    private static final float GROUP_WIDTH=496,SUMMARY=72;
    private static final int FORECAST=3,PACK=4;
    private boolean joined=true,compact=true;
    private float groupLeft=-1,groupTop=-1;
    private boolean grouped(){return joined&&online;}
    private float summaryY(){return compact?HEADER:CONTROLS;}
    private float deckStart(){return mw-(compact?181:220);}
    private float detailY(){return grouped()?summaryY()+SUMMARY:CONTROLS;}
    private volatile boolean showWin=true;
    private float wx,wy,ww,wh,winLeft=-1,winTop=-1;
    private String winRaw=null,winTitle="",winNumber="",winContext="",winSource="",winMessage="";
    private int[] values=new int[0];
    static boolean winEnabled(){return BAR.showWin;}
    private boolean showCard(){return online&&showWin&&!peer.winData.isEmpty();}
    private int pane,tab,page,deckPage,total,zoom=1,pace=1,front=MAIN;
    private String deckRaw="",trace="等待标记";
    private String[] cards={};
    private int want=-1,rememberGlow=7;
    private long requestAt,flashUntil;
    private String flash="";
    private float mainLeft=-1,mainTop=-1,deckRight=-1,deckTop=-1;
    private Object prefs;
    private boolean prefTried;
    private int owner,downAction,downMask;
    private boolean moved;
    private float downX,downY,originX,originY,downW,downH;
    private long downAt;
    private float scrW,scrH,base,scale,mx,my,mw,mh,dx,dy,dw,dh;
    private float left,top;
    private SpriteBatch batch;
    private Object measure;
    private boolean basicMeasure;
    private float cell;
    static boolean connected(){return BAR.installed&&BAR.online;}
    static void tick(Process p){
        try{
            if(!BAR.installed){
                long now=System.nanoTime();
                if(BAR.retryAt!=0 && now-BAR.retryAt<0)return;
                BAR.retryAt=now+2000000000L;
                BAR.install();
                BAR.installed=true;
                System.err.println("SpireBox HUD 2.2.8: subscribed");
            }
            SocketProcess current=p instanceof SocketProcess&&p.isAlive()?(SocketProcess)p:null;
            if(BAR.peer!=current){
                BAR.peer=current;BAR.online=current!=null;
                BAR.pendingLocal=null;BAR.tab=BAR.page=BAR.pane=0;BAR.pace=1;
                BAR.local=false;BAR.note="";BAR.last="";BAR.want=-1;BAR.flash="";
                BAR.winRaw=null;BAR.deckRaw="";BAR.cards=new String[0];BAR.total=BAR.deckPage=0;BAR.owner=0;
                if(current!=null)for(int i=0;i<3;i++)current.glow[i]=(BAR.rememberGlow&(1<<i))!=0;
            }
            if(BAR.local&&!BAR.online&&System.nanoTime()>BAR.next){
                BAR.next=System.nanoTime()+450000000L;
                if(!CommandExecutor.isInDungeon())return;
                String[] result;
                try{result=Pocket.read();}catch(Exception e){result=null;}
                BAR.note=result==null?"等待可分析的局面":result[1];
                String mark=result==null?"0~~~clear~":result[0];
                if(result!=null||!mark.equals(BAR.last))BAR.pendingLocal=mark;
                BAR.last=mark;
            }
        }catch(Exception|LinkageError e){BAR.report(BAR.installed?"tick":"subscribe",e);}
    }
    private void report(String stage,Throwable error){
        long now=System.nanoTime();
        if(reportAt!=0 && now-reportAt<0)return;
        reportAt=now+5000000000L;
        System.err.println("SpireBox HUD 2.2.8 "+stage+": "+error);
    }
    private void install() throws Exception{
        Class<?> render,pre=Class.forName("basemod.interfaces.PreUpdateSubscriber");
        try{render=Class.forName("basemod.interfaces.PostRenderSubscriber");}
        catch(ClassNotFoundException ignored){render=Class.forName("basemod.interfaces.RenderSubscriber");}
        ink=rgb(0x0B1A25);strip=rgb(0x112937);edge=rgb(0x436473);track=rgb(0x203847);
        gold=rgb(0xFFDA91);amber=rgb(0xFFD07A);white=rgb(0xF3F8FC);green=rgb(0x61F7CD);
        muted=rgb(0xBFCDDA);on=rgb(0x136256);onText=rgb(0xAAFFE5);alert=rgb(0xFFBCA9);
        accent=rgb(0x2B9980);dim=rgb(0x08151E);shade=new Color(.012f,.028f,.041f,.56f);
        readPrefs();
        Object proxy=Proxy.newProxyInstance(render.getClassLoader(),new Class<?>[]{render,pre},this);
        BaseMod.subscribe((ISubscriber)proxy);
    }
    private void rect(SpriteBatch b,Color c,float x,float y,float w,float h){
        b.setColor(c);b.draw(pixel,x,y,w,h);
    }
    private static Object field(Object obj,String name)throws Exception{
        Class<?> type=obj instanceof Class?(Class<?>)obj:obj.getClass();
        while(type!=null){
            try{Field f=type.getDeclaredField(name);f.setAccessible(true);return f.get(obj instanceof Class?null:obj);}
            catch(NoSuchFieldException e){type=type.getSuperclass();}
        }
        throw new NoSuchFieldException(name);
    }
    private static float val(Object o,String k)throws Exception{return ((Number)field(o,k)).floatValue();}
    private void outline(SpriteBatch b,float cx,float cy,float w,float h,float s,Color c)throws Exception{
        if(!(w>0&&h>0))return;
        float t=5*s,x=cx-w/2-t,y=cy-h/2-t;
        rect(b,c,x,y,w+2*t,t);rect(b,c,x,y+h+t,w+2*t,t);
        rect(b,c,x,y,t,h+2*t);rect(b,c,x+w+t,y,t,h+2*t);
        for(int i=0;i<4;i++)rect(b,c,cx-(20-i*5)*s,y+h+3*t+i*t,(40-10*i)*s,t);
        b.setColor(white);
    }
    private void frame(SpriteBatch b,Object obj,float scale,boolean card)throws Exception{
        Object hb=field(obj,"hb");
        float w=val(hb,"width"),h=val(hb,"height"),cx=val(hb,"cX"),cy=val(hb,"cY");
        if(card){
            cx=val(obj,"current_x");cy=val(obj,"current_y");
            float size=val(obj,"drawScale");
            w=val(obj,"IMG_WIDTH")*size;h=val(obj,"IMG_HEIGHT")*size;
        }
        outline(b,cx,cy,Math.max(w,48*scale),Math.max(h,38*scale),scale,green);
    }
    private void mark(SpriteBatch b,float scale){
        String packet=peer.packet;
        if(packet.isEmpty()||System.nanoTime()-peer.markTime>4000000000L){trace="等待标记";return;}
        try{
            int cat=Integer.parseInt(peer.panel[6]);
            if(!peer.glow[cat]){trace="高亮已关";return;}
            String[] fields=packet.split("~",-1);
            if(fields.length!=5||fields[3].equals("clear")){trace="暂无目标";return;}
            String[] cmd=fields[3].split(" ");
            Class<?> d=Class.forName(BASE+"dungeons.AbstractDungeon"),u=Class.forName("communicationmod.ChoiceScreenUtils");
            String screen=String.valueOf(u.getMethod("getCurrentChoiceType").invoke(null));
            if(!fields[1].equalsIgnoreCase(screen)||!fields[0].equals(String.valueOf(field(d,"floorNum")))){trace="等待同步";return;}
            trace="定位中";
            try{
                Class<?> advisor=Class.forName("selfsts.bridge.Advisor");
                if(Boolean.TRUE.equals(field(advisor,"visible"))){
                    java.util.List<?> spots=(java.util.List<?>)field(advisor,"spots");
                    for(Object spot:spots){
                        Object card=field(spot,"card");
                        if(card!=null)frame(b,card,scale,true);
                        else outline(b,val(spot,"cx"),val(spot,"cy"),val(spot,"w"),val(spot,"h"),scale,green);
                    }
                    if(!spots.isEmpty()){trace="已标记";return;}
                }
            }catch(Exception|LinkageError ignored){}
            if(cmd[0].equals("choose")){
                int i=Integer.parseInt(cmd[1]);Object choices;
                if(screen.equals("MAP"))choices=u.getMethod("getMapScreenNodeChoices").invoke(null);
                else if(screen.equals("EVENT"))choices=u.getMethod("getActiveEventButtons").invoke(null);
                else if(screen.equals("CARD_REWARD"))choices=field(field(d,"cardRewardScreen"),"rewardGroup");
                else return;
                frame(b,((java.util.List<?>)choices).get(i),scale,screen.equals("CARD_REWARD"));
            }else if(cmd[0].equals("play")){
                java.util.List<?> hand=(java.util.List<?>)field(field(field(d,"player"),"hand"),"group");
                int i=Integer.parseInt(cmd[1])-1;
                Object card=hand.get(i);
                String[] ids=fields[2].split(",");
                if(ids.length!=hand.size()||!ids[i].equalsIgnoreCase(String.valueOf(field(card,"uuid"))))return;
                frame(b,card,scale,true);
                if(cmd.length>2&&Integer.parseInt(cmd[2])>=0){
                    Object monsters=d.getMethod("getMonsters").invoke(null);
                    frame(b,((java.util.List<?>)field(monsters,"monsters")).get(Integer.parseInt(cmd[2])),scale,false);
                }
            }else return;
            trace="直接标记";
        }catch(Exception|LinkageError e){trace="未定位";}
    }
    private void deck(){
        if(deckRaw.equals(peer.panel[3]))return;
        deckRaw=peer.panel[3];cards=deckRaw.isEmpty()?new String[0]:deckRaw.split(";");
        total=0;deckPage=0;
        for(String card:cards)try{total+=Integer.parseInt(card.substring(card.lastIndexOf('×')+1));}catch(Exception ignored){total++;}
    }
    // Locally remember the view only. Auto-play is always confirmed by the live engine.
    private static float clamp(float x,float lo,float hi){return Math.max(lo,Math.min(hi,x));}
    private float savedCoord(String s){
        float x=Float.parseFloat(s);
        return x>=0&&x<=1?x:-1;
    }
    private void readPrefs(){
        if(prefTried)return;
        prefTried=true;
        try{
            com.evacipated.cardcrawl.modthespire.lib.SpireConfig p=
                new com.evacipated.cardcrawl.modthespire.lib.SpireConfig("SpireBox","tower1-hud",new java.util.Properties());
            prefs=p;
            String group=p.getString("joined1");
            if(group!=null&&group.length()<96){
                try{
                    String[] g=group.split(",",-1);
                    if(g.length==4&&g[0].matches("[01]")&&g[1].matches("[01]")){
                        float gx=savedCoord(g[2]),gy=savedCoord(g[3]);
                        joined=g[0].equals("1");compact=g[1].equals("1");
                        groupLeft=gx;groupTop=gy;
                    }
                }catch(NumberFormatException bad){/* Keep pre-upgrade coordinates as a fallback. */}
            }
            String w=p.getString("heart1");
            if(w!=null&&w.length()<90){
                try{
                    String[] v=w.split(",");
                    if(v.length==4){
                        winLeft=savedCoord(v[0]);winTop=savedCoord(v[1]);
                        winFolded="1".equals(v[2]);showWin=!"0".equals(v[3]);
                    }
                }catch(NumberFormatException invalid){winLeft=winTop=-1;}
            }
            String raw=p.getString("layout1");
            if(raw==null||raw.length()>180)return;
            String[] a=raw.split(",");
            if(a.length!=8||!a[4].matches("[012]")||!a[7].matches("[0-7]"))return;
            mainLeft=savedCoord(a[0]);mainTop=savedCoord(a[1]);deckRight=savedCoord(a[2]);deckTop=savedCoord(a[3]);
            zoom=Integer.parseInt(a[4]);folded="1".equals(a[5]);deckOpen="1".equals(a[6]);rememberGlow=Integer.parseInt(a[7]);
        }catch(Exception|LinkageError ignored){/* Some launchers have read-only mod settings. */}
    }
    private void savePrefs(){
        if(prefs==null)return;
        try{
            com.evacipated.cardcrawl.modthespire.lib.SpireConfig p=(com.evacipated.cardcrawl.modthespire.lib.SpireConfig)prefs;
            p.setString("layout1",mainLeft+","+mainTop+","+deckRight+","+deckTop+","+zoom+","+(folded?1:0)+","+(deckOpen?1:0)+","+rememberGlow);
            p.setString("heart1",winLeft+","+winTop+","+(winFolded?1:0)+","+(showWin?1:0));
            p.setString("joined1",(joined?1:0)+","+(compact?1:0)+","+groupLeft+","+groupTop);
            p.save();
        }catch(Exception|LinkageError e){prefs=null;report("settings",e);}
    }
    private void notice(String s){flash=s;flashUntil=System.nanoTime()+1500000000L;}
    private void checkMode(){
        if(want<0)return;
        if(peer.automatic==want&&peer.pendingMode<0){want=-1;return;}
        if(System.nanoTime()-requestAt>3500000000L&&peer.pendingMode<0){
            want=-1;notice("模式未确认");
        }
    }
    private boolean stopping(){return want==0;}
    private boolean stopButton(){return (want>=0?want:peer.automatic)==7;}
    private void request(int mask,boolean master){
        if(peer==null||!peer.isAlive()||peer.reported<0)return;
        if(mask!=0&&want>=0){notice("切换中");return;}
        // Standard all/manual commands use the same preset codes as the Android app.
        int cmd=master?(mask==7?2:0):10+mask;
        if(peer.requestMode(cmd)){
            flash="";want=mask;requestAt=System.nanoTime();
        }else notice("请稍候");
    }
    private void switchGlow(int value){
        rememberGlow=value;
        for(int i=0;i<3;i++)peer.glow[i]=(value&(1<<i))!=0;
        peer.repaint();savePrefs();
    }
    private String mode(){
        if(!online)return local?"轻量辅助":"轻量模式";
        if(!flash.isEmpty()&&System.nanoTime()<flashUntil)return flash;
        if(peer.reported<0)return "同步中";
        if(want>=0)return stopping()?"接管中":"切换中";
        return MODES[peer.automatic];
    }
    private String[] lines(){
        if(tab==3){
            String msg=peer.panel[1];
            int count=msg.codePointCount(0,msg.length());
            if(count>18){
                int cut=msg.offsetByCodePoints(0,(count+1)/2);
                return new String[]{peer.panel[0],msg.substring(0,cut),msg.substring(cut)};
            }
            return new String[]{peer.panel[0],msg};
        }
        if(tab==1)return cards;
        String list=peer.panel[tab==0?2:4];
        return list.isEmpty()?new String[0]:list.split(";");
    }
    private int detailPages(){return Math.max(1,(lines().length+2)/3);}
    private int deckPages(){return Math.max(1,(cards.length+7)/8);}
    private int deckRows(){return Math.max(1,Math.min(4,(cards.length+1)/2));}
    private void layout(){
        scrW=Settings.WIDTH;scrH=Settings.HEIGHT;
        base=Math.min(scrW/1500f,scrH/850f);scale=base*ZOOMS[zoom];
        if(online){deck();checkMode();}
        if(grouped()){
            mw=compact?GROUP_WIDTH:WIDTH;
            mh=detailY()+(pane==FORECAST?106:pane==PACK?deckRows()*61+12+(deckPages()>1?72:0):
                    pane==DETAIL?288:pane==SETTINGS?318:0);
            float pad=10*base;
            if(groupLeft<0)groupLeft=mainLeft<0?24*base/scrW:mainLeft;
            if(groupTop<0)groupTop=mainTop<0?114*base/scrH:mainTop;
            mx=clamp(groupLeft*scrW,pad,scrW-mw*scale-pad);
            my=clamp(groupTop*scrH,pad,scrH-mh*scale-pad);
            return;
        }
        mw=folded?MINI:WIDTH;
        mh=folded?HEADER:!online?162:CONTROLS+(pane==DETAIL?288:pane==SETTINGS?318:0);
        dw=deckOpen?496:304;
        dh=HEADER+(deckOpen?(deckRows()*61+12+(deckPages()>1?72:0)):0);
        float pad=10*base;
        mx=clamp(mainLeft<0?24*base:mainLeft*scrW,pad,scrW-mw*scale-pad);
        my=clamp(mainTop<0?114*base:mainTop*scrH,pad,scrH-mh*scale-pad);
        dx=clamp(scrW-(deckRight<0?24*base:deckRight*scrW)-dw*scale,pad,scrW-dw*scale-pad);
        dy=clamp(deckTop<0?114*base:deckTop*scrH,pad,scrH-dh*scale-pad);
        ww=468;wh=winFolded?HEADER:184;
        wx=clamp(winLeft<0?scrW-24*base-ww*scale:winLeft*scrW,pad,scrW-ww*scale-pad);
        float y0=114*base+(HEADER+12)*scale;
        if(deckTop<0||dy+dh*scale>y0&&dy<y0+wh*scale&&wx<dx+dw*scale&&dx<wx+ww*scale)
            y0=dy+(dh+12)*scale;
        wy=clamp(winTop<0?y0:winTop*scrH,pad,scrH-wh*scale-pad);
    }
    private boolean inside(int panel,float x,float y){
        if(grouped()&&panel!=MAIN)return false;
        if(panel==WIN)return showCard()&&x>=wx&&x<wx+ww*scale&&y>=wy&&y<wy+wh*scale;
        if(panel==DECK&&!online)return false;
        float l=panel==MAIN?mx:dx,t=panel==MAIN?my:dy;
        return x>=l&&y>=t&&x<l+(panel==MAIN?mw:dw)*scale&&y<t+(panel==MAIN?mh:dh)*scale;
    }
    private static int col(float x,float start,float pitch,float size,int n){
        if(x<start)return -1;
        int i=(int)((x-start)/pitch);
        return i>=n||x-start-pitch*i>=size?-1:i;
    }
    private static final int FOLD=1,AUTO=2,DETAILS=3,OPTIONS=4,SHOW_HINT=5,LOCAL=6,
        GLOW=10,PLAY=20,TAB=30,PREV=34,NEXT=35,SIZE=40,SPEED=44,RESET=48,MANUAL=49,
        OPEN_DECK=50,DECK_PREV=51,DECK_NEXT=52,WIN_FOLD=53,WIN_TOGGLE=54,
        JOIN=55,SPLIT=56,SHOW_FORECAST=57,SHOW_PACK=58;
    private int hit(int panel,float px,float py){
        if(!inside(panel,px,py))return 0;
        if(panel==WIN)return py<wy+HEADER*scale?WIN_FOLD:0;
        float x=(px-(panel==MAIN?mx:dx))/scale,y=(py-(panel==MAIN?my:dy))/scale;
        if(panel==DECK){
            if(y<HEADER)return OPEN_DECK;
            if(deckPages()>1&&y>=HEADER+deckRows()*61+4){
                if(x<dw*.36f)return DECK_PREV;
                if(x>dw*.64f)return DECK_NEXT;
            }
            return 0;
        }
        if(grouped()){
            if(y>=summaryY()&&y<detailY()){
                if(x<deckStart()-3)return showWin?SHOW_FORECAST:0;
                return x>deckStart()+3?SHOW_PACK:0;
            }
            if(y>=detailY()&&(pane==PACK||pane==FORECAST)){
                if(pane==PACK&&deckPages()>1&&y>=detailY()+deckRows()*61+4){
                    if(x<mw*.36f)return DECK_PREV;
                    if(x>mw*.64f)return DECK_NEXT;
                }
                return 0;
            }
            if(compact)return y<HEADER?(x<320?FOLD:x>=328?AUTO:0):0;
        }else if(folded)return x>=276?(online?AUTO:LOCAL):FOLD;
        if(y<HEADER){
            if(x>=480)return FOLD;
            if(!online)return x>312?LOCAL:0;
            if(x>=362)return OPTIONS;
            if(x>=242)return DETAILS;
            return 0;
        }
        if(!online)return LOCAL;
        if(y<144)return SHOW_HINT;
        int c=col(x,12,150,142,4);
        if(c>=0&&y>=148&&y<216)return GLOW+c;
        if(c>=0&&y>=224&&y<292)return PLAY+c;
        y-=detailY();
        if(y<0)return 0;
        if(pane==DETAIL){
            if(c>=0&&y>=10&&y<74)return TAB+c;
            if(y>=215&&y<277&&detailPages()>1){
                if(x<202)return PREV;
                if(x>414)return NEXT;
            }
        }else if(pane==SETTINGS){
            if(y>=238&&y<304){
                if(x>=12&&x<248)return WIN_TOGGLE;
                if(x>=258&&x<426)return JOIN;
                if(x>=436&&x<604)return SPLIT;
            }
            int k=col(x,145,154,146,3);
            if(k>=0&&y>=12&&y<78)return SIZE+k;
            if(k>=0&&y>=86&&y<152)return SPEED+k;
            k=col(x,12,200,192,3);
            if(k>=0&&y>=164&&y<230)return k==0?RESET:k==1?OPEN_DECK:MANUAL;
        }
        return 0;
    }
    private void tap(int a){
        if(a==FOLD){
            if(grouped())compact=!compact;else folded=!folded;
            pane=0;savePrefs();return;
        }
        if(!online){
            if(a==LOCAL){local=!local;last="";note=local?"正在分析":"已关闭";if(!local)hints.show("0~~~clear~");}
            return;
        }
        if(a==AUTO||a==PLAY){request(stopButton()?0:7,true);return;}
        if(a==MANUAL){request(0,true);return;}
        if(a==JOIN||a==SPLIT){
            if(joined!=(a==JOIN)){
                joined=a==JOIN;front=MAIN;pane=0;savePrefs();
            }
            return;
        }
        if(grouped()&&(a==SHOW_FORECAST||a==SHOW_PACK||a==OPEN_DECK)){
            int selected=a==SHOW_FORECAST?FORECAST:PACK;
            pane=pane==selected?0:selected;
            return;
        }
        if(a==WIN_FOLD){winFolded=!winFolded;savePrefs();return;}
        if(a==WIN_TOGGLE){
            showWin=!showWin;winRaw=null;
            if(showWin){front=grouped()?MAIN:WIN;peer.winData="W1:W:0:0:0:0:-";}
            else front=MAIN;
            peer.requestWin(showWin);
            savePrefs();return;
        }
        if(a>=GLOW&&a<GLOW+4){
            switchGlow(a==GLOW?(rememberGlow==7?0:7):rememberGlow^(1<<(a-GLOW-1)));return;
        }
        if(a>PLAY&&a<PLAY+4){request(peer.automatic^(1<<(a-PLAY-1)),false);return;}
        if(a==DETAILS||a==OPTIONS||a==SHOW_HINT){
            int dest=a==OPTIONS?SETTINGS:DETAIL;
            pane=pane==dest&&(a!=SHOW_HINT||tab==3)?0:dest;
            tab=a==SHOW_HINT?3:0;page=0;return;
        }
        if(a>=TAB&&a<=TAB+3){tab=a-TAB;page=0;return;}
        if(a==PREV||a==NEXT){int n=detailPages();page=(page+(a==PREV?n-1:1))%n;return;}
        if(a>=SIZE&&a<SIZE+3){zoom=a-SIZE;savePrefs();return;}
        if(a>=SPEED&&a<SPEED+3){
            int k=a-SPEED;
            if(peer.requestMode(3+k))pace=k;else notice("请稍候");
            return;
        }
        if(a==RESET){
            if(grouped()){groupLeft=24*base/scrW;groupTop=114*base/scrH;}
            else mainLeft=mainTop=deckTop=deckRight=winTop=winLeft=-1;
            zoom=1;front=MAIN;savePrefs();return;
        }
        if(a==OPEN_DECK){deckOpen=!deckOpen;front=DECK;savePrefs();return;}
        if(a==DECK_PREV||a==DECK_NEXT){int n=deckPages();deckPage=(deckPage+(a==DECK_PREV?n-1:1))%n;}
    }
    private void input(){
        float x=InputHelper.mX,y=scrH-InputHelper.mY;
        if(InputHelper.justClickedLeft){
            owner=inside(front,x,y)?front:inside(MAIN,x,y)?MAIN:inside(DECK,x,y)?DECK:inside(WIN,x,y)?WIN:0;
            if(owner==0)return;
            front=owner;moved=false;downX=x;downY=y;downW=scrW;downH=scrH;downAt=System.nanoTime();
            originX=owner==MAIN?mx:owner==WIN?wx:dx;originY=owner==MAIN?my:owner==WIN?wy:dy;
            downAction=hit(owner,x,y);
            downMask=online&&peer.reported>=0?(want>=0?want:peer.automatic):-1;
            InputHelper.justClickedLeft=false;
        }
        if(owner==0)return;
        boolean up=InputHelper.justReleasedClickLeft;
        if(up)InputHelper.justReleasedClickLeft=false;
        if(scrW!=downW||scrH!=downH||System.nanoTime()-downAt>15000000000L){owner=0;return;}
        float vx=x-downX,vy=y-downY,slop=Math.max(6,14*base);
        if(vx*vx+vy*vy>slop*slop)moved=true;
        if(moved){
            float pad=10*base;
            if(owner==MAIN&&grouped()){
                groupLeft=clamp(originX+vx,pad,scrW-pad-mw*scale)/scrW;
                groupTop=clamp(originY+vy,pad,scrH-pad-mh*scale)/scrH;
            }else if(owner==MAIN){
                mainLeft=clamp(originX+vx,pad,scrW-pad-mw*scale)/scrW;
                mainTop=clamp(originY+vy,pad,scrH-pad-mh*scale)/scrH;
            }else if(owner==WIN){
                winLeft=clamp(originX+vx,pad,scrW-pad-ww*scale)/scrW;
                winTop=clamp(originY+vy,pad,scrH-pad-wh*scale)/scrH;
            }else{
                deckRight=clamp(scrW-originX-vx-dw*scale,pad,scrW-pad-dw*scale)/scrW;
                deckTop=clamp(originY+vy,pad,scrH-pad-dh*scale)/scrH;
            }
        }
        if(up){
            int old=owner;owner=0;
            if(moved){savePrefs();return;}
            if(downAction==0||hit(old,x,y)!=downAction||System.nanoTime()-downAt>=1300000000L)return;
            // A late Android preset change must never turn a stop tap into a start.
            if(downAction==AUTO||(downAction>=PLAY&&downAction<=PLAY+3)){
                if(!online||downMask<0||downMask!=(want>=0?want:peer.automatic))return;
            }
            tap(downAction);
        }
    }
    // All hit boxes and drawing share the same top-left coordinate space.
    private void fill(Color c,float x,float y,float w,float h){
        float l=Math.round(left+x*scale),t=Math.round(top+y*scale);
        float r=Math.round(left+(x+w)*scale),b=Math.round(top+(y+h)*scale);
        if(r<=l||b<=t)return;
        rect(batch,c,l,scrH-b,r-l,b-t);
    }
    private void box(Color c,float x,float y,float w,float h,float r){
        if(r<2){fill(c,x,y,w,h);return;}
        r=Math.min(r,Math.min(w,h)*.5f);
        fill(c,x,y+r,w,h-2*r);
        int n=r>=12?7:r>=5?4:2;
        float step=r/n;
        for(int i=0;i<n;i++){
            float a=r-step*(i+.5f);
            float pad=r-(float)Math.sqrt(r*r-a*a);
            fill(c,x+pad,y+i*step,w-2*pad,step);
            fill(c,x+pad,y+h-(i+1)*step,w-2*pad,step);
        }
    }
    private float natural(String s){
        if(!basicMeasure){
            try{
                if(measure==null)measure=new com.badlogic.gdx.graphics.g2d.GlyphLayout();
                com.badlogic.gdx.graphics.g2d.GlyphLayout m=(com.badlogic.gdx.graphics.g2d.GlyphLayout)measure;
                m.setText(font,s);
                if(m.width>0&&Float.isFinite(m.width))return m.width;
            }catch(Exception|LinkageError e){basicMeasure=true;}
        }
        float amount=0;
        for(int k=0;k<s.length();k++)amount+=s.charAt(k)>255?1f:.59f;
        return amount*cell;
    }
    // Measure a real CJK text run. Font sizes in launcher packs differ considerably.
    private void text(String s,float x,float y,float w,float size,Color color,boolean alignLeft){
        if(s==null||s.isEmpty())return;
        BitmapFont.BitmapFontData d=null;
        float sx=1,sy=1,px=scale*size;
        float wide=natural(s),factor=px/cell,limit=w*scale;
        if(wide*factor>limit){
            float floor=Math.min(26,size)*scale/cell;
            if(wide*floor<=limit)factor=limit/wide;
            else{
                factor=floor;
                int lo=0,hi=s.length();
                while(lo<hi){
                    int k=(lo+hi+1)>>>1;
                    if(natural(s.substring(0,k)+"…")*factor<=limit)lo=k;else hi=k-1;
                }
                if(lo>0&&Character.isHighSurrogate(s.charAt(lo-1)))lo--;
                s=s.substring(0,lo)+"…";wide=natural(s);
            }
        }
        batch.setColor(white);
        try{
            try{
                d=font.getData();sx=d.scaleX;sy=d.scaleY;
                d.setScale(sx*factor,sy*factor);
            }catch(Exception|LinkageError unavailable){d=null;factor=1;}
            float tx=left+x*scale+(alignLeft?wide*factor*.5f:limit*.5f);
            FontHelper.renderFontCentered(batch,font,s,Math.round(tx),Math.round(scrH-top-y*scale),color);
        }finally{if(d!=null)d.setScale(sx,sy);}
    }
    private void mid(String s,float x,float y,float w,float size,Color color){text(s,x,y,w,size,color,false);}
    private void start(String s,float x,float y,float w,float size,Color color){text(s,x,y,w,size,color,true);}
    private void surface(int which,float x,float y,float w,float h){
        left=x;top=y;
        box(shade,2,6,w,h,21);
        box(owner==which&&moved?green:edge,0,0,w,h,20);
        box(ink,2,2,w-4,h-4,18);
        box(strip,3,3,w-6,HEADER-6,17);
        if(h>HEADER){fill(strip,3,HEADER-20,w-6,20);fill(edge,16,HEADER-2,w-32,2);}
        for(int i=0;i<3;i++)for(int j=0;j<2;j++)box(muted,19+11*j,23+13*i,6,6,3);
    }
    private boolean held(int id){return owner!=0&&!moved&&downAction==id;}
    private void button(int id,String s,float x,float y,float w,float h,boolean checked){
        box(held(id)?accent:checked?on:track,x,y,w,h,11);
        mid(s,x+6,y+h/2,w-12,31,checked?green:white);
    }
    private void tickIcon(float x,float y,boolean enabled){
        box(enabled?green:muted,x,y,26,26,6);
        if(enabled){
            for(int i=0;i<6;i++)fill(dim,x+4+i,y+11+i,4,4);
            for(int i=0;i<11;i++)fill(dim,x+9+i,y+16-i,4,4);
        }else box(track,x+3,y+3,20,20,3);
    }
    private void toggle(int id,int index,float x,float y,boolean enabled){
        box(held(id)?accent:enabled?on:track,x,y,142,68,12);
        tickIcon(x+17,y+21,enabled);
        mid(TASKS[index],x+48,y+34,83,34,enabled?onText:muted);
    }
    private void master(float x,float y,float w,float h,int id){
        boolean stop=online?stopButton():local;
        box(held(id)?white:stop?alert:amber,x,y,w,h,12);
        float cy=y+h*.5f,baseX=x+(w-120)/2;
        if(stop)box(dim,baseX+2,cy-10,20,20,3);
        else for(int i=0;i<8;i++)fill(dim,baseX+3+i*2.6f,cy-13+1.55f*i,2.6f,26-3.1f*i);
        mid(online?(stop?"全手动":"全自动"):(stop?"关闭":"开启"),baseX+28,cy,95,31,dim);
    }
    private void controls(){
        boolean active=rememberGlow!=0;
        box(held(GLOW)?accent:active?on:track,12,148,142,68,12);
        // Eye and pupil double as the all-highlights switch.
        Color c=active?green:muted;
        box(c,27,171,34,22,11);box(ink,35,173,18,18,9);box(c,40,178,8,8,4);
        if(rememberGlow>0&&rememberGlow<7)fill(gold,29,200,30,3);
        mid("高亮",65,182,78,32,active?onText:muted);
        master(12,224,142,68,PLAY);
        for(int i=0;i<3;i++){
            float x=162+150*i;
            toggle(GLOW+i+1,i,x,148,peer.glow[i]);
            toggle(PLAY+i+1,i,x,224,(peer.automatic&(1<<i))!=0);
        }
    }
    private void pager(int a,int b,int current,int count,float y,float w){
        if(count<=1)return;
        button(a,"上一页",12,y,w*.30f,60,false);
        mid((current+1)+" / "+count,w*.33f,y+30,w*.34f,29,muted);
        button(b,"下一页",w*.70f-12,y,w*.30f,60,false);
    }
    private void info(){
        float y=detailY();
        for(int i=0;i<4;i++)button(TAB+i,TABS[i],12+150*i,y+10,142,64,tab==i);
        String[] rows=lines();int count=Math.max(1,(rows.length+2)/3);
        page=Math.min(page,count-1);
        if(rows.length==0)mid("等待游戏数据",20,y+135,WIDTH-40,29,muted);
        for(int i=0;i<3&&3*page+i<rows.length;i++)
            start(rows[3*page+i],27,y+102+45*i,WIDTH-54,29,i==0?gold:white);
        pager(PREV,NEXT,page,count,y+215,WIDTH);
        if(count==1)mid(tab==3?"高亮 · "+trace+"     2.2.8":"SpireBox  2.2.8",22,y+244,WIDTH-44,26,muted);
    }
    private void settings(){
        float y=detailY();
        mid("字号",12,y+45,125,32,gold);mid("速度",12,y+119,125,32,gold);
        for(int i=0;i<3;i++){
            button(SIZE+i,SIZES[i],145+i*154,y+12,146,66,zoom==i);
            button(SPEED+i,SPEEDS[i],145+i*154,y+86,146,66,pace==i);
        }
        button(RESET,"复位",12,y+164,192,66,false);
        boolean open=!grouped()&&deckOpen;
        button(OPEN_DECK,open?"收起牌组":"展开牌组",212,y+164,192,66,open);
        button(MANUAL,"全手动",412,y+164,192,66,false);
        button(WIN_TOGGLE,showWin?"击心率  开":"击心率  关",12,y+238,236,66,showWin);
        button(JOIN,"合体",258,y+238,168,66,joined);
        button(SPLIT,"分体",436,y+238,168,66,!joined);
    }
    private void drawMain(){
        surface(MAIN,mx,my,mw,mh);
        Color stateColor=!online||peer.automatic==0?gold:green;
        if(grouped()&&compact){
            mid(mode(),46,39,162,34,stateColor);
            button(FOLD,"展开",214,10,106,58,false);
            master(328,10,156,58,AUTO);
            summary();
            return;
        }
        if(!grouped()&&folded){
            mid(mode(),44,39,143,32,stateColor);
            mid("展开",190,39,80,30,white);
            master(278,10,146,58,online?AUTO:LOCAL);
            return;
        }
        start(mode(),54,39,181,36,stateColor);
        button(FOLD,"收起",482,10,122,58,false);
        if(online){
            button(DETAILS,"详情",242,10,110,58,pane==DETAIL);
            button(OPTIONS,"设置",362,10,110,58,pane==SETTINGS);
            start("建议",24,111,83,30,green);
            fill(edge,108,96,2,30);
            start(peer.panel[1],129,111,464,35,white);
            controls();
            if(grouped())summary();
            else if(pane!=0)fill(edge,18,CONTROLS-3,WIDTH-36,2);
            if(pane==DETAIL)info();
            if(pane==SETTINGS)settings();
        }else{
            master(316,10,154,58,LOCAL);
            mid(local?note:"轻量建议 · 仅提示",17,118,WIDTH-34,33,white);
        }
    }
    // Decode only when the paired engine sends a new observation. All numbers are per mille.
    private void parseWin(String raw){
        if(raw.equals(winRaw))return;
        winRaw=raw;values=new int[0];
        winTitle="AI 击心率";winNumber="--";winMessage="预测数据无效";
        try{
            String[] f=raw.split(":",-1);
            if(f.length!=7||!f[0].equals("W1")||!f[3].matches("[01]"))return;
            int asc=Integer.parseInt(f[2]),floor=Integer.parseInt(f[4]),turn=Integer.parseInt(f[5]);
            if(asc<0||asc>20||floor<0||floor>999||turn<0||turn>99999)return;
            boolean reference=asc!=20||!"1".equals(f[3]);
            String role=f[1];
            if(role.equals("X")){winMessage="已暂停预测";return;}
            if(role.equals("E")){winMessage="估值模型暂不可用";return;}
            if(role.equals("D")){winMessage="战斗估值不可用，等待地图";return;}
            if(reference)winTitle="击心参考";
            if(role.equals("W")){winMessage="等待选路线或新回合";return;}
            if(!(role.equals("M")&&turn==0||role.equals("T")&&turn>0))return;
            String[] parts=f[6].split(",",-1);
            if(parts.length<1||parts.length>64)return;
            int[] numbers=new int[parts.length];
            for(int i=0;i<parts.length;i++){
                int v=Integer.parseInt(parts[i]);
                if(v<0||v>1000)return;
                numbers[i]=v;
            }
            int q=numbers[numbers.length-1];
            winNumber=q==1000?">99.9%":q==0?"<0.1%":(q/10)+"."+(q%10)+"%";
            winContext="A"+asc+" · "+floor+"层";
            winSource=turn>0?"第 "+turn+" 回合":"地图选路";
            values=numbers;
        }catch(NumberFormatException bad){/* Never draw a stale percentage. */}
    }
    private void plot(float x,float y,float w,float h){
        int lo=1000,hi=0;
        for(int v:values){lo=Math.min(lo,v);hi=Math.max(hi,v);}
        int span=Math.max(100,hi-lo);
        lo=Math.max(0,Math.min(1000-span,(lo+hi-span)/2));
        for(int row=0;row<3;row++)fill(track,x,y+row*h/2,w,2);
        float prevX=x,prevY=y;
        for(int i=0;i<values.length;i++){
            float ax=values.length==1?x+w:x+i*w/(values.length-1);
            float ay=y+h-(values[i]-lo)*h/span;
            if(i>0){
                int n=Math.max(1,(int)Math.ceil((ax-prevX)/2.5f));
                for(int j=0;j<n;j++){
                    float l=prevX+(ax-prevX)*j/n,r=prevX+(ax-prevX)*(j+1)/n;
                    float a=prevY+(ay-prevY)*j/n,b=prevY+(ay-prevY)*(j+1)/n;
                    fill(green,l-1,Math.min(a,b)-2,r-l+2,Math.abs(b-a)+4);
                }
            }
            prevX=ax;prevY=ay;
        }
        box(dim,prevX-10,prevY-10,20,20,10);
        box(amber,prevX-7,prevY-7,14,14,7);
    }
    // The two disclosure arrows expand in place and share space with details/settings.
    private void chevron(float x,float y,boolean up){
        for(int i=0;i<10;i++){
            float py=y+(up?1:-1)*(i-5);
            fill(up?green:muted,x-i-2,py-2,4,4);
            fill(up?green:muted,x+i-2,py-2,4,4);
        }
    }
    private void summary(){
        float y=summaryY(),cy=y+SUMMARY/2,split=deckStart(),below=detailY();
        if(!compact)fill(edge,16,y-2,mw-32,2);
        if(showWin){
            String raw=peer.winData;
            parseWin(raw.isEmpty()?"W1:W:0:0:0:0:-":raw);
            if(pane==FORECAST||held(SHOW_FORECAST))
                box(held(SHOW_FORECAST)?accent:strip,9,y+6,split-15,SUMMARY-12,11);
            float caption=compact?134:162;
            mid(winTitle,15,cy,caption,compact?31:34,gold);
            mid(winNumber,caption+17,cy,split-caption-55,compact?37:40,values.length>0?green:muted);
            chevron(split-24,cy,pane==FORECAST);
        }else mid("击心率已关",16,cy,split-32,30,muted);
        fill(edge,split-1,y+13,2,SUMMARY-26);
        if(pane==PACK||held(SHOW_PACK))
            box(held(SHOW_PACK)?accent:strip,split+6,y+6,mw-split-15,SUMMARY-12,11);
        mid("牌组 "+total,split+7,cy,mw-split-47,compact?32:34,gold);
        chevron(mw-28,cy,pane==PACK);
        if(pane!=0)fill(edge,16,below-2,mw-32,2);
        if(pane==PACK)deckBody(below,mw);
        if(pane!=FORECAST)return;
        if(values.length==0){mid(winMessage,20,below+51,mw-40,31,muted);return;}
        float gutter=mw-197;
        plot(25,below+20,gutter-49,64);
        fill(edge,gutter,below+16,2,72);
        mid(winContext,gutter+4,below+32,184,31,white);
        mid(winSource,gutter+4,below+73,184,31,muted);
    }
    private void drawWin(){
        parseWin(peer.winData);
        surface(WIN,wx,wy,ww,wh);
        start(winTitle,50,39,150,34,gold);
        mid(winNumber,196,39,151,41,values.length==0?muted:green);
        button(WIN_FOLD,winFolded?"展开":"收起",352,10,104,58,false);
        if(winFolded)return;
        if(values.length==0){mid(winMessage,20,130,ww-40,31,muted);return;}
        plot(25,98,219,64);
        fill(edge,267,94,2,72);
        mid(winContext,275,110,184,31,white);
        mid(winSource,275,151,184,31,muted);
    }
    private void drawDeck(){
        surface(DECK,dx,dy,dw,dh);
        start("牌组 "+total,54,39,dw-176,33,gold);
        button(OPEN_DECK,deckOpen?"收起":"展开",dw-116,10,104,58,false);
        if(deckOpen)deckBody(HEADER,dw);
    }
    private void deckBody(float baseY,float width){
        if(cards.length==0)mid("等待牌组",14,baseY+33,width-28,29,muted);
        for(int j=0;j<8&&j+8*deckPage<cards.length;j++){
            int row=j/2;
            float x=12+(j%2)*(width/2-4),y=baseY+8+row*61;
            if(row%2==0)box(strip,x,y,width/2-20,57,9);
            String v=cards[j+8*deckPage];int cut=v.lastIndexOf('×');
            start(cut>0?v.substring(0,cut).trim():v,x+9,y+29,width/2-88,28,white);
            if(cut>0)mid(v.substring(cut),x+width/2-75,y+29,54,27,green);
        }
        pager(DECK_PREV,DECK_NEXT,deckPage,deckPages(),baseY+deckRows()*61+8,width);
    }
    private void render(SpriteBatch b){
        pixel=ImageMaster.WHITE_SQUARE_IMG;
        font=FontHelper.tipBodyFont;
        try{if(FontHelper.tipHeaderFont!=null)font=FontHelper.tipHeaderFont;}catch(LinkageError ignored){}
        if(font==null||pixel==null)return;
        batch=b;
        try{
            if(online)mark(b,base);
            cell=20*base;
            try{cell=Math.max(1,font.getCapHeight()*1.28f);}catch(LinkageError ignored){}
            cell=natural("战斗选牌")/4;
            if(grouped())drawMain();
            else{
                if(front!=WIN&&showCard())drawWin();
                if(online&&front!=DECK)drawDeck();
                drawMain();
                if(front==DECK&&online)drawDeck();
                else if(front==WIN&&showCard())drawWin();
            }
            if(online&&!painted){
                painted=true;
                System.err.println("SpireBox HUD 2.2.8: first online draw "+(int)scrW+"x"+(int)scrH);
            }
        }finally{b.setColor(white);batch=null;}
    }
    public Object invoke(Object proxy,Method method,Object[] args){
        String name=method.getName();
        if(name.equals("equals"))return proxy==args[0];
        if(name.equals("hashCode"))return System.identityHashCode(proxy);
        if(name.equals("toString"))return "SpireBoxBar";
        try{
            if(!CommandExecutor.isInDungeon()||Settings.WIDTH<=0||Settings.HEIGHT<=0){
                pendingLocal=null;owner=0;return null;
            }
            layout();
            if(name.equals("receivePreUpdate")){
                if(pendingLocal!=null){
                    String packet=pendingLocal;pendingLocal=null;
                    if(local&&!online)hints.show(packet);
                }
                input();
            }else if(name.equals("receiveRender")||name.equals("receivePostRender")){
                render((SpriteBatch)args[0]);
            }
        }catch(Exception|LinkageError e){report(name,e);}
        return null;
    }
}
