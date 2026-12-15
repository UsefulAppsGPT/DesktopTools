import cz.desktoptools.pocket.ArchiveRules;
import java.io.*;
import java.util.*;
public class ArchiveRulesTest {
 static int n=0;
 static void ok(boolean b){if(!b)throw new AssertionError("check "+n);n++;}
 static void fail(byte[] in,long len)throws Exception{try{ArchiveRules.copy(new ByteArrayInputStream(in),new ByteArrayOutputStream(),len);throw new AssertionError("accepted bad length");}catch(IOException e){n++;}}
 public static void main(String[] args)throws Exception{
  byte[] bytes="abc".getBytes(java.nio.charset.StandardCharsets.UTF_8);ByteArrayOutputStream out=new ByteArrayOutputStream();String hash=ArchiveRules.copy(new ByteArrayInputStream(bytes),out,3);ok(hash.equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));ok(Arrays.equals(bytes,out.toByteArray()));ok(hash.equals(ArchiveRules.copy(new ByteArrayInputStream(bytes),new ByteArrayOutputStream(),-1)));fail(bytes,2);fail(bytes,4);fail(new byte[0],0);ok(!ArchiveRules.safeName("../video.mp4").contains("/"));ok(!ArchiveRules.safeName("C:\\bad.mp4").contains("\\"));ok(ArchiveRules.safeName("..").equals("video.mp4"));ok(ArchiveRules.safeName(null).equals("video.mp4"));ok(ArchiveRules.safeName("x".repeat(200)).length()==120);Map<String,Integer> days=ArchiveRules.days(Arrays.asList("2026-12-14","2026-12-14","2026-12-13","bad",null,"2026-02-29"));ok(days.size()==2);ok(days.get("2026-12-14")==2);ok(days.keySet().iterator().next().equals("2026-12-14"));System.out.println(n+" archive checks passed");
 }
}
