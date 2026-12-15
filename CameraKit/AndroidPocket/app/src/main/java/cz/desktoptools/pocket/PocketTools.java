package cz.desktoptools.pocket;

import java.util.Locale;

/** Pure helpers for activity albums and storage information. */
public final class PocketTools {
    private PocketTools() {}
    public static String albumLabel(String activity) {
        String s=activity==null?"":activity.trim().replaceAll("\\s+"," ");
        return s.isEmpty()?"Bez aktivity":s;
    }
    public static String albumKey(String activity) {return LibraryTools.fold(albumLabel(activity));}
    public static boolean inAlbum(String activity,String album) {return album==null||album.isEmpty()||albumKey(activity).equals(albumKey(album));}
    public static String storageText(long free,double known,int local,int unknown,int unavailable) {
        String first=free<0?"Volné místo neznámé":String.format(Locale.ROOT,"Volné místo v interním úložišti: %.1f GB",free/1e9);
        if(free>=0&&free<5_000_000_000L)first+=" • málo místa";
        return first+String.format(Locale.ROOT,"\nPřipojené soubory: %d • evidovaná velikost cca %.2f GB",local,known)
            +(unknown>0?" ("+unknown+" neznámých velikostí)":"")+(unavailable>0?"\nNyní nepřístupné při kontrole: "+unavailable:"")
            +"\nNejde o velikost dat samotné aplikace.";
    }
}
