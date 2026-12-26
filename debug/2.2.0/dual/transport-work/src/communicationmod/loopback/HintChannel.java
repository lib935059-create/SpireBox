package communicationmod.loopback;
import java.lang.reflect.*;
import java.util.UUID;

// Receives only inert highlight descriptions. Never forward these to CommandExecutor.
final class HintChannel implements Runnable {
    static final String PROCESS=UUID.randomUUID().toString();
    private static Method receive;
    private static Class<?> advisor;
    private static boolean tried;
    private static long serial=1;
    private String last="";
    private long seq;
    private static void install() throws Exception {
        if(tried)return;
        tried=true;
        Class<?> hud=Class.forName("selfsts.bridge.HudOverlay");
        advisor=Class.forName("selfsts.bridge.Advisor");
        Method init=advisor.getDeclaredMethod("initialize");
        init.setAccessible(true);
        init.invoke(null);
        Method sub=Class.forName("basemod.BaseMod").getMethod("subscribe",Class.forName("basemod.interfaces.ISubscriber"));
        sub.invoke(null,advisor.getConstructor().newInstance());
        sub.invoke(null,hud.getConstructor().newInstance());
        Method r=hud.getDeclaredMethod("accept",String.class);
        r.setAccessible(true);
        receive=r;
    }
    static String quoted(String s){return "\""+s+"\"";}
    static String json(String packet,long id){
        if(packet.length()>1500)return null;
        String[] t=packet.split("~",-1);
        if(t.length!=5||!t[0].matches("[0-9]{1,4}")||!t[1].matches("[A-Z_0-9]{0,48}")||
           !t[3].matches("(?:play|choose|end|skip|proceed|confirm|cancel|return|leave|potion|clear)(?: [a-z0-9-]{1,10}){0,3}")||
           !t[4].matches("[a-fA-F0-9-]{0,40}"))return null;
        StringBuilder hand=new StringBuilder();
        if(!t[2].isEmpty()){
            String[] cards=t[2].split(",",-1);
            if(cards.length>20)return null;
            for(String c:cards){
                if(!c.matches("[a-fA-F0-9-]{1,40}"))return null;
                if(hand.length()>0)hand.append(',');
                hand.append(quoted(c));
            }
        }
        String mark=t[3].equals("clear")?"":"{\"cmd\":"+quoted(t[3])+(t[4].isEmpty()?"":",\"uuid\":"+quoted(t[4]))+"}";
        return "{\"adv\":{\"seq\":"+id+",\"auto\":false,\"hint\":true,\"screen\":"+quoted(t[1])+",\"floor\":"+t[0]+
            (hand.length()>0?",\"hand\":["+hand+"]":"")+",\"marks\":["+mark+"],\"style\":{\"glow\":1.8,\"labels\":false}}}";
    }
    private String pending;
    private boolean queued;
    // BaseMod can still be iterating its update subscribers at command dispatch.
    // Install render hooks on the next libGDX frame, never during that iteration.
    void show(String packet){
        pending=packet;
        if(queued)return;
        if(!tried){
            try{
                Object app=Class.forName("com.badlogic.gdx.Gdx").getField("app").get(null);
                queued=true;
                Class.forName("com.badlogic.gdx.Application").getMethod("postRunnable",Runnable.class).invoke(app,this);
                return;
            }catch(Exception|LinkageError e){queued=false;System.err.println("SpireBox cannot post HUD: "+e);return;}
        }
        run();
    }
    @Override public void run(){
        queued=false;
        String packet=pending;
        try{
            if(!last.equals(packet)){seq=++serial;last=packet;}
            String data=json(packet,seq);
            if(data==null)return;
            install();
            if(receive==null)return;
            advisor.getField("autoplay").setBoolean(null,false);
            advisor.getField("hintsShown").setBoolean(null,true);
            receive.invoke(null,data);
        }catch(Exception|LinkageError e){System.err.println("SpireBox HUD unavailable: "+e);}
    }
}
