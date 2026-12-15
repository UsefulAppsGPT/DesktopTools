package cz.desktoptools.pocket;
import java.util.Locale;
/** Pure decisions; no access to Android or network. */
public final class SmartRules {
    private SmartRules() {}
    public static boolean djiVideo(String name,String mime){
        if(name==null||mime==null||!mime.startsWith("video/"))return false;
        String n=name.toLowerCase(Locale.ROOT);
        return n.startsWith("dji_")&&(n.endsWith(".mp4")||n.endsWith(".mov"));
    }
    public static String documentKey(String authority,String id){
        return authority==null||authority.isEmpty()||id==null||id.isEmpty()?"":authority.length()+":"+authority+id;
    }
    public static String blocked(boolean wifiOnly,boolean chargingOnly,int minimum,boolean validated,boolean wifi,boolean metered,boolean cellular,int battery,boolean charging){
        if(!validated)return "Chybí ověřené internetové připojení.";
        if(wifiOnly&&(!wifi||metered||cellular))return "Připoj se k neomezené Wi-Fi.";
        if(chargingOnly&&!charging)return "Připoj telefon k nabíječce.";
        if(minimum>0&&(battery<minimum||battery>100))return "Baterie musí mít alespoň "+minimum+" %.";
        return "";
    }
}
