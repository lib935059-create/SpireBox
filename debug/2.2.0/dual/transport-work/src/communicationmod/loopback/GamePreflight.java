package communicationmod.loopback;

import java.io.IOException;
import java.lang.reflect.*;
import java.util.HashSet;
import java.util.Set;

/** Fail-closed READ ONLY active-profile checks. The API names are based on
 * public Apotheosis ContinuePress and BaseMod sources; no game binaries are
 * used to compile, and this reflection path still needs a real-device test.
 */
final class GamePreflight {
    private GamePreflight(){}
    static void requireFreshProfile() throws IOException {check(0,false,false);}
    static void requireFreshUnlocked(int ascension, boolean heart) throws IOException {
        if(ascension<0||ascension>20)throw new IOException("Invalid requested Ascension");
        check(ascension,heart,true);
    }
    private static void check(int ascension,boolean heart,boolean checkMode) throws IOException {
        try {
            Class<?> game=Class.forName("com.megacrit.cardcrawl.core.CardCrawlGame");
            Class<?> player=Class.forName("com.megacrit.cardcrawl.characters.AbstractPlayer");
            Class<?> playerClass=Class.forName("com.megacrit.cardcrawl.characters.AbstractPlayer$PlayerClass");
            Class<?> save=Class.forName("com.megacrit.cardcrawl.saveAndContinue.SaveAndContinue");
            Class<?> gdx=Class.forName("com.badlogic.gdx.Gdx");
            Class<?> filesType=Class.forName("com.badlogic.gdx.Files");
            Class<?> handleType=Class.forName("com.badlogic.gdx.files.FileHandle");

            Object menu=game.getField("mainMenuScreen").get(null);
            if(menu==null||!"CHAR_SELECT".equals(enumName(game.getField("mode").get(null)))||
                menu.getClass().getField("isFadingOut").getBoolean(menu)||
                game.getField("loadingSave").getBoolean(null)||game.getField("startOver").getBoolean(null))
                throw new IOException("Open the stable main menu of an empty test profile");
            // BaseMod's manual button is in Mods > Config, not necessarily the
            // MAIN_MENU enum. Require a loaded menu and profile, not one UI tab.
            enumName(menu.getClass().getField("screen").get(menu));
            Object buttons=menu.getClass().getField("buttons").get(menu);
            if(!(buttons instanceof Iterable))throw new IOException("Unable to verify menu save status");
            int seen=0;
            for(Object b:(Iterable<?>)buttons){
                if(b==null)throw new IOException("Unable to verify menu save status");
                if("RESUME_GAME".equals(enumName(b.getClass().getField("result").get(b))))
                    throw new IOException("Existing Continue run: refusing to start");
                seen++;
            }
            if(seen==0)throw new IOException("Main menu has not settled");

            // Use the game's active-slot path resolver (ContinuePress calls it
            // for Ironclad) for every registered enum value, not a guessed
            // Android/data path. Also inspect Continue button independently.
            Object files=gdx.getField("files").get(null);
            if(files==null)throw new IOException("Unable to verify save directory");
            Method getPath=save.getMethod("getPlayerSavePath",playerClass);
            Method local=filesType.getMethod("local",String.class);
            Method exists=handleType.getMethod("exists");
            Object[] classes=playerClass.getEnumConstants();
            if(classes==null||classes.length<4)throw new IOException("Cannot enumerate game save slots");
            Set<String> checked=new HashSet<String>();
            for(Object c:classes){
                checked.add(enumName(c));
                Object value=getPath.invoke(null,c);
                if(!(value instanceof String)||((String)value).isEmpty())throw new IOException("Cannot verify active save path");
                Object handle=local.invoke(files,value);
                if(handle==null)throw new IOException("Cannot verify active save file");
                if(Boolean.TRUE.equals(exists.invoke(handle)))
                    throw new IOException("Existing save in active profile: refusing to start");
            }
            if(!checked.contains("IRONCLAD")||!checked.contains("THE_SILENT")||!checked.contains("DEFECT")||!checked.contains("WATCHER"))
                throw new IOException("Missing expected save slots");

            if(!checkMode)return;
            // Read the already-loaded player's three victory flags. Deliberately
            // do not call SaveHelper.getPrefs or Settings.setFinalActAvailability,
            // which may create/change state. If this exact field is unavailable,
            // abort rather than guess a path or bypass an unlock requirement.
            Field playerPrefs;
            try { playerPrefs=game.getField("playerPref"); }
            catch(NoSuchFieldException e){playerPrefs=game.getDeclaredField("playerPref");playerPrefs.setAccessible(true);}
            Object prefs=playerPrefs.get(null);
            if(prefs==null)throw new IOException("Player unlock preferences unavailable");
            Method getBoolean=prefs.getClass().getMethod("getBoolean",String.class,boolean.class);
            boolean unlocked=true;
            for(String flag:new String[]{"IRONCLAD_WIN","THE_SILENT_WIN","DEFECT_WIN"}){
                Object value=getBoolean.invoke(prefs,flag,false);
                if(!(value instanceof Boolean))throw new IOException("Cannot verify Heart unlock status");
                unlocked &= ((Boolean)value).booleanValue();
            }
            if(heart&&!unlocked)throw new IOException("Heart not unlocked on this profile");
            if(!heart&&unlocked)throw new IOException("Heart-enabled profile requires matching Heart mode; preferences unchanged");
            // Read active Ironclad preferences via the actual loaded character
            // manager/player (the public BaseMod pattern), without any setters.
            Object manager=game.getField("characterManager").get(null);
            if(manager==null)throw new IOException("Character manager unavailable");
            Object players=manager.getClass().getMethod("getAllCharacters").invoke(manager);
            if(!(players instanceof Iterable))throw new IOException("Character list unavailable");
            Object ironclad=null;
            Field chosen=player.getField("chosenClass");
            for(Object p:(Iterable<?>)players){
                if(p!=null&&"IRONCLAD".equals(enumName(chosen.get(p)))){
                    if(ironclad!=null)throw new IOException("Duplicate Ironclad character");
                    ironclad=p;
                }
            }
            if(ironclad==null)throw new IOException("Ironclad unavailable");
            Object charPrefs=player.getMethod("getPrefs").invoke(ironclad);
            if(charPrefs==null)throw new IOException("Ironclad preferences unavailable");
            Object level;
            try{level=charPrefs.getClass().getMethod("getInteger",String.class,int.class).invoke(charPrefs,"ASCENSION_LEVEL",0);}
            catch(NoSuchMethodException e){level=charPrefs.getClass().getMethod("getInteger",String.class).invoke(charPrefs,"ASCENSION_LEVEL");}
            if(!(level instanceof Number)||((Number)level).intValue()<ascension)
                throw new IOException("Ironclad Ascension "+ascension+" is not unlocked");
        } catch(ReflectiveOperationException|LinkageError|RuntimeException e) {
            throw new IOException("Unable to verify active profile unlocks and saves safely",e);
        }
    }
    /** A connection can be created from BaseMod Config. Only dispatch START
     * after the UI returns to the stable actual main menu. */
    static boolean isStableMainMenu() throws IOException {
        try {
            Class<?> game=Class.forName("com.megacrit.cardcrawl.core.CardCrawlGame");
            Object menu=game.getField("mainMenuScreen").get(null);
            if(menu==null||!"CHAR_SELECT".equals(enumName(game.getField("mode").get(null)))||
                menu.getClass().getField("isFadingOut").getBoolean(menu)||
                game.getField("loadingSave").getBoolean(null)||game.getField("startOver").getBoolean(null))
                throw new IOException("Main menu no longer stable");
            return "MAIN_MENU".equals(enumName(menu.getClass().getField("screen").get(menu)));
        } catch(ReflectiveOperationException|LinkageError|RuntimeException e) {
            throw new IOException("Unable to verify return to main menu safely",e);
        }
    }
    private static String enumName(Object o)throws IOException{
        if(!(o instanceof Enum))throw new IOException("Cannot verify game enum value");
        return ((Enum<?>)o).name();
    }
}
