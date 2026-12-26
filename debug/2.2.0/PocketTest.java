package communicationmod.loopback;
import java.util.*;
public class PocketTest {
 static Map<String,Object> m(Object... kv){
  Map<String,Object> data=new HashMap<>();
  for(int i=0;i<kv.length;i+=2)data.put((String)kv[i],kv[i+1]);return data;
 }
 static void check(boolean yes){if(!yes)throw new AssertionError();}
 public static void main(String[] argv)throws Exception{
  Map<String,Object> enemy=m("current_hp",20,"move_adjusted_damage",7,"move_hits",1);
  Map<String,Object> a=m("name","Strike","id","Strike_R","uuid","001","has_target",true,"is_playable",true,"cost",1);
  Map<String,Object> b=m("name","Defend","id","Defend_R","uuid","002","has_target",false,"is_playable",true,"cost",1);
  Map<String,Object> game=m("class","IRONCLAD","floor",3,"screen_type","NONE","room_phase","COMBAT","combat_state",m("player",m("energy",1),"hand",Arrays.asList(a,b),"monsters",Arrays.asList(enemy)));
  int[][] powers={{6,-1},{-1,5}};
  check(Pocket.pick(game,powers)[0].equals("3~NONE~001,002~play 2~002"));
  enemy.put("current_hp",6);
  check(Pocket.pick(game,powers)[0].endsWith("play 1 0~001"));
  a.put("cost",2);b.put("is_playable",false);check(Pocket.pick(game,powers)==null);
  game.put("screen_type","CARD_REWARD");game.put("screen_state",m("cards",Arrays.asList(a,m("name","Offering","id","Offering"))));
  check(Pocket.pick(game,powers)[0].contains("choose 1"));
  game.put("screen_type","MAP");game.put("current_hp",12);game.put("max_hp",80);game.put("screen_state",m("next_nodes",Arrays.asList(m("symbol","E"),m("symbol","R"))));
  check(Pocket.pick(game,powers)[0].contains("choose 1"));
  game.put("class","SILENT");check(Pocket.pick(game,powers)==null);
  System.out.println("Packaged standalone planner PASS: defence, lethal, cost, reward, map, unsupported role");
 }
}
