package communicationmod.loopback;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.List;
import java.util.Locale;
import java.util.jar.JarFile;
import java.util.jar.JarEntry;
import java.util.concurrent.TimeUnit;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Explicit opt-in transport for CommunicationMod 1.2.1, preserving stdio semantics.
 *  The secret is not part of the command or sent over the socket.
 */
public final class SocketProcess extends Process {
    private final Socket socket;
    private final InputStream in;
    private final OutputStream out;
    private volatile boolean alive = true;
    private long pendingStartSince;
    private boolean startDispatched;
    volatile int reported=-1,pendingMode=-1;
    volatile String winData="";
    volatile int pendingWin=-1;
    synchronized void requestWin(boolean on){
        if(alive)pendingWin=on?1:0;
    }
    private synchronized int takeWin(){
        int m=pendingWin;pendingWin=-1;return m;
    }
    // One optional display switch then one mode prefix per authenticated state.
    // A stop gesture always has priority, even before the previous packet was sent.
    synchronized boolean requestMode(int mode){
        if(!alive||reported<0||!((mode>=0&&mode<=5)||(mode>=10&&mode<=17)))return false;
        if(pendingMode>=0&&mode!=0)return false;
        pendingMode=mode;
        return true;
    }
    private synchronized int takeMode(){
        int m=pendingMode;pendingMode=-1;return m;
    }
    private long lastCanonSeq;
    volatile String[] panel={"同步中","等待建议","","","","关","0"};
    volatile int automatic=0;
    final boolean[] glow={true,true,true};
    long markTime;
    String packet="";
    void repaint(){
        int group="1".equals(panel[6])?1:"2".equals(panel[6])?2:0;
        hints.show(glow[group]&&!packet.isEmpty()?packet:"0~~~clear~");
    }
    private final HintChannel hints=new HintChannel();
    private final int ascension;
    private final boolean heart;
    private final String seed;
    private static volatile SocketProcess prepared;
    private static volatile boolean polling;
    private static volatile long preparedAt;
    private static volatile boolean pairResolved;
    private static String cachedPair;
    private static long nextPoll;
    private static volatile String lastPollIssue="";

    public static final int PORT = 47801;
    private static final String PREFIX = "SB-STS1/6 ";
    private static final String SELECTOR = "spirebox-loopback";
    private static final String TOKEN_FILE = "spirebox-session.token";
    private static final String PAIR_RESOURCE = "/META-INF/spirebox-pair.token";
    private static final int MAX_LINE = 512;

    /** Only the binary-patched Mod calls this entry point. Refuse automatic startup
     * or missing/incompatible companion mods before dialing the service.
     * The standalone start() is for protocol testing, not a game launcher.
     */
    public static Process startFromMod(ProcessBuilder builder, boolean autoStart) throws IOException {
        List<String> cmd = builder.command();
        if (hasPairResource() || (!cmd.isEmpty() && SELECTOR.equals(cmd.get(0)))) {
            // Background preparation is only possible after mutual proof of an
            // explicitly started box; upstream's unattended runAtGameStart is
            // still barred when there is no authenticated pending connection.
            SocketProcess staged=prepared;
            if(staged!=null){
                prepared=null;
                return verifyModeOrReject(staged);
            }
            if (autoStart) throw new IOException("Disable CommunicationMod runAtGameStart; start manually");
            if(polling)throw new IOException("SpireBox pairing in progress; wait at the main menu");
            requireGameBridge();
            if(hasPairResource())return verifyModeOrReject((SocketProcess)dial(readPairedToken()));
            return verifyModeOrReject((SocketProcess)start(builder));
        }
        return start(builder);
    }

    /** Called on game's update thread. No network I/O on this thread when
     * auto-polling: a worker only prepares a verified pending socket. */
    static boolean canJoin() throws IOException {
        try {
            if(Boolean.TRUE.equals(Class.forName("communicationmod.CommandExecutor").getMethod("isInDungeon").invoke(null)))return true;
            return GamePreflight.isStableMainMenu();
        } catch(ReflectiveOperationException e){throw new IOException("无法读取游戏阶段",e);}
    }
    public static boolean pollStart(Process existing) {
        if(hasPairResource())PocketBar.tick(existing);
        if(!hasPairResource() || (existing!=null && existing.isAlive()))return false;
        if(prepared!=null){
            try {
                if(!canJoin()){
                    if(System.nanoTime()-preparedAt>TimeUnit.SECONDS.toNanos(60))throw new IOException("Timed out waiting for main menu");
                    return false;
                }
                return true;
            } catch(IOException unsafe){
                SocketProcess p=prepared; prepared=null;
                if(p!=null)p.rejectPreflight(unsafe);
                return false;
            }
        }
        if(polling||System.nanoTime()<nextPoll)return false;
        nextPoll=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
        try {
            if(!canJoin())return false;
            requireGameBridge();
        } catch(IOException unsafe){
            pollIssue(unsafe.getMessage());
            return false;
        }
        polling=true;
        Thread t=new Thread(new Runnable(){
            @Override public void run(){
                try {
                    SocketProcess p=(SocketProcess)dial(readPairedToken());
                    preparedAt=System.nanoTime();
                    prepared=p;
                    pollIssue("");
                } catch(ConnectException unavailable){
                    // Normal when no explicitly activated local service.
                } catch(IOException e){pollIssue("Pairing: "+e.getMessage());}
                finally{polling=false;}
            }
        },"spirebox-local-connect");
        t.setDaemon(true);t.start();
        return false;
    }
    private static void pollIssue(String text){
        if(text.equals(lastPollIssue))return;
        lastPollIssue=text;
        if(!text.isEmpty())System.err.println("SpireBox: "+text);
    }
    private static SocketProcess verifyModeOrReject(SocketProcess p)throws IOException {
        try {
            requireGameBridge();
            if(!canJoin())throw new IOException("请等待游戏画面稳定");
            CanonTransport.prepare();
            send(p.out,"SBHUD "+HintChannel.PROCESS+" W"+(PocketBar.winEnabled()?1:0));
            return p;
        } catch(IOException unsafe){
            p.rejectPreflight(unsafe);
            throw unsafe;
        }
    }
    private void rejectPreflight(IOException e){
        try {
            String reason=e.getMessage();
            if(reason==null)reason="Unable to verify game bridge";
            reason=reason.replace("\\","/").replace("\"","'").replace("\n"," ").replace("\r"," ");
            if(reason.length()>180)reason=reason.substring(0,180);
            out.write(("{\"error\":\"SpireBox preflight: "+reason+"\"}\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
        } catch(IOException ignored){} finally{destroy();}
        pollIssue(e.getMessage()==null?"Unsafe game preflight":e.getMessage());
    }

    public static boolean hasPairResource() {
        try {return pairedTokenOrNull()!=null;}
        catch(IOException e){pollIssue("Pair resource: "+e.getMessage());return false;}
    }
    private static String readPairedToken() throws IOException {
        String key=pairedTokenOrNull();
        if(key==null)throw new IOException("Pairing resource unavailable; re-export and import paired JAR");
        return key;
    }
    private static synchronized String pairedTokenOrNull()throws IOException {
        if(pairResolved)return cachedPair;
        // In a real MTS loader use the exact loaded CommunicationMod jarURL.
        // Some mobile classloaders omit META-INF resources from getResource.
        try {
            Class<?> loader=Class.forName("com.evacipated.cardcrawl.modthespire.Loader");
            Object[] mods=(Object[])loader.getField("MODINFOS").get(null);
            if(mods==null)throw new IOException("Mod list unavailable");
            Object cm=null;
            for(Object m:mods)if(m!=null && "CommunicationMod".equals(String.valueOf(m.getClass().getField("ID").get(m)))){
                if(cm!=null)throw new IOException("Duplicate CommunicationMod installed");
                cm=m;
            }
            if(cm==null)throw new IOException("CommunicationMod not present in loaded mod list");
            Object location=cm.getClass().getField("jarURL").get(cm);
            if(!(location instanceof URL)||!"file".equals(((URL)location).getProtocol()))
                throw new IOException("Loaded CommunicationMod local JAR path unavailable");
            try(JarFile jar=new JarFile(Paths.get(((URL)location).toURI()).toFile())){
                JarEntry entry=jar.getJarEntry(PAIR_RESOURCE.substring(1));
                if(entry!=null)try(InputStream in=jar.getInputStream(entry)){cachedPair=readToken(in);}
            }
        } catch(ClassNotFoundException host){
            // Standalone JVM harness (not a running game).
            try(InputStream in=SocketProcess.class.getResourceAsStream(PAIR_RESOURCE)){
                if(in!=null)cachedPair=readToken(in);
            }
        } catch(ReflectiveOperationException|java.net.URISyntaxException|LinkageError|RuntimeException e){
            throw new IOException("Unable to read loaded CommunicationMod pairing resource",e);
        }
        pairResolved=true;
        return cachedPair;
    }
    static void requireGameBridge() throws IOException {
        try {
            Class<?> loader=Class.forName("com.evacipated.cardcrawl.modthespire.Loader");
            Object[] mods=(Object[])loader.getField("MODINFOS").get(null);
            String c=null,b=null;int nc=0,nb=0;
            if(mods!=null)for(Object m:mods){
                if(m==null)continue;
                String id=String.valueOf(m.getClass().getField("ID").get(m));
                String version=String.valueOf(m.getClass().getField("ModVersion").get(m));
                if("CommunicationMod".equals(id)){c=version;nc++;}
                if("selfstsbridge".equals(id)){b=version;nb++;}
            }
            if(nc!=1||nb!=1||!"1.2.1".equals(c)||!"0.21.0".equals(b))throw new IOException("Require exact CommunicationMod 1.2.1 + SelfStsBridge 0.21.0");
            Class<?> rng=Class.forName("selfsts.bridge.RngStatePatch");
            if(rng.getField("VERSION").getInt(null)!=26)throw new IOException("Wrong SelfStsBridge state schema");

        } catch(ReflectiveOperationException|LinkageError|RuntimeException e) {
            throw new IOException("Unable to verify required game bridge",e);
        }
    }

    public static Process start(ProcessBuilder builder) throws IOException {
        List<String> cmd = builder.command();
        if (cmd.isEmpty() || !SELECTOR.equals(cmd.get(0))) return builder.start();
        if (cmd.size() != 1) throw new IOException("SpireBox loopback command takes no arguments");
        if(hasPairResource())return dial(readPairedToken());
        Path path=Paths.get(System.getProperty("spirebox.tokenFile",TOKEN_FILE));
        try(InputStream input=Files.newInputStream(path)){return dial(readToken(input));}
    }
    private static String readToken(InputStream input)throws IOException {
        ByteArrayOutputStream buf=new ByteArrayOutputStream(100);
        for(int i=0;i<=100;i++){
            int c=input.read();
            if(c==-1)break;
            if(i==100)throw new IOException("Invalid SpireBox pairing token");
            buf.write(c);
        }
        String text=new String(buf.toByteArray(),StandardCharsets.US_ASCII);
        if(!text.matches("[0-9a-f]{64}\\r?\\n?"))throw new IOException("Invalid SpireBox pairing token");
        return text.trim();
    }
    private static Process dial(String hex)throws IOException {
        byte[] key = decodeHex(hex);
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127,0,0,1}), PORT), 3000);
            s.setSoTimeout(5000);
            s.setTcpNoDelay(true);
            BufferedInputStream bin = new BufferedInputStream(s.getInputStream());
            OutputStream bout = s.getOutputStream();
            byte[] nonce = new byte[32]; new SecureRandom().nextBytes(nonce);
            String c = encodeHex(nonce);
            String challenge = line(bin, MAX_LINE);
            if (!challenge.matches("SB-STS1/6 SERVER [0-9a-f]{64} (0|[1-9]|1[0-9]|20) [01] [A-Z0-9]{1,20}"))
                throw new IOException("Wrong SpireBox V6 protocol; update game Mod");
            String[] fields=challenge.split(" ");
            String n=fields[2], mode=fields[3]+":"+fields[4]+":"+fields[5];
            int asc=Integer.parseInt(fields[3]); boolean heart="1".equals(fields[4]); String seed=fields[5];
            String args=n+":"+c+":"+mode;
            send(bout, PREFIX+"CLIENT "+c+" "+hmac(key,"client:"+args));
            String ack=line(bin,MAX_LINE);
            String expected=PREFIX+"OK "+hmac(key,"server:"+args);
            if (!MessageDigest.isEqual(ack.getBytes(StandardCharsets.US_ASCII), expected.getBytes(StandardCharsets.US_ASCII)))
                throw new IOException("SpireBox authentication failed");
            // Validate readiness before any game command can be received. The original
            // engine agent emits ready immediately, then loads the model.
            if (!"ready".equals(line(bin, MAX_LINE))) throw new IOException("Invalid SpireBox ready signal");
            s.setSoTimeout(0);
            return new SocketProcess(s, bin, bout,asc,heart,seed);
        } catch (GeneralSecurityException e) {
            try {s.close();} catch (IOException ignored) {}
            throw new IOException("SpireBox authentication unavailable", e);
        } catch (IOException|RuntimeException e) {
            try {s.close();} catch (IOException ignored) {}
            throw e;
        }
    }

    private SocketProcess(Socket s,InputStream bin,OutputStream bout,int ascension,boolean heart,String seed) {
        socket=s; this.ascension=ascension;this.heart=heart;this.seed=seed;
        // Preserve the upstream ready line for CommunicationMod's startup logic.
        SequenceInputStream stream = new SequenceInputStream(new ByteArrayInputStream("ready\n".getBytes(StandardCharsets.US_ASCII)), bin);
        in = new FilterInputStream(stream) {
            @Override public int read() throws IOException {
                try {
                    int b = super.read(); if (b == -1) throw new EOFException("SpireBox disconnected"); return b;
                } catch (IOException e) {destroy(); throw e;}
            }
            @Override public int read(byte[] b, int off, int len) throws IOException {
                try {
                    int n = super.read(b,off,len); if (n == -1) throw new EOFException("SpireBox disconnected"); return n;
                } catch (IOException e) {destroy(); throw e;}
            }
            @Override public void close() {destroy();}
        };
        out = new FilterOutputStream(bout) {
            private boolean boundary=true;
            private void prefix()throws IOException{
                if(!boundary)return;
                if(pendingWin>=0&&reported>=0){
                    int w=takeWin();
                    if(w>=0)this.out.write(("SBWIN "+w+"\n").getBytes(StandardCharsets.US_ASCII));
                }
                if(pendingMode<0)return;
                int m=takeMode();
                if((m>=0&&m<=5)||(m>=10&&m<=17)){
                    this.out.write(("SBMODE "+m+"\n").getBytes(StandardCharsets.US_ASCII));
                }
            }
            @Override public void write(int b) throws IOException {
                try { prefix();this.out.write(b);boundary=b==10; } catch (IOException e) { destroy(); throw e; }
            }
            @Override public void write(byte[] b, int off, int len) throws IOException {
                try { prefix();this.out.write(b,off,len);if(len>0)boundary=b[off+len-1]==10; } catch (IOException e) { destroy(); throw e; }
            }
            @Override public void flush() throws IOException {
                try { this.out.flush(); } catch (IOException e) { destroy(); throw e; }
            }
            @Override public void close() { destroy(); }
        };
    }
    /** Only loopback sessions suppress queued commands after disconnection. */
    public static boolean allowCommands(Process process) {
        return !(process instanceof SocketProcess) || process.isAlive();
    }
    private static boolean isStart(String command) {
        return command!=null && "start".equalsIgnoreCase(command.trim().split("\\s+",2)[0]);
    }
    /** Queue-level latch: keep the first START pending while the user exits
     * BaseMod Config. Once the menu is stable let dispatch recheck all profile
     * conditions. No new start is ever sent automatically on a later run.
     */
    public static boolean allowQueued(Process process,Object command) {
        if(!allowCommands(process))return false;
        if(!(process instanceof SocketProcess)||!(command instanceof String)||!isStart((String)command))return true;
        return false; // never launch a run
    }
    public static boolean allowCommand(Process process,String command){
        if(command==null||command.isEmpty()||!allowCommands(process))return false;
        if(!(process instanceof SocketProcess))return true;
        if(isStart(command))return false;
        if(command.equals("state")||command.matches("wait [0-9]+")||command.startsWith("spirebox-canon "))return true;
        try {
            return Boolean.TRUE.equals(Class.forName("communicationmod.CommandExecutor").getMethod("isInDungeon").invoke(null));
        }catch(ReflectiveOperationException e){return false;}
    }
    /** Consume reserved TCP canonical requests before any game executor. False
     * means this is an ordinary command, true always means NO game dispatch. */
    public static boolean consumeCanonical(Process process,String command){
        if(command!=null&&command.startsWith("spirebox-mode hud ")){
            if(process instanceof SocketProcess && process.isAlive() && command.length()<20000){
                String payload=command.substring(18);
                if(payload.startsWith("b64:"))try{
                    payload=new String(java.util.Base64.getDecoder().decode(payload.substring(4)),StandardCharsets.UTF_8);
                }catch(IllegalArgumentException bad){return true;}
                String[] rows=payload.split("[|]",-1);
                if((rows.length==7||rows.length==8)&&rows[5].matches("[0-7]")&&rows[6].matches("[0-2]")){
                    SocketProcess s=(SocketProcess)process;
                    if(!rows[6].equals(s.panel[6])||!rows[0].equals(s.panel[0])){
                        s.packet="";
                        s.repaint();
                    }
                    s.winData=rows.length==8&&rows[7].length()<=360?rows[7]:"";
                    s.panel=rows.length==7?rows:java.util.Arrays.copyOf(rows,7);
                    s.automatic=rows[5].charAt(0)-48;
                }
            }
            return true;
        }
        if(command!=null&&command.startsWith("spirebox-mode ")){
            if(process instanceof SocketProcess && process.isAlive()&&command.matches("spirebox-mode [012]"))
                ((SocketProcess)process).reported=command.charAt(command.length()-1)-48;
            return true;
        }
        if(command!=null&&command.startsWith("spirebox-hint ")){
            if(process instanceof SocketProcess && process.isAlive()){SocketProcess s=(SocketProcess)process;s.markTime=System.nanoTime();s.packet=command.substring(14);s.repaint();}
            return true;
        }
        if(command==null||!command.trim().toLowerCase(Locale.ROOT).startsWith("spirebox-canon"))return false;
        if(!(process instanceof SocketProcess))return true;
        SocketProcess peer=(SocketProcess)process;
        try {
            if(!peer.isAlive())throw new IOException("Canonical request before authenticated START");
            if(!command.matches("spirebox-canon [1-9][0-9]{0,15}"))throw new IOException("Malformed canonical request");
            long seq=Long.parseLong(command.substring("spirebox-canon ".length()));
            if(seq>9007199254740991L||seq<peer.lastCanonSeq)throw new IOException("Invalid or stale canonical request sequence");
            CanonTransport.request(seq);
            peer.lastCanonSeq=seq;
        } catch(IOException|RuntimeException e){
            System.err.println("SpireBox canonical request refused: "+e.getMessage());
            // Do not inject unordered errors into the game-state writer's stream.
            // The Python side must stop safely on closed/missing canonical reply.
            peer.destroy();
        }
        return true;
    }
    @Override public InputStream getInputStream() { return in; }
    @Override public OutputStream getOutputStream() { return out; }
    @Override public InputStream getErrorStream() { return new ByteArrayInputStream(new byte[0]); }
    @Override public boolean isAlive() { return alive; }
    @Override public void destroy() { alive=false; try {socket.close();} catch(IOException ignored) {} }
    @Override public Process destroyForcibly() { destroy(); return this; }
    @Override public int exitValue() { if(alive) throw new IllegalThreadStateException(); return 0; }
    @Override public int waitFor() throws InterruptedException { while(alive) Thread.sleep(20); return 0; }
    @Override public boolean waitFor(long time, TimeUnit unit) throws InterruptedException {
        long nanos=unit.toNanos(time), start=System.nanoTime();
        while(alive && System.nanoTime()-start<nanos) Thread.sleep(10);
        return !alive;
    }
    private static String line(InputStream in,int cap) throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        while(bytes.size()<cap) {
            int b=in.read(); if(b==-1)throw new EOFException();
            if(b=='\n')return new String(bytes.toByteArray(),StandardCharsets.US_ASCII);
            if(b<32||b>126)throw new IOException("Invalid handshake byte");
            bytes.write(b);
        }
        throw new IOException("Oversized handshake");
    }
    private static void send(OutputStream out,String msg) throws IOException {
        out.write((msg+"\n").getBytes(StandardCharsets.US_ASCII)); out.flush();
    }
    private static byte[] decodeHex(String h) {
        byte[] b=new byte[h.length()/2];
        for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(h.substring(2*i,2*i+2),16);
        return b;
    }
    private static String encodeHex(byte[] b) {
        StringBuilder s=new StringBuilder(2*b.length);
        for(byte x:b)s.append(String.format(java.util.Locale.ROOT,"%02x",x & 255));
        return s.toString();
    }
    private static String hmac(byte[] key,String message) throws GeneralSecurityException {
        Mac m=Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(key,"HmacSHA256"));
        return encodeHex(m.doFinal(message.getBytes(StandardCharsets.US_ASCII)));
    }
}
