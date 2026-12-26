package communicationmod.loopback;
import java.lang.reflect.*;

// Registered on the libGDX thread after the subscriber iteration ends.
final class PocketBar implements InvocationHandler,Runnable {
    private static final PocketBar BAR=new PocketBar();
    private static final String BASE="com.megacrit.cardcrawl.";
    private final HintChannel hints=new HintChannel();
    private boolean installed,opened,local,failed,online,pressed;
    private SocketProcess peer;
    private long next;
    private String note="点此展开",last="";
    private int selected=0,pace=1;
    private long until;
    private Class<?> input,settings,fonts,color;
    private Method tint,draw,text,inside;
    private Object ink,gold,white,green,font,pixel;
    static void tick(Process p){
        if(BAR.failed)return;
        try{
            if(!BAR.installed){
                BAR.installed=true;
                Object app=Class.forName("com.badlogic.gdx.Gdx").getField("app").get(null);
                Class.forName("com.badlogic.gdx.Application").getMethod("postRunnable",Runnable.class).invoke(app,BAR);
            }
            BAR.peer=p instanceof SocketProcess && p.isAlive()?(SocketProcess)p:null;
            if(BAR.online!=(BAR.peer!=null)){
                BAR.online=BAR.peer!=null;BAR.pace=1;BAR.local=false;BAR.note="";BAR.last="";BAR.selected=0;BAR.opened=false;
            }
            if(BAR.local&&!BAR.online&&System.nanoTime()>BAR.next){
                BAR.next=System.nanoTime()+450000000L;
                if(BAR.inside==null||!Boolean.TRUE.equals(BAR.inside.invoke(null)))return;
                String[] result;
                try{result=Pocket.read();}catch(Exception e){result=null;}
                BAR.note=result==null?"等待可分析的局面":result[1];
                String mark=result==null?"0~~~clear~":result[0];
                if(result!=null||!mark.equals(BAR.last))BAR.hints.show(mark);
                BAR.last=mark;
            }
        }catch(Exception|LinkageError e){BAR.fail(e);}
    }
    private void fail(Throwable e){if(!failed)System.err.println("SpireBox bar: "+e);failed=true;}
    private Object rgb(float r,float g,float b,float a)throws Exception{return color.getConstructor(float.class,float.class,float.class,float.class).newInstance(r,g,b,a);}
    public void run(){
        try{
            Class<?> render=Class.forName("basemod.interfaces.RenderSubscriber"),pre=Class.forName("basemod.interfaces.PreUpdateSubscriber");
            Class<?> batch=Class.forName("com.badlogic.gdx.graphics.g2d.SpriteBatch");
            Class<?> tx=Class.forName("com.badlogic.gdx.graphics.Texture");
            input=Class.forName(BASE+"helpers.input.InputHelper");settings=Class.forName(BASE+"core.Settings");
            fonts=Class.forName(BASE+"helpers.FontHelper");color=Class.forName("com.badlogic.gdx.graphics.Color");
            tint=batch.getMethod("setColor",color);draw=batch.getMethod("draw",tx,float.class,float.class,float.class,float.class);
            text=fonts.getMethod("renderFontCentered",batch,Class.forName("com.badlogic.gdx.graphics.g2d.BitmapFont"),String.class,float.class,float.class,color);
            pixel=Class.forName(BASE+"helpers.ImageMaster").getField("WHITE_SQUARE_IMG").get(null);
            ink=rgb(.035f,.065f,.095f,.95f);gold=rgb(.93f,.75f,.43f,1);green=rgb(.46f,.94f,.77f,1);white=rgb(1,1,1,1);
            inside=Class.forName("communicationmod.CommandExecutor").getMethod("isInDungeon");
            Object proxy=Proxy.newProxyInstance(render.getClassLoader(),new Class[]{render,pre},this);
            Class.forName("basemod.BaseMod").getMethod("subscribe",Class.forName("basemod.interfaces.ISubscriber")).invoke(null,proxy);
        }catch(Exception|LinkageError e){fail(e);}
    }
    private void rect(Object b,Object c,float x,float y,float w,float h)throws Exception{
        tint.invoke(b,c);draw.invoke(b,pixel,x,y,w,h);
    }
    private void choose(int k){
        if(online&&peer!=null){
            if(peer.reported<0||k!=0&&peer.pendingMode>=0)return;
            if(k==3){pace=(pace+1)%3;peer.pendingMode=3+pace;selected=0;note="";return;}
            if(k>0&&(selected!=k||System.nanoTime()>until)){until=System.nanoTime()+3000000000L;selected=k;note="再点一次确认";return;}
            peer.pendingMode=k;selected=0;note="";
        }else{
            local=!local;last="";note=local?"正在分析":"已关闭";
            if(!local)hints.show("0~~~clear~");
        }
    }
    public Object invoke(Object proxy,Method method,Object[] args){
        String name=method.getName();
        if(name.equals("equals"))return proxy==args[0];
        if(name.equals("hashCode"))return System.identityHashCode(proxy);
        if(name.equals("toString"))return "SpireBoxBar";
        try{
            if(failed||!Boolean.TRUE.equals(inside.invoke(null)))return null;
            if(selected!=0&&System.nanoTime()>until){selected=0;note="";}
            int w=settings.getField("WIDTH").getInt(null),h=settings.getField("HEIGHT").getInt(null);
            float scale=Math.min(w/1500f,h/850f),row=56*scale,bw=(opened?530:230)*scale,x=(w-bw)/2,y=h-150*scale;
            if(name.equals("receivePreUpdate")){
                float mx=input.getField("mX").getInt(null),my=input.getField("mY").getInt(null);
                Field click=input.getField("justClickedLeft"),release=input.getField("justReleasedClickLeft");
                if(pressed&&release.getBoolean(null)){release.setBoolean(null,false);pressed=false;}
                if(click.getBoolean(null)&&mx>=x&&mx<x+bw&&my<=y+row&&my>=y-(opened?row:0)){
                    click.setBoolean(null,false);pressed=true;
                    if(my>=y){opened=!opened;selected=0;note="";}
                    else choose(Math.min(3,(int)((mx-x)*4/bw)));
                }
            }else if(name.equals("receiveRender")){
                Object b=args[0];font=fonts.getField("tipBodyFont").get(null);
                if(font==null||pixel==null)return null;
                float bottom=opened?y-row:y;
                int mode=peer==null?-1:peer.reported;
                String state=online?(mode<0?"同步中":new String[]{"手动辅助","自动战斗","全程托管"}[mode]):local?"轻量辅助":"轻量模式";
                try{
                    rect(b,gold,x,bottom,bw,y+row-bottom);rect(b,ink,x+2,bottom+2,bw-4,y+row-bottom-4);tint.invoke(b,white);
                    String title=opened?state+"   "+(note.length()>12?note.substring(0,12):note)+"   收起":state+"  +";
                    text.invoke(null,b,font,title,w/2f,y+row/2,gold);
                    if(opened){
                        if(online)for(int i=0;i<4;i++)text.invoke(null,b,font,new String[]{"辅助","战斗","托管",new String[]{"慢速","正常","快速"}[pace]}[i],x+bw*(i+.5f)/4,y-row/2,mode==i?green:selected==i&&i!=0?gold:white);
                        else text.invoke(null,b,font,local?"关闭轻量建议":"开启轻量建议 · 仅提示",w/2f,y-row/2,green);
                    }
                }finally{tint.invoke(b,white);}
            }
        }catch(Exception|LinkageError e){fail(e);}
        return null;
    }
}
