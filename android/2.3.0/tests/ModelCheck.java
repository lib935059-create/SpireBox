package io.spirebox.mobile;
import java.io.*;
import java.net.*;
import java.nio.file.*;

public class ModelCheck {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static class Response extends HttpURLConnection {
        final File input;
        final int code;
        long skip;
        Response(URL u,File f,int c){super(u);input=f;code=c;}
        public void disconnect(){}
        public boolean usingProxy(){return false;}
        public void connect(){}
        public int getResponseCode(){
            check(!getInstanceFollowRedirects());
            check(getRequestProperty("Accept-Encoding").equals("identity"));
            String r=getRequestProperty("Range");
            if(code==206){
                check(r!=null && r.startsWith("bytes="));
                skip=Long.parseLong(r.substring(6,r.length()-1));
                check(skip>0);
            }
            return code;
        }
        public String getHeaderField(String k){return "bytes "+skip+"-"+(input.length()-1)+"/"+input.length();}
        public long getContentLengthLong(){return input.length()-skip;}
        public InputStream getInputStream()throws IOException{
            FileInputStream f=new FileInputStream(input);
            check(f.skip(skip)==skip);
            return f;
        }
    }
    static int code=200, calls=0;
    public static void main(String[] args)throws Exception{
        File home=Files.createTempDirectory("sb230-").toFile();
        File[] files={new File(args[0]),new File(args[1]),new File(args[2])};
        Sts1Models.Status quiet=s->{};
        Sts1Models data=new Sts1Models(home,u->{
            for(int i=0;i<3;i++)if(u.toString().equals(Sts1Models.BASE+Sts1Models.NAMES[i]+"/agent.npz")){
                calls++;return new Response(u,files[i],code);
            }
            throw new AssertionError("Unexpected model URL");
        });
        try{
            check(data.mask()==0);
            try{data.fetch(0,s->{if(s.endsWith(" 5%"))throw new InterruptedIOException();});throw new AssertionError();}
            catch(InterruptedIOException ok){}
            check(data.part(0).length()>0 && !data.ready(0));
            code=206;data.fetch(0,quiet);check(data.verified(0)&&data.mask()==1);
            data.fetch(0,quiet);check(calls==2);
            code=302;
            try{data.fetch(1,quiet);throw new AssertionError();}catch(IOException ok){}
            check(!data.ready(1));
            Files.write(data.part(1).toPath(),new byte[123]);
            code=200;data.fetch(1,quiet);check(data.mask()==3&&data.verified(1));
            try(InputStream in=new FileInputStream(files[2])){check(data.accept(in,quiet)==2);}
            check(data.mask()==7&&data.verified(2));
            byte[] bad=Files.readAllBytes(files[0].toPath());bad[0]^=1;
            try{data.accept(new ByteArrayInputStream(bad),quiet);throw new AssertionError();}catch(IOException ok){}
            check(data.verified(0));
            Files.write(data.raw(0).toPath(),bad);
            check(!data.verified(0));data.fetch(0,quiet);check(data.verified(0));
            if(args.length==5)for(int i=1;i<3;i++){
                Files.copy(Paths.get(args[i+2]),data.packed(i).toPath());
                Files.delete(data.raw(i).toPath());
                check(data.verified(i)&&data.mask()==7);
                int before=calls;data.fetch(i,quiet);check(calls==before);
            }
            System.out.println("PASS pause, 206, 200 fallback, reject redirects, import, SHA, repair and offline reuse");
        }finally{
            try(java.util.stream.Stream<Path> tree=Files.walk(home.toPath())){
                tree.sorted(java.util.Comparator.reverseOrder()).forEach(p->{try{Files.delete(p);}catch(IOException e){throw new UncheckedIOException(e);}});
            }
        }
    }
}
