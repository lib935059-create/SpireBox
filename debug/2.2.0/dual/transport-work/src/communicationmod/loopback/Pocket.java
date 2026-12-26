package communicationmod.loopback;
import java.util.*;
import java.lang.reflect.*;

// Bounded, read-only Ironclad turn planner. No socket or game action execution.
final class Pocket {
    static int num(Map m,String k){Object v=m.get(k);return v instanceof Number?((Number)v).intValue():0;}
    static boolean yes(Map m,String k){return Boolean.TRUE.equals(m.get(k));}
    static String label(Map m){return String.valueOf(m.get("name"));}
    static int rank(String id){
        if(Arrays.asList("Offering","Impervious","Corruption","Feed","Fiend Fire","Immolate","Battle Trance","Shockwave").contains(id))return 8;
        if(Arrays.asList("Pommel Strike","Shrug It Off","Disarm","Uppercut","Whirlwind","Burning Pact","Dark Embrace","Feel No Pain","Carnage","Inflame").contains(id))return 5;
        return 0;
    }
    static int node(Map m,int hp,int max,int gold){
        String s=String.valueOf(m.get("symbol"));
        if("R".equals(s))return hp*2<max?12:6;
        if("$".equals(s))return gold>=160?10:1;
        if("E".equals(s))return hp*10>=max*7?8:-4;
        if("T".equals(s))return 11;
        return "?".equals(s)?5:3;
    }
    static String[] pick(Map gs,int[][] stats){
        String screen=String.valueOf(gs.get("screen_type"));
        if(!"IRONCLAD".equals(String.valueOf(gs.get("class"))))return null;
        String head=num(gs,"floor")+"~"+screen+"~";
        boolean map="MAP".equals(screen);
        if(map||"CARD_REWARD".equals(screen)){
            Map info=(Map)gs.get("screen_state");
            if(info==null)return null;
            List items=(List)info.get(map?"next_nodes":"cards");
            if(items==null||items.isEmpty())return null;
            int best=-999,idx=-1;
            for(int i=0;i<items.size();i++){
                Map item=(Map)items.get(i);
                int score=map?node(item,num(gs,"current_hp"),num(gs,"max_hp"),num(gs,"gold")):rank(String.valueOf(item.get("id")))+num(item,"upgrades");
                if(score>best){best=score;idx=i;}
            }
            if(!map&&best<=0)return null;
            return new String[]{head+"~~choose "+idx+"~",map?"路线 · 第 "+(idx+1)+" 个节点":"选牌 · "+label((Map)items.get(idx))};
        }
        if(!"NONE".equals(screen)||!"COMBAT".equals(String.valueOf(gs.get("room_phase"))))return null;
        Map c=(Map)gs.get("combat_state");if(c==null)return null;
        List cards=(List)c.get("hand"), enemies=(List)c.get("monsters");
        Map player=(Map)c.get("player");
        if(cards==null||enemies==null||player==null||cards.size()>10||cards.size()!=stats.length)return null;
        int incoming=0,target=-1,hp=Integer.MAX_VALUE;
        for(int i=0;i<enemies.size();i++){
            Map enemy=(Map)enemies.get(i);
            if(yes(enemy,"is_gone")||yes(enemy,"half_dead")||num(enemy,"current_hp")<=0)continue;
            int life=num(enemy,"current_hp")+num(enemy,"block");
            if(life<hp){hp=life;target=i;}
            incoming+=Math.max(0,num(enemy,"move_adjusted_damage"))*Math.max(1,num(enemy,"move_hits"));
        }
        if(target<0)return null;
        int need=Math.max(0,incoming-num(player,"block")),energy=num(player,"energy"),n=cards.size();
        StringJoiner ids=new StringJoiner(",");
        for(Object raw:cards)ids.add(String.valueOf(((Map)raw).get("uuid")));
        double high=0;int chosen=-1;
        for(int mask=1;mask<(1<<n);mask++){
            int cost=0,damage=0,block=0,first=-1,utility=0,priority=-1;
            for(int i=0;i<n;i++)if((mask&(1<<i))!=0){
                Map card=(Map)cards.get(i);
                int price=num(card,"cost");
                if(!yes(card,"is_playable")||price<0||(cost+=price)>energy){first=-1;break;}
                int hit=Math.max(0,stats[i][0]),shield=Math.max(0,stats[i][1]);
                String id=String.valueOf(card.get("id"));
                if("Twin Strike".equals(id))hit*=2;
                damage+=hit;block+=shield;
                int bonus="Bash".equals(id)?3:("Pommel Strike".equals(id)||"Shrug It Off".equals(id))?2:0;
                utility+=bonus;
                int score=hit>=hp?10000:bonus*30+Math.min(shield,need)*2+hit;
                if(score>priority){priority=score;first=i;}
            }
            if(first<0)continue;
            double score=(damage>=hp?1000:0)+Math.min(hp,damage)+2.2*Math.min(need,block)+utility-.1*cost;
            if(score>high){high=score;chosen=first;}
        }
        if(chosen<0)return null;
        Map best=(Map)cards.get(chosen);
        String cmd="play "+(chosen+1)+(yes(best,"has_target")?" "+target:"");
        return new String[]{head+ids+"~"+cmd+"~"+best.get("uuid"),"出牌 · "+label(best)};
    }
    static String[] read()throws Exception{
        Method read=Class.forName("communicationmod.GameStateConverter").getDeclaredMethod("getGameState");
        read.setAccessible(true);Map gs=(Map)read.invoke(null);
        int[][] stats=new int[0][2];
        if("NONE".equals(String.valueOf(gs.get("screen_type")))&&gs.get("combat_state")!=null){
            Object player=Class.forName("com.megacrit.cardcrawl.dungeons.AbstractDungeon").getField("player").get(null);
            Object hand=player.getClass().getField("hand").get(player);
            List cards=(List)hand.getClass().getField("group").get(hand);
            stats=new int[cards.size()][2];
            for(int i=0;i<cards.size();i++){
                Object card=cards.get(i);
                stats[i][0]=card.getClass().getField("damage").getInt(card);
                stats[i][1]=card.getClass().getField("block").getInt(card);
            }
        }
        return pick(gs,stats);
    }
}
