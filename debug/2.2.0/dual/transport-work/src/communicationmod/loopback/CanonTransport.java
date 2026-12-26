package communicationmod.loopback;

import java.io.*;
import java.lang.reflect.*;
import java.net.URL;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.jar.*;

/** Authenticated transport-only access to SelfStsBridge's existing READ-ONLY
 * canonical reply facility. No UDP socket, no game/profile writes, no arbitrary
 * HudOverlay JSON. The manifest is the exact official native v1.8.1 field list.
 */
final class CanonTransport {
    private static final String RESOURCE="/META-INF/spirebox-canonical-fields.json";
    private static final String PROPERTY="selfsts.canon.fields";
    static final String SHA256="0604b4325eef45626a9210212bf4745d73fbdb5cabbaa68b92b46fb3645464b9";
    private static final int BYTES=85849;
    private static Method accept;
    private static Path manifest;
    private CanonTransport(){}

    static synchronized void prepare()throws IOException {
        try {prepareImpl();}
        catch(RuntimeException|LinkageError e){throw new IOException("Unable to safely prepare canonical recovery",e);}
    }
    private static void prepareImpl()throws IOException {
        String udp=System.getProperty("selfsts.hud.port");
        if(udp!=null&&!udp.trim().isEmpty()&&!"0".equals(udp.trim()))throw new IOException("Disable independent SelfStsBridge UDP HUD port for TCP recovery");
        String prior=System.getProperty(PROPERTY);
        if(manifest!=null&&accept!=null){
            if(!manifest.toString().equals(prior))throw new IOException("Canonical fields property changed");
            verifyFile(manifest);
            return;
        }
        if(prior!=null&&!prior.isEmpty())throw new IOException("Conflicting canonical fields property; restart game without external HUD configuration");
        Method method;
        try {
            Class<?> hud=Class.forName("selfsts.bridge.HudOverlay");
            method=hud.getDeclaredMethod("accept",String.class);
            if(!Modifier.isStatic(method.getModifiers())||method.getReturnType()!=boolean.class)
                throw new IOException("Unsupported SelfStsBridge canonical API");
            method.setAccessible(true);
        } catch(ReflectiveOperationException|LinkageError|RuntimeException e){
            throw new IOException("SelfStsBridge canonical API unavailable",e);
        }
        byte[] bytes=readResource();
        verify(bytes);
        // Amethyst's -Djava.io.tmpdir may be app-external emulated storage.
        // On Android use the launcher's actual app-private files ancestor of
        // the resolved Java runtime. Never write into the runtime or game dir.
        String home=System.getProperty("java.home"),tmp=System.getProperty("java.io.tmpdir");
        String version=System.getProperty("os.version","");
        Path dataRoot=Paths.get("/data");
        boolean android=isAndroid(home,tmp,version,dataRoot);
        Path base=chooseTempRoot(home,tmp,version,dataRoot);
        Path path=null;
        try {
            path=createProtectedFile(base,bytes,android);
            if(System.getProperty(PROPERTY)!=null&&!System.getProperty(PROPERTY).isEmpty())
                throw new IOException("Canonical field property changed while preparing");
            Path dir=path.getParent();
            // deleteOnExit removes file first, then its unique owner-only directory.
            dir.toFile().deleteOnExit();path.toFile().deleteOnExit();
            System.setProperty(PROPERTY,path.toString());
            manifest=path;accept=method;
            System.err.println("SpireBox: exact canonical fields prepared for authenticated TCP recovery");
        } catch(IOException|RuntimeException e){
            if(path!=null)cleanup(path,path.getParent());
            if(e instanceof IOException)throw (IOException)e;
            throw new IOException("Unable to prepare private canonical field manifest",e);
        }
    }
    private static boolean isAndroid(String home,String tmp,String osVersion,Path dataRoot){
        if(osVersion!=null&&osVersion.startsWith("Android-"))return true;
        if(home!=null&&!home.isEmpty()&&Paths.get(home).toAbsolutePath().normalize().startsWith(dataRoot.toAbsolutePath().normalize()))return true;
        return tmp!=null&&(tmp.startsWith("/storage/")||tmp.startsWith("/sdcard/"));
    }
    // dataRoot is hardcoded /data in production; injected only in JVM fixture
    // by package-private function call, never from config, network or game.
    static Path chooseTempRoot(String home,String tmp,String osVersion,Path dataRoot)throws IOException {
        if(isAndroid(home,tmp,osVersion,dataRoot)){
            if(home==null||home.isEmpty())throw new IOException("Launcher private Java runtime path unavailable");
            Path realData=dataRoot.toRealPath();
            Path realHome=Paths.get(home).toRealPath();
            if(!realHome.startsWith(realData))throw new IOException("Java runtime outside launcher private app storage");
            Path relative=realData.relativize(realHome);
            int filesIndex;
            if(relative.getNameCount()>=4&&"data".equals(relative.getName(0).toString()))filesIndex=2;
            else if(relative.getNameCount()>=5&&"user".equals(relative.getName(0).toString())&&relative.getName(1).toString().matches("[0-9]{1,6}"))filesIndex=3;
            else throw new IOException("Unrecognized Android private Java runtime path");
            if(!relative.getName(filesIndex-1).toString().matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")||
               !Files.isDirectory(realHome,LinkOption.NOFOLLOW_LINKS))
                throw new IOException("无法确认启动器私有目录");
            // Java may be in a versioned runtime, cache or app-specific directory.
            Path app=realData.resolve(relative.subpath(0,filesIndex));
            Path files=app.resolve("files");
            if(!Files.getOwner(app).equals(Files.getOwner(realHome))||
               !Files.getOwner(app).equals(Files.getOwner(Paths.get("/proc/self").toRealPath())) && realData.equals(Paths.get("/data")))
                throw new IOException("启动器与运行环境所有者不一致");
            if(!Files.isDirectory(files,LinkOption.NOFOLLOW_LINKS)||!files.toRealPath().equals(files)||
               !Files.getOwner(files,LinkOption.NOFOLLOW_LINKS).equals(Files.getOwner(realHome,LinkOption.NOFOLLOW_LINKS))||
               Files.getPosixFilePermissions(files,LinkOption.NOFOLLOW_LINKS).contains(PosixFilePermission.OTHERS_WRITE))
                throw new IOException("Unable to verify launcher-private files owner and permissions");
            return files;
        }
        if(tmp==null||tmp.isEmpty())throw new IOException("JVM temporary directory unavailable");
        Path base=Paths.get(tmp).toRealPath();
        if(!Files.isDirectory(base,LinkOption.NOFOLLOW_LINKS))throw new IOException("JVM temporary directory unavailable");
        return base;
    }
    static Path createProtectedFile(Path base,byte[] bytes,boolean requireBaseOwner)throws IOException {
        verify(bytes);
        Set<PosixFilePermission> dirPerm=PosixFilePermissions.fromString("rwx------");
        Set<PosixFilePermission> filePerm=PosixFilePermissions.fromString("rw-------");
        Path dir=null,path=null;
        try {
            if(!Files.isDirectory(base,LinkOption.NOFOLLOW_LINKS)||!base.toRealPath().equals(base))
                throw new IOException("Canonical base is not a verified directory");
            dir=Files.createTempDirectory(base,"spirebox-canon-",PosixFilePermissions.asFileAttribute(dirPerm));
            if(!Files.getPosixFilePermissions(dir,LinkOption.NOFOLLOW_LINKS).equals(dirPerm)||
               !dir.toRealPath().getParent().equals(base)||
               (requireBaseOwner&&!Files.getOwner(dir,LinkOption.NOFOLLOW_LINKS).equals(Files.getOwner(base,LinkOption.NOFOLLOW_LINKS))))
                throw new IOException("Canonical temp directory is not owner-only in verified base");
            path=dir.resolve("canonical_fields.json");
            Files.createFile(path,PosixFilePermissions.asFileAttribute(filePerm));
            if(!Files.getPosixFilePermissions(path,LinkOption.NOFOLLOW_LINKS).equals(filePerm)||
               !path.toRealPath().getParent().equals(dir)||
               !Files.getOwner(path,LinkOption.NOFOLLOW_LINKS).equals(Files.getOwner(dir,LinkOption.NOFOLLOW_LINKS)))
                throw new IOException("Canonical temp file is not owner-only");
            Files.write(path,bytes,StandardOpenOption.WRITE,StandardOpenOption.TRUNCATE_EXISTING,LinkOption.NOFOLLOW_LINKS);
            verifyFile(path);
            return path;
        } catch(IOException|RuntimeException e){
            cleanup(path,dir);
            if(e instanceof IOException)throw (IOException)e;
            throw new IOException("Unable to create owner-only canonical field manifest",e);
        }
    }
    private static void cleanup(Path file,Path dir){
        if(file!=null)try{Files.deleteIfExists(file);}catch(IOException ignored){}
        if(dir!=null)try{Files.deleteIfExists(dir);}catch(IOException ignored){}
    }
    static synchronized void request(long seq)throws IOException {
        if(seq<1||seq>9007199254740991L)throw new IOException("Invalid canonical request sequence");
        prepare();
        try {
            Class<?> commands=Class.forName("communicationmod.CommandExecutor");
            if(!Boolean.TRUE.equals(commands.getMethod("isInDungeon").invoke(null)))
                throw new IOException("Canonical request requires an active fresh game");
            if(!Boolean.TRUE.equals(accept.invoke(null,"{\"canon\":{\"seq\":"+seq+"}}")))
                throw new IOException("SelfStsBridge refused canonical request");
        } catch(ReflectiveOperationException|LinkageError|RuntimeException e){
            throw new IOException("Canonical request failed",e);
        }
    }
    private static void verifyFile(Path path)throws IOException {
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)!=BYTES)
            throw new IOException("Canonical field manifest missing or wrong length");
        verify(Files.readAllBytes(path));
    }
    private static void verify(byte[] bytes)throws IOException {
        if(bytes.length!=BYTES)throw new IOException("Canonical field manifest wrong length");
        try {
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder hex=new StringBuilder();
            for(byte b:digest)hex.append(String.format(Locale.ROOT,"%02x",b&255));
            if(!SHA256.equals(hex.toString()))throw new IOException("Canonical field manifest SHA-256 mismatch");
        } catch(NoSuchAlgorithmException e){throw new IOException("SHA-256 unavailable",e);}
    }
    private static byte[] bounded(InputStream input)throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream(BYTES);
        byte[] block=new byte[4096];int n;
        while((n=input.read(block))!=-1){
            if(out.size()+n>BYTES)throw new IOException("Canonical field resource oversized");
            out.write(block,0,n);
        }
        return out.toByteArray();
    }
    private static byte[] readResource()throws IOException {
        // Match SocketProcess's V2 mobile resource lookup: only the exact
        // currently loaded local CommunicationMod JAR, never scan other folders.
        try {
            Class<?> loader=Class.forName("com.evacipated.cardcrawl.modthespire.Loader");
            Object[] mods=(Object[])loader.getField("MODINFOS").get(null);
            Object cm=null;
            if(mods!=null)for(Object m:mods)if(m!=null&&"CommunicationMod".equals(String.valueOf(m.getClass().getField("ID").get(m)))){
                if(cm!=null)throw new IOException("Duplicate CommunicationMod installed");
                cm=m;
            }
            if(cm==null)throw new IOException("Loaded CommunicationMod JAR unavailable");
            Object location=cm.getClass().getField("jarURL").get(cm);
            if(!(location instanceof URL)||!"file".equals(((URL)location).getProtocol()))
                throw new IOException("Loaded CommunicationMod local JAR unavailable");
            try(JarFile jar=new JarFile(Paths.get(((URL)location).toURI()).toFile())){
                JarEntry entry=jar.getJarEntry(RESOURCE.substring(1));
                if(entry==null)throw new IOException("Canonical field resource missing; import new paired V3 JAR");
                try(InputStream in=jar.getInputStream(entry)){return bounded(in);}
            }
        } catch(ClassNotFoundException host){
            // Standalone JVM-only fixture. Real MTS must identify its actual JAR.
            try(InputStream in=CanonTransport.class.getResourceAsStream(RESOURCE)){
                if(in==null)throw new IOException("Canonical field resource missing");
                return bounded(in);
            }
        } catch(ReflectiveOperationException|java.net.URISyntaxException|LinkageError|RuntimeException e){
            throw new IOException("Unable to find canonical field resource",e);
        }
    }
}
