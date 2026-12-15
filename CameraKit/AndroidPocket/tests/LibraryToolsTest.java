import cz.desktoptools.pocket.LibraryTools;
import java.time.LocalDate;
public class LibraryToolsTest {
 public static void main(String[] args){
  int count=0;
  String[][] search={{"Mísečky – druhá jízda Lyžování","lyzovani misecky","true"},{"Mísečky – druhá jízda","  DRUHA   MISECKY ","true"},{"Lezení 2026-12-14","2026 lezeni","true"},{"Lezení","lyzovani","false"},{"Lyžování","","true"},{"Lyžování Mísečky","misecky lez","false"}};
  for(String[] t:search){if(LibraryTools.matches(t[0],t[1])!=Boolean.parseBoolean(t[2]))throw new AssertionError(t[1]);count++;}
  String[][] duration={{"0:18:39","1119"},{"25:01:01","90061"},{"0:00:00","0"},{"1:60:00","-1"},{"1:00:60","-1"},{"-1:00:00","-1"},{"999999999999999999:00:00","-1"},{"","-1"}};
  for(String[] t:duration){if(LibraryTools.durationSeconds(t[0])!=Long.parseLong(t[1]))throw new AssertionError(t[0]);count++;}
  String[][] size={{"4.31 GB","4.31"},{"0.05 GB","0.05"},{"0 GB","0"},{"Neznámá velikost","-1"},{"NaN GB","-1"},{"-1 GB","-1"}};
  for(String[] t:size){if(LibraryTools.sizeGB(t[0])!=Double.parseDouble(t[1]))throw new AssertionError(t[0]);count++;}
  LocalDate today=LocalDate.parse("2026-12-14");String[][] exp={{"2026-12-14","Končí dnes podle data"},{"2026-12-13","Vypršelo podle data"},{"2026-12-15","Zbývá 1 den podle data"},{"","Platnost neznámá"},{"2026-02-29","Platnost neznámá"}};
  for(String[] t:exp){if(!LibraryTools.expiryLabel(t[0],today).equals(t[1]))throw new AssertionError(t[0]);count++;}
  String[][] res={{"1920","1080","0","1920 × 1080"},{"1920","1080","90","1080 × 1920"},{"1920","1080","270","1080 × 1920"},{"0","1080","0",""},{"?","1080","0",""},{"3840","2160","180","3840 × 2160"}};
  for(String[] t:res){if(!LibraryTools.resolution(t[0],t[1],t[2]).equals(t[3]))throw new AssertionError(t[0]);count++;}
  System.out.println("LibraryTools: "+count+" checks passed");
 }
}
