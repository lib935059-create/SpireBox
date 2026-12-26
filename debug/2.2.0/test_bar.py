import tempfile,subprocess,zipfile
from pathlib import Path
src={
'basemod.interfaces.ISubscriber':'public interface ISubscriber{}',
'basemod.interfaces.PreUpdateSubscriber':'public interface PreUpdateSubscriber extends ISubscriber{void receivePreUpdate();}',
'basemod.interfaces.RenderSubscriber':'public interface RenderSubscriber extends ISubscriber{void receiveRender(com.badlogic.gdx.graphics.g2d.SpriteBatch b);}',
'basemod.BaseMod':'public class BaseMod {public static Object ui;public static void subscribe(basemod.interfaces.ISubscriber s){ui=s;}}',
'com.badlogic.gdx.Application':'public interface Application{void postRunnable(Runnable r);}',
'com.badlogic.gdx.Gdx':'public class Gdx{public static Application app=Runnable::run;}',
'com.badlogic.gdx.graphics.Color':'public class Color{public Color(float a,float b,float c,float d){}}',
'com.badlogic.gdx.graphics.Texture':'public class Texture{}',
'com.badlogic.gdx.graphics.g2d.BitmapFont':'public class BitmapFont{}',
'com.badlogic.gdx.graphics.g2d.SpriteBatch':'import com.badlogic.gdx.graphics.*;public class SpriteBatch{public void setColor(Color c){}public void draw(Texture t,float x,float y,float w,float h){}}',
'com.megacrit.cardcrawl.helpers.input.InputHelper':'public class InputHelper{public static int mX=750,mY;public static boolean justClickedLeft,justReleasedClickLeft;}',
'com.megacrit.cardcrawl.helpers.ImageMaster':'import com.badlogic.gdx.graphics.*;public class ImageMaster{public static Texture WHITE_SQUARE_IMG=new Texture();}',
'com.megacrit.cardcrawl.core.Settings':'public class Settings{public static int WIDTH=1500,HEIGHT=850;}',
'com.megacrit.cardcrawl.helpers.FontHelper':'import com.badlogic.gdx.graphics.g2d.*;public class FontHelper{public static BitmapFont tipBodyFont=new BitmapFont();public static String title=""; public static void renderFontCentered(SpriteBatch b, BitmapFont f,String t,float x,float y,com.badlogic.gdx.graphics.Color c){title+=t;}}',
'communicationmod.CommandExecutor':'public class CommandExecutor{public static boolean isInDungeon(){return true;}}',
'communicationmod.loopback.BarTest':'''import basemod.interfaces.*;import basemod.BaseMod;import com.megacrit.cardcrawl.helpers.FontHelper;import com.megacrit.cardcrawl.helpers.input.InputHelper;
public class BarTest{
static void click(int x,int y){
 InputHelper.mX=x; InputHelper.mY=y;InputHelper.justClickedLeft=true;
 ((PreUpdateSubscriber)BaseMod.ui).receivePreUpdate();
 if(InputHelper.justClickedLeft)throw new AssertionError("missed press");
 InputHelper.justReleasedClickLeft=true;
 ((PreUpdateSubscriber)BaseMod.ui).receivePreUpdate();
 if(InputHelper.justReleasedClickLeft)throw new AssertionError("release passed through");
}
static void render(String check){
 FontHelper.title="";
 ((RenderSubscriber)BaseMod.ui).receiveRender(new com.badlogic.gdx.graphics.g2d.SpriteBatch());
 if(!FontHelper.title.contains(check))throw new AssertionError(FontHelper.title);
}
public static void main(String[] a)throws Exception{
 PocketBar.tick(null);render("轻量模式");click(750,720);render("开启轻量");click(750,680);render("关闭轻量");click(750,720);render("轻量辅助");
 java.lang.reflect.Constructor<?> ctor=SocketProcess.class.getDeclaredConstructors()[0];
 for(java.lang.reflect.Constructor<?> c:SocketProcess.class.getDeclaredConstructors())if(c.getParameterCount()==6)ctor=c;
 ctor.setAccessible(true);
 java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
 SocketProcess p=(SocketProcess)ctor.newInstance(new java.net.Socket(),new java.io.ByteArrayInputStream(new byte[0]),out,1,false,"A");
 PocketBar.tick(p);render("同步中");SocketProcess.consumeCanonical(p,"spirebox-mode 0");click(750,720);render("正常");
 click(810,675);if(p.pendingMode!=-1)throw new AssertionError();render("再点一次");
 click(810,675);if(p.pendingMode!=2)throw new AssertionError();
 p.getOutputStream().write("state1\\n".getBytes());
 click(950,670);render("快速");p.getOutputStream().write("state2\\n".getBytes());
 click(530,665);p.getOutputStream().write("state3\\n".getBytes());
 if(!out.toString().equals("SBMODE 2\\nstate1\\nSBMODE 5\\nstate2\\nSBMODE 0\\nstate3\\n"))throw new AssertionError(out);
 System.out.println("Mock libGDX bar: open/close, consume press/release, manual, double confirm, speed, wire serialization PASS");
}}'''
}
with tempfile.TemporaryDirectory() as t:
 d=Path(t)
 jar=d/'mod.jar'
 with zipfile.ZipFile('SpireBox-2.2.1-arm64.apk') as z:jar.write_bytes(z.read('assets/CommunicationMod-template.jar'))
 for n,v in src.items():
  f=d/(n.replace('.','/')+'.java');f.parent.mkdir(parents=True,exist_ok=True);f.write_text('package '+n.rsplit('.',1)[0]+';'+v)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,'-cp',str(jar),*map(str,d.rglob('*.java'))],check=True)
 subprocess.run(['java','-cp',t+':'+str(jar),'communicationmod.loopback.BarTest'],check=True)
