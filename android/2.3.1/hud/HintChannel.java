package communicationmod.loopback;
import java.lang.reflect.*;
import java.util.UUID;
import basemod.BaseMod;
import basemod.interfaces.ISubscriber;

// Receives only inert highlight descriptions. Never forward these to CommandExecutor.
final class HintChannel {
    static final String PROCESS=UUID.randomUUID().toString();
    private static Method receive;
    private static Class<?> advisor;
    private static Field autoplay,hintsShown;
    private static boolean subscribed,overlay,reported;
    private static long retryAt;
    private static long serial=1;
    private String last="";
    private long seq;
    private static void install() throws Exception {
        if(receive!=null)return;
        Class<?> hud=Class.forName("selfsts.bridge.HudOverlay");
        advisor=Class.forName("selfsts.bridge.Advisor");
        Method r=hud.getDeclaredMethod("accept",String.class);
        r.setAccessible(true);
        autoplay=advisor.getField("autoplay");
        hintsShown=advisor.getField("hintsShown");
        if(!subscribed){
            Method init=advisor.getDeclaredMethod("initialize");
            init.setAccessible(true);
            init.invoke(null);
            autoplay.setBoolean(null,false);
            hintsShown.setBoolean(null,true);
            BaseMod.subscribe((ISubscriber)advisor.getConstructor().newInstance());
            subscribed=true;
        }
        if(!PocketBar.connected()&&!overlay){
            BaseMod.subscribe((ISubscriber)hud.getConstructor().newInstance());
            overlay=true;
        }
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
            (hand.length()>0?",\"hand\":["+hand+"]":"")+",\"marks\":["+mark+"],\"style\":{\"glow\":2.2,\"labels\":true}}}";
    }
    // Only dispatched by CommunicationMod or PocketBar in receivePreUpdate.
    // Advisor subscribes to PostUpdate + CardUse, HudOverlay to Render.
    // No Gdx field/method enumeration and no change to the PreUpdate list.
    void show(String packet){
        long now=System.nanoTime();
        if(retryAt!=0 && now-retryAt<0)return;
        try{
            if(!last.equals(packet)){seq=++serial;last=packet;}
            String data=json(packet,seq);
            if(data==null)return;
            install();
            autoplay.setBoolean(null,false);
            hintsShown.setBoolean(null,true);
            Object accepted=receive.invoke(null,data);
            if(!reported&&Boolean.TRUE.equals(accepted)&&!packet.contains("~clear~")){
                reported=true;
                System.err.println("SpireBox HUD 2.2.8: bridge accepted hint");
            }
        }catch(Exception|LinkageError e){
            retryAt=now+2000000000L;
            Throwable cause=e.getCause();
            System.err.println("SpireBox HUD 2.2.8 hint: "+(cause==null?e:cause));
        }
    }
}
