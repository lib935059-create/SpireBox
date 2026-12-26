package io.spirebox.mobile;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

// Plain files shared by :engine and the UI. Never share a SharedPreferences cache across processes.
final class RecoveryPlan {
    private static final long WINDOW=300000L;
    private static final int LIMIT=3;
    private final File request, history;
    RecoveryPlan(File home) {
        request=new File(home,"engine-request");
        history=new File(home,"engine-attempts");
    }
    private static void put(File dst,String value)throws IOException {
        File temp=File.createTempFile("sb-", ".tmp", dst.getParentFile());
        try {
            Files.write(temp.toPath(),value.getBytes(StandardCharsets.UTF_8));
            Files.move(temp.toPath(),dst.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally {temp.delete();}
    }
    private static String read(File f) {
        try{return new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8);}
        catch(IOException e){return "";}
    }
    String begin(String version)throws IOException {
        if (!"1.7.4".equals(version) && !"1.9.0".equals(version)) throw new IOException("Not a supported STS2 target");
        String token=version+"-"+UUID.randomUUID();
        put(request,token);
        return token;
    }
    boolean requested(){return request.isFile();}
    void cancel(){request.delete();}
    String target(String delivered) {
        String saved=read(request);
        if(!saved.matches("1\\.(7\\.4|9\\.0)-[0-9a-f-]{36}") || (delivered!=null&&!saved.equals(delivered)))return null;
        return saved;
    }
    // Only :engine writes history. An explicit new launch always starts a new session.
    int record(String token,long now)throws IOException {
        String[] data=read(history).split(" ");
        if(!data[0].equals(token)) {
            put(history,token+" 0");
            return 0;
        }
        ArrayList<Long> recent=new ArrayList<>();
        int attempts;
        try {
            attempts=Integer.parseInt(data[1]);
            for(int i=2;i<data.length;i++){
                long t=Long.parseLong(data[i]);
                if(t<=now && now-t<WINDOW)recent.add(t);
            }
        }catch(RuntimeException bad){throw new IOException("invalid restart history",bad);}
        if(recent.size()>=LIMIT)return -1;
        recent.add(now);
        StringBuilder next=new StringBuilder(token).append(" ").append(++attempts);
        for(long t:recent)next.append(" ").append(t);
        put(history,next.toString());
        return attempts;
    }
    int previousAttempts(){
        String[] data=read(history).split(" ");
        if(data.length<2)return 0;
        try{return Integer.parseInt(data[1]);}catch(NumberFormatException e){return 0;}
    }
    int count(){
        String[] data=read(history).split(" ");
        if(data.length<2||!data[0].equals(read(request)))return 0;
        try{return Integer.parseInt(data[1]);}catch(NumberFormatException e){return 0;}
    }
}
