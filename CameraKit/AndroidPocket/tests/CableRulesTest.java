import cz.desktoptools.pocket.CableRules;
import java.io.*;
import java.nio.charset.StandardCharsets;
public class CableRulesTest {
 static int n;
 static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 static String hash(String s)throws Exception{return CableRules.hash(new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8)));}
 public static void main(String[] args)throws Exception{
  check(CableRules.candidate("DJI_A.MP4","video/mp4"));check(CableRules.candidate("renamed.mov","video/quicktime"));check(CableRules.candidate("clip.M4V",null));check(CableRules.candidate("clip.mp4","application/octet-stream"));check(CableRules.candidate("clip.mp4",""));
  check(!CableRules.candidate("clip.mp4.exe","video/mp4"));check(!CableRules.candidate("clip.mp4","image/jpeg"));check(!CableRules.candidate("clip.mp4","vnd.android.document/directory"));check(!CableRules.candidate("clip.jpg",null));check(!CableRules.candidate(null,"video/mp4"));check(!CableRules.candidate("clip.avi","video/avi"));
  check(CableRules.videoMime("video/hevc"));check(!CableRules.videoMime(null));check(!CableRules.videoMime("application/octet-stream"));
  check(hash("abc").equals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"));check(hash("abc").equals(hash("abc")));check(!hash("abc").equals(hash("abd")));check(!hash("abc").equals(hash("abc\n")));
  try{hash("");throw new AssertionError();}catch(IOException expected){check(true);}try{CableRules.hash(null);throw new AssertionError();}catch(IOException expected){check(true);}
  byte[] data=new byte[300000];data[299999]=1;String a=CableRules.hash(new ByteArrayInputStream(data));data[299999]=2;check(!a.equals(CableRules.hash(new ByteArrayInputStream(data))));
  try{CableRules.hash(new InputStream(){public int read()throws IOException{throw new IOException("lost");}});throw new AssertionError();}catch(IOException expected){check(true);}
  Thread.currentThread().interrupt();try{hash("abc");throw new AssertionError();}catch(InterruptedIOException expected){check(true);}finally{Thread.interrupted();}
  System.out.println("CableRules: "+n+" checks passed");
 }
}
