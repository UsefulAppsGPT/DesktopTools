import cz.desktoptools.pocket.SmartRules;
public class SmartRulesTest {
 static int n;
 static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 static boolean ok(boolean wifiOnly,boolean chargingOnly,int min,boolean valid,boolean wifi,boolean metered,boolean cell,int level,boolean charging){return SmartRules.blocked(wifiOnly,chargingOnly,min,valid,wifi,metered,cell,level,charging).isEmpty();}
 public static void main(String[] args){
  check(SmartRules.djiVideo("DJI_20261214_123456.MP4","video/mp4"));check(SmartRules.djiVideo("dji_clip.mov","video/quicktime"));check(!SmartRules.djiVideo("other.mp4","video/mp4"));check(!SmartRules.djiVideo("DJI_test.jpg","image/jpeg"));check(!SmartRules.djiVideo("DJI_test.mp4","image/jpeg"));check(!SmartRules.djiVideo("DJI_test.mp4",null));check(!SmartRules.djiVideo(null,"video/mp4"));check(!SmartRules.djiVideo("DJI_test.mp4.exe","video/mp4"));check(!SmartRules.djiVideo("DJI_test.avi","video/avi"));
  check(!SmartRules.documentKey("a","bc").equals(SmartRules.documentKey("ab","c")));check(SmartRules.documentKey(null,"c").isEmpty());check(SmartRules.documentKey("a",null).isEmpty());check(SmartRules.documentKey("a","").isEmpty());check(SmartRules.documentKey("","b").isEmpty());check(SmartRules.documentKey("a","b").equals(SmartRules.documentKey("a","b")));
  check(ok(true,false,20,true,true,false,false,20,false));check(!ok(true,false,20,true,true,false,false,19,false));check(!ok(true,false,20,true,false,false,true,99,false));check(!ok(true,false,20,true,true,true,false,99,false));check(!ok(true,false,20,true,true,false,true,99,false));check(!ok(true,false,20,false,true,false,false,99,false));check(!ok(false,false,0,false,false,true,true,99,true));check(ok(false,false,0,true,false,true,true,-1,false));check(!ok(false,true,0,true,false,true,true,100,false));check(ok(false,true,0,true,false,true,true,100,true));check(!ok(false,false,20,true,false,true,true,-1,true));check(!ok(false,false,20,true,false,true,true,101,true));check(ok(true,true,20,true,true,false,false,100,true));check(!ok(true,true,20,true,true,false,false,100,false));check(!ok(true,true,20,true,true,false,false,0,true));
  System.out.println("SmartRules: "+n+" checks passed");
 }
}
