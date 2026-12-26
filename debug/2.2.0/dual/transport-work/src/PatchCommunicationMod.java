import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import org.objectweb.asm.*;

/** Binary transform of pinned public MIT CommunicationMod.jar only.
 * No game classpath or game content is used. */
public final class PatchCommunicationMod {
    private static final String OWNER="communicationmod/CommunicationMod";
    private static final String BRIDGE="communicationmod/loopback/SocketProcess";
    private static byte[] patch(byte[] classBytes) {
        ClassReader r=new ClassReader(classBytes);
        ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
        int[] replacements={0,0,0,0};
        r.accept(new ClassVisitor(Opcodes.ASM9,w){
            @Override public MethodVisitor visitMethod(int access,String name,String desc,String sig,String[] ex){
                MethodVisitor m=super.visitMethod(access,name,desc,sig,ex);
                if(name.equals("startExternalProcess")&&desc.equals("()Z")){
                    return new MethodVisitor(Opcodes.ASM9,m){
                        @Override public void visitMethodInsn(int opcode,String owner,String method,String signature,boolean itf){
                            if(opcode==Opcodes.INVOKEVIRTUAL&&owner.equals("java/lang/ProcessBuilder")&&method.equals("start")&&signature.equals("()Ljava/lang/Process;")){
                                // Invalidate previous listener and replace old read queue,
                                // after upstream has destroyed/waited for the old listener.
                                super.visitInsn(Opcodes.ACONST_NULL);
                                super.visitFieldInsn(Opcodes.PUTSTATIC,OWNER,"listener","Ljava/lang/Process;");
                                super.visitTypeInsn(Opcodes.NEW,"java/util/concurrent/LinkedBlockingQueue");
                                super.visitInsn(Opcodes.DUP);
                                super.visitMethodInsn(Opcodes.INVOKESPECIAL,"java/util/concurrent/LinkedBlockingQueue","<init>","()V",false);
                                super.visitFieldInsn(Opcodes.PUTSTATIC,OWNER,"readQueue","Ljava/util/concurrent/BlockingQueue;");
                                super.visitMethodInsn(Opcodes.INVOKESTATIC,OWNER,"getRunOnGameStartOption","()Z",false);
                                super.visitMethodInsn(Opcodes.INVOKESTATIC,BRIDGE,"startFromMod","(Ljava/lang/ProcessBuilder;Z)Ljava/lang/Process;",false);
                                replacements[0]++;
                            } else super.visitMethodInsn(opcode,owner,method,signature,itf);
                        }
                    };
                }
                if(name.equals("receivePostUpdate")&&desc.equals("()V")){
                    replacements[3]++;
                    return new MethodVisitor(Opcodes.ASM9,m){
                        @Override public void visitCode(){
                            super.visitCode();
                            Label skip=new Label();
                            super.visitFieldInsn(Opcodes.GETSTATIC,OWNER,"listener","Ljava/lang/Process;");
                            super.visitMethodInsn(Opcodes.INVOKESTATIC,BRIDGE,"pollStart","(Ljava/lang/Process;)Z",false);
                            super.visitJumpInsn(Opcodes.IFEQ,skip);
                            super.visitVarInsn(Opcodes.ALOAD,0);
                            super.visitMethodInsn(Opcodes.INVOKESPECIAL,OWNER,"startExternalProcess","()Z",false);
                            super.visitInsn(Opcodes.POP);
                            super.visitLabel(skip);super.visitFrame(Opcodes.F_SAME,0,null,0,null);
                        }
                    };
                }
                if(name.equals("receivePreUpdate")&&desc.equals("()V")){
                    return new MethodVisitor(Opcodes.ASM9,m){
                        @Override public void visitMethodInsn(int opcode,String owner,String method,String signature,boolean itf){
                            if(opcode==Opcodes.INVOKESTATIC&&owner.equals("communicationmod/CommandExecutor")&&method.equals("executeCommand")&&signature.equals("(Ljava/lang/String;)Z")){
                                super.visitMethodInsn(Opcodes.INVOKESTATIC,OWNER,"spireboxExecuteCommand",signature,false);
                                replacements[2]++;
                            } else super.visitMethodInsn(opcode,owner,method,signature,itf);
                        }
                    };
                }
                // Replace method body with equivalent guard to prevent stale commands for a
                // disconnected socket session. Use original queue semantics for subprocess mode.
                if(name.equals("messageAvailable")&&desc.equals("()Z")){
                    replacements[1]++;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override public void visitEnd(){
                            Label check=new Label(), empty=new Label();
                            m.visitCode();
                            m.visitFieldInsn(Opcodes.GETSTATIC,OWNER,"listener","Ljava/lang/Process;");
                            m.visitMethodInsn(Opcodes.INVOKESTATIC,BRIDGE,"allowCommands","(Ljava/lang/Process;)Z",false);
                            m.visitJumpInsn(Opcodes.IFNE,check);
                            m.visitInsn(Opcodes.ICONST_0);m.visitInsn(Opcodes.IRETURN);
                            m.visitLabel(check);m.visitFrame(Opcodes.F_SAME,0,null,0,null);
                            m.visitFieldInsn(Opcodes.GETSTATIC,OWNER,"readQueue","Ljava/util/concurrent/BlockingQueue;");
                            m.visitJumpInsn(Opcodes.IFNULL,empty);
                            m.visitFieldInsn(Opcodes.GETSTATIC,OWNER,"readQueue","Ljava/util/concurrent/BlockingQueue;");
                            m.visitMethodInsn(Opcodes.INVOKEINTERFACE,"java/util/concurrent/BlockingQueue","isEmpty","()Z",true);
                            m.visitJumpInsn(Opcodes.IFNE,empty);
                            m.visitFieldInsn(Opcodes.GETSTATIC,OWNER,"listener","Ljava/lang/Process;");
                            m.visitFieldInsn(Opcodes.GETSTATIC,OWNER,"readQueue","Ljava/util/concurrent/BlockingQueue;");
                            m.visitMethodInsn(Opcodes.INVOKEINTERFACE,"java/util/concurrent/BlockingQueue","peek","()Ljava/lang/Object;",true);
                            m.visitMethodInsn(Opcodes.INVOKESTATIC,BRIDGE,"allowQueued","(Ljava/lang/Process;Ljava/lang/Object;)Z",false);
                            m.visitInsn(Opcodes.IRETURN);
                            m.visitLabel(empty);m.visitFrame(Opcodes.F_SAME,0,null,0,null);
                            m.visitInsn(Opcodes.ICONST_0);m.visitInsn(Opcodes.IRETURN);
                            m.visitMaxs(1,0);m.visitEnd();
                        }
                    };
                }
                return m;
            }
            @Override public void visitEnd(){
                // Recheck null and connection state just before dispatch. A disconnected
                // socket may otherwise race the original messageAvailable/readMessage checks.
                MethodVisitor m=super.visitMethod(Opcodes.ACC_PRIVATE|Opcodes.ACC_STATIC|Opcodes.ACC_SYNTHETIC,
                    "spireboxExecuteCommand","(Ljava/lang/String;)Z",null,
                    new String[]{"communicationmod/InvalidCommandException"});
                Label normal=new Label(),dispatch=new Label();
                m.visitCode();
                m.visitFieldInsn(Opcodes.GETSTATIC,OWNER,"listener","Ljava/lang/Process;");
                m.visitVarInsn(Opcodes.ALOAD,0);
                m.visitMethodInsn(Opcodes.INVOKESTATIC,BRIDGE,"consumeCanonical","(Ljava/lang/Process;Ljava/lang/String;)Z",false);
                m.visitJumpInsn(Opcodes.IFEQ,normal);
                m.visitInsn(Opcodes.ICONST_0);m.visitInsn(Opcodes.IRETURN);
                m.visitLabel(normal);m.visitFrame(Opcodes.F_SAME,0,null,0,null);
                m.visitFieldInsn(Opcodes.GETSTATIC,OWNER,"listener","Ljava/lang/Process;");
                m.visitVarInsn(Opcodes.ALOAD,0);
                m.visitMethodInsn(Opcodes.INVOKESTATIC,BRIDGE,"allowCommand","(Ljava/lang/Process;Ljava/lang/String;)Z",false);
                m.visitJumpInsn(Opcodes.IFNE,dispatch);
                m.visitInsn(Opcodes.ICONST_0);m.visitInsn(Opcodes.IRETURN);
                m.visitLabel(dispatch);m.visitFrame(Opcodes.F_SAME,0,null,0,null);
                m.visitVarInsn(Opcodes.ALOAD,0);
                m.visitMethodInsn(Opcodes.INVOKESTATIC,"communicationmod/CommandExecutor","executeCommand","(Ljava/lang/String;)Z",false);
                m.visitInsn(Opcodes.IRETURN);
                m.visitMaxs(2,1);m.visitEnd();
                super.visitEnd();
            }
        },0);
        if(replacements[0]!=1||replacements[1]!=1||replacements[2]!=1||replacements[3]!=1)throw new IllegalStateException("Unexpected CommunicationMod binary");
        return w.toByteArray();
    }
    public static void main(String[] args)throws IOException {
        if(args.length!=4)throw new IllegalArgumentException("input output classes notice");
        Path input=Paths.get(args[0]),output=Paths.get(args[1]), classes=Paths.get(args[2]),notice=Paths.get(args[3]);
        int patched=0;
        try(JarFile jar=new JarFile(input.toFile()); JarOutputStream out=new JarOutputStream(Files.newOutputStream(output))){
            Enumeration<JarEntry> entries=jar.entries();
            while(entries.hasMoreElements()){
                JarEntry e=entries.nextElement();
                String name=e.getName();
                if(name.matches("META-INF/[^/]+\\.(SF|RSA|DSA|EC)"))throw new IOException("Signed input not supported");
                out.putNextEntry(new JarEntry(name));
                try(InputStream in=jar.getInputStream(e)){
                    byte[] data=in.readAllBytes();
                    if(name.equals(OWNER+".class")){data=patch(data); patched++;}
                    out.write(data);
                }
                out.closeEntry();
            }
            if(patched!=1)throw new IOException("Missing CommunicationMod class");
            try(java.util.stream.Stream<Path> files=Files.walk(classes)){
                for(Path rel:(Iterable<Path>)files.filter(Files::isRegularFile)::iterator){
                    String name=classes.relativize(rel).toString().replace(File.separatorChar,'/');
                    if((name.startsWith("communicationmod/loopback/")&&name.endsWith(".class"))||name.equals("META-INF/spirebox-canonical-fields.json")){
                        out.putNextEntry(new JarEntry(name));out.write(Files.readAllBytes(rel));out.closeEntry();
                    }
                }
            }
            out.putNextEntry(new JarEntry("META-INF/SPIREBOX-LOOPBACK-NOTICE.txt"));
            out.write(Files.readAllBytes(notice));out.closeEntry();
        }
    }
}
