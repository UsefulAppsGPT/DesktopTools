import cz.desktoptools.pocket.PocketTools;
public class PocketToolsTest {
 static int n;
 static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 public static void main(String[] args){
  check(PocketTools.albumLabel(null).equals("Bez aktivity"));
  check(PocketTools.albumLabel("  ").equals("Bez aktivity"));
  check(PocketTools.albumLabel("  Horská   kola ").equals("Horská kola"));
  check(PocketTools.albumKey("Lyžování").equals("lyzovani"));
  check(PocketTools.inAlbum("LYŽOVÁNÍ","lyzovani"));
  check(PocketTools.inAlbum("Horská  kola","horska kola"));
  check(!PocketTools.inAlbum("Lezení","lyzovani"));
  check(PocketTools.inAlbum("Lezení",""));
  check(PocketTools.inAlbum(null,"Bez aktivity"));
  check(PocketTools.inAlbum("Lezení",null));
  check(!PocketTools.inAlbum("Lyžování v Alpách","lyzovani"));
  check(PocketTools.storageText(4_999_999_999L,2.4,1,0,0).contains("málo místa"));
  check(!PocketTools.storageText(5_000_000_000L,2.4,1,0,0).contains("málo místa"));
  check(PocketTools.storageText(10_000_000_000L,2.4,1,0,0).contains("10.0 GB"));
  check(PocketTools.storageText(-1,0,0,0,0).contains("neznámé"));
  check(PocketTools.storageText(10,0,2,2,0).contains("2 neznámých"));
  check(PocketTools.storageText(10,0,2,0,1).contains("nepřístupné při kontrole: 1"));
  check(!PocketTools.storageText(10,0,2,0,0).contains("nepřístupné"));
  System.out.println("PocketTools: "+n+" checks passed");
 }
}
