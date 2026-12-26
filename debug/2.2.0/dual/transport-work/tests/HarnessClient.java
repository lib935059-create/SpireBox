import communicationmod.loopback.SocketProcess;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Simulated game endpoint; loads transport from the actual patched jar. */
public class HarnessClient {
    public static void main(String[] args)throws Exception {
        if(args.length!=0 && args[0].equals("legacy")){
            Process p=SocketProcess.start(new ProcessBuilder("printf","legacy-ok"));
            BufferedReader a=new BufferedReader(new InputStreamReader(p.getInputStream(),"UTF-8"));
            if(!"legacy-ok".equals(a.readLine()))throw new IOException("Legacy launch failed");
            return;
        }
        if(args.length!=0 && args[0].equals("guard")){
            try {
                SocketProcess.startFromMod(new ProcessBuilder("spirebox-loopback"),true);
                throw new AssertionError("Autostart permitted");
            } catch(IOException expected){
                if(!expected.getMessage().contains("manually"))throw expected;
            }
            try {
                SocketProcess.startFromMod(new ProcessBuilder("spirebox-loopback"),false);
                throw new AssertionError("Missing game bridge accepted");
            } catch(IOException expected){
                if(!expected.getMessage().contains("verify required game bridge"))throw expected;
            }
            if(SocketProcess.allowCommand(null,null)||SocketProcess.allowCommand(null,""))
                throw new AssertionError("Null or empty command permitted");
            if(!SocketProcess.allowCommand(null,"state"))
                throw new AssertionError("Legacy command blocked");
            System.out.println("PASS autostart and missing game bridge rejected; null/empty command blocked");
            return;
        }
        Process p=SocketProcess.start(new ProcessBuilder("spirebox-loopback"));
        BufferedReader game=new BufferedReader(new InputStreamReader(System.in,StandardCharsets.UTF_8));
        BufferedReader ai=new BufferedReader(new InputStreamReader(p.getInputStream(),StandardCharsets.UTF_8));
        BufferedWriter toAI=new BufferedWriter(new OutputStreamWriter(p.getOutputStream(),StandardCharsets.UTF_8));
        try {
            if(!"ready".equals(ai.readLine())) throw new IOException("Lost ready");
            System.out.println("ready");
            for(String s;(s=game.readLine())!=null;){
                toAI.write(s); toAI.write('\n');toAI.flush();
                String command=ai.readLine();
                if(command==null) break;
                System.out.println(command);
            }
        } catch(EOFException e){
            if(p.isAlive())throw new IOException("Dead socket still alive");
            if(SocketProcess.allowCommands(p))throw new IOException("Stale commands allowed");
            if(SocketProcess.allowCommand(p,"play 1"))throw new IOException("Post-EOF command allowed");
            System.err.println("closed cleanly");
        } finally {p.destroy();}
    }
}
