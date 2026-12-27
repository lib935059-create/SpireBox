package io.spirebox.mobile;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.Locale;

/** Only fixed Apotheosis data files. No downloaded executable code, redirects or caller-provided URLs. */
final class Sts1Models {
    static final String BASE="https://raw.githubusercontent.com/StS-Apotheosis/Apotheosis/ba82b87f88818657d3c4fc873dbd2e1fde564421/models/";
    static final String[] NAMES={"pi3c10","w_p3c10","v_c10"};
    static final String[] LABELS={"出牌模型","地图估值","战斗估值"};
    static final long[] BYTES={51127252L,51116438L,51112750L};
    static final String[] SHA={
        "c2013b6a9f78f9ae303b4f5d781064c20a7915caa0cbe88c8f6d22eff7f91a65",
        "ada7f1b2aa89c7a0f372dacf009a5b7210c752bd063176decd56af7b41f828e0",
        "9931d046bd5697b9e247a0b8a2473b7d5de78d3720b35dd230c6f2e714daaffb"};
    static final String[] PACKED={"",
        "a3d80656c6ff960183a15adb7d0a8e71428f8444bdbe2660a3b0e450f00ea7ef",
        "395be4b41b488eee67d16ae8f490504a262f7f892844610840d09b5885d62879"};
    static final long PACKED_BYTES=58118528L;
    interface Status { void set(String s) throws IOException; }
    interface Open { HttpURLConnection connect(URL url)throws IOException; }
    private final File root;
    private final Open open;
    Sts1Models(File live){this(live,u->(HttpURLConnection)u.openConnection());}
    Sts1Models(File live, Open transport){root=new File(live,"models");open=transport;}
    File file(int i,String leaf){return new File(new File(root,NAMES[i]),leaf);}
    File raw(int i){return file(i,"agent.npz");}
    File packed(int i){return file(i,"agent.bin");}
    File part(int i){return file(i,"agent.npz.part");}
    boolean ready(int i){
        return raw(i).length()==BYTES[i] || (i>0&&packed(i).length()==PACKED_BYTES);
    }
    int mask(){int m=0;for(int i=0;i<3;i++)if(ready(i))m|=1<<i;return m;}
    static String sha(File file)throws IOException{
        try{
            MessageDigest h=MessageDigest.getInstance("SHA-256");
            try(InputStream in=new BufferedInputStream(new FileInputStream(file))){
                byte[] buf=new byte[131072];int n;
                while((n=in.read(buf))!=-1)h.update(buf,0,n);
            }
            StringBuilder s=new StringBuilder(64);
            for(byte b:h.digest())s.append(String.format(Locale.ROOT,"%02x",b&255));
            return s.toString();
        }catch(NoSuchAlgorithmException e){throw new IOException("系统缺少 SHA-256",e);}
    }
    boolean verified(int i)throws IOException{
        if(i>0&&packed(i).length()==PACKED_BYTES&&sha(packed(i)).equals(PACKED[i]))return true;
        return raw(i).length()==BYTES[i]&&sha(raw(i)).equals(SHA[i]);
    }
    private static void mkdir(File dir)throws IOException{
        if(!dir.isDirectory()&&!dir.mkdirs()&&!dir.isDirectory())throw new IOException("无法准备模型目录");
    }
    private void install(int i,File f)throws IOException{
        if(f.length()!=BYTES[i]||!sha(f).equals(SHA[i])){
            Files.deleteIfExists(f.toPath());
            throw new IOException("完整性校验失败，请重试或导入原版 NPZ");
        }
        mkdir(raw(i).getParentFile());
        Files.move(f.toPath(),raw(i).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        Files.deleteIfExists(part(i).toPath());
    }
    int accept(InputStream in,Status cb)throws IOException{
        mkdir(root);
        File t=File.createTempFile("incoming-", ".part",root);
        try{
            try(FileOutputStream dest=new FileOutputStream(t)){
                byte[] buf=new byte[131072];long n=0;int r;
                while((r=in.read(buf))!=-1){
                    n+=r;if(n>BYTES[0])throw new IOException("文件过大，请选择塔一的原版 agent.npz");
                    dest.write(buf,0,r);cb.set("读取本机文件 · "+(n>>20)+" MiB");
                }
                dest.getFD().sync();
            }
            for(int i=0;i<3;i++)if(t.length()==BYTES[i]){
                cb.set("校验"+LABELS[i]);install(i,t);return i;
            }
            throw new IOException("未识别的文件，请选择原版 agent.npz");
        }finally{t.delete();}
    }
    void fetch(int i,Status cb)throws IOException{
        if(i<0||i>=3)throw new IOException("无效的模型");
        cb.set("校验"+LABELS[i]+"…");
        if(verified(i))return;
        File t=part(i);
        mkdir(t.getParentFile());
        if(t.length()==BYTES[i]){
            if(sha(t).equals(SHA[i])){install(i,t);return;}
            Files.delete(t.toPath());
        }
        if(t.length()>BYTES[i])Files.delete(t.toPath());
        long start=t.length();
        if(t.getParentFile().getUsableSpace()<BYTES[i]-start+12L*1024*1024)
            throw new IOException("剩余空间不足，请先清理存储空间");
        cb.set(LABELS[i]+" · 正在连接 GitHub…");
        HttpURLConnection c=open.connect(new URL(BASE+NAMES[i]+"/agent.npz"));
        try{
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(16000);c.setReadTimeout(28000);c.setUseCaches(false);
            c.setRequestProperty("Accept-Encoding","identity");
            if(start>0)c.setRequestProperty("Range","bytes="+start+"-");
            int status=c.getResponseCode();
            if(status==206){
                String range="bytes "+start+"-"+(BYTES[i]-1)+"/"+BYTES[i];
                if(!range.equals(c.getHeaderField("Content-Range")))throw new IOException("服务器续传范围异常");
            }else if(status==200)start=0;
            else{
                if(status==416)Files.deleteIfExists(t.toPath());
                throw new IOException("GitHub 返回 "+status+"，可重试或导入本地文件");
            }
            long size=c.getContentLengthLong();
            if(size>=0&&size!=BYTES[i]-start)throw new IOException("服务器文件大小异常");
            try(InputStream in=new BufferedInputStream(c.getInputStream(),131072);
                FileOutputStream dest=new FileOutputStream(t,start>0)){
                long done=start;int n,pct=-1;byte[] buf=new byte[131072];
                while((n=in.read(buf))!=-1){
                    if(done+n>BYTES[i])throw new IOException("下载超出预期大小");
                    dest.write(buf,0,n);done+=n;
                    int next=(int)(100*done/BYTES[i]);
                    if(next!=pct){pct=next;cb.set(LABELS[i]+" · "+pct+"%");}
                }
                dest.getFD().sync();
                if(done!=BYTES[i])throw new EOFException("连接中断，可继续下载");
            }
            cb.set("校验"+LABELS[i]+"…");install(i,t);
        }finally{c.disconnect();}
    }
}
