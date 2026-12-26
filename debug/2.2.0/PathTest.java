package communicationmod.loopback;
import java.nio.file.*;
import java.io.*;
public class PathTest{
 public static void main(String[] args)throws Exception{
 Path base=Files.createTempDirectory("test").toRealPath();
 Path root=Files.createDirectories(base.resolve("user/0/com.example.game/files"));
 for(String s:new String[]{"runtimes/Internal","runtimes/JRE17","runtime/mobile/jre"}){
 Path h=Files.createDirectories(root.resolve(s));
 if(!CanonTransport.chooseTempRoot(h.toString(),"","Android-",base).equals(root))throw new AssertionError();
 }
 for(Path h:new Path[]{Files.createDirectories(base.resolve("media/0/com.example.game/files/jre")),Files.createTempDirectory("external")}){
 try{CanonTransport.chooseTempRoot(h.toString(),"","Android-",base);throw new AssertionError();}catch(IOException ok){}
 }
 System.out.println("private runtime layouts and external rejection PASS");
 }
}
