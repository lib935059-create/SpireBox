package io.spirebox.mobile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.security.MessageDigest;
import java.util.zip.*;
// Template is public and unpaired. Private ephemeral token written only into user's SAF copy.
final class PairedJar {
    static final String TOKEN="META-INF/spirebox-pair.token";
    // SAF-local migration: compare all entry names/contents against the signed
    // app's known template, with strict bounded input. Never load classes.
    static final int MAX_ENTRY=4*1024*1024,MAX_TOTAL=12*1024*1024,MAX_ENTRIES=2048;
    static class Scan{
        final Map<String,String> entries=new HashMap<>();
        String token;
    }
    static Scan scan(InputStream input,boolean paired)throws IOException{
        if(input==null)throw new IOException("无法读取 JAR");
        Scan result=new Scan();Set<String> seen=new HashSet<>();int total=0,count=0;
        try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(input))){
            ZipEntry e;byte[] buffer=new byte[16384];
            while((e=z.getNextEntry())!=null){
                String name=e.getName();
                if(++count>MAX_ENTRIES||name.length()>512||!seen.add(name))throw new IOException("JAR 项目重复或超限");
                boolean token=TOKEN.equals(name);
                if(token&&!paired)throw new IOException("模板异常");
                MessageDigest md=MessageDigest.getInstance("SHA-256");
                ByteArrayOutputStream secret=token?new ByteArrayOutputStream():null;int length=0,n;
                while((n=z.read(buffer))!=-1){
                    length+=n;total+=n;
                    if(length>MAX_ENTRY||total>MAX_TOTAL||(token&&length>65))throw new IOException("JAR 数据超限");
                    if(token)secret.write(buffer,0,n);else md.update(buffer,0,n);
                }
                if(token){
                    String key=new String(secret.toByteArray(),StandardCharsets.US_ASCII);
                    if(!key.matches("[0-9a-f]{64}\n"))throw new IOException("配对资源无效");
                    result.token=key.substring(0,64);
                }else result.entries.put(name,Base64.getEncoder().encodeToString(md.digest()));
            }
        }catch(java.security.NoSuchAlgorithmException e){throw new IOException("缺少校验算法");}
        if(result.entries.isEmpty())throw new IOException("JAR 无有效内容");
        return result;
    }
    static String readMatching(InputStream template,InputStream paired)throws IOException{
        Scan expected=scan(template,false),candidate=scan(paired,true);
        if(!expected.entries.equals(candidate.entries)||candidate.token==null)
            throw new IOException("不是本版本原始配对通信 MOD，请选择本版本导出的配对 JAR");
        return candidate.token;
    }
    static void write(InputStream input,OutputStream output,String key)throws IOException{
        if(key==null||!key.matches("[0-9a-f]{64}"))throw new IOException("invalid pair token");
        try(ZipInputStream src=new ZipInputStream(input);ZipOutputStream dst=new ZipOutputStream(output)){
            Set<String> seen=new HashSet<>();ZipEntry z;byte[] b=new byte[16384];
            while((z=src.getNextEntry())!=null){
                String n=z.getName();
                if(n.equals(TOKEN)||!seen.add(n))throw new IOException("template contains duplicated/paired entry");
                dst.putNextEntry(new ZipEntry(n));int count;
                while((count=src.read(b))!=-1)dst.write(b,0,count);
                dst.closeEntry();
            }
            dst.putNextEntry(new ZipEntry(TOKEN));dst.write((key+"\n").getBytes(StandardCharsets.US_ASCII));dst.closeEntry();
        }
    }
}
