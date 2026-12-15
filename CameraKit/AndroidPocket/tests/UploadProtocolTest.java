import cz.desktoptools.pocket.UploadProtocol;
public class UploadProtocolTest {
 static int n; static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 static void rejects(Runnable r){n++;try{r.run();}catch(IllegalArgumentException e){return;}throw new AssertionError("check "+n);}
 public static void main(String[] args){
  String base="https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&upload_id=abc_123";
  check(UploadProtocol.validSession(base));check(UploadProtocol.validSession(base.replace("www.googleapis.com","youtube.googleapis.com")));
  for(String bad:new String[]{null,"",base.replace("https:","http:"),base.replace("www.googleapis.com","www.googleapis.com.evil.example"),base.replace("www.googleapis.com","evil@www.googleapis.com"),base.replace("www.googleapis.com","www.googleapis.com:443"),base+"#x",base.replace("/videos?","/channels?"),base.replace("upload_id=","other="),base.replace("abc_123",""),"https://evil.example/?upload_id=x"})check(!UploadProtocol.validSession(bad));
  check(UploadProtocol.nextOffset(null,100)==0);check(UploadProtocol.nextOffset("",100)==0);check(UploadProtocol.nextOffset("bytes=0-0",100)==1);check(UploadProtocol.nextOffset("bytes=0-4294967295",5_000_000_000L)==4294967296L);check(UploadProtocol.nextOffset("bytes=0-99",100)==100);
  for(String bad:new String[]{"bytes=1-2","bytes=0-100","bytes=0--1","bytes=0-4,9-20","bytes=0-9999999999999999999999"})rejects(()->UploadProtocol.nextOffset(bad,100));
  rejects(()->UploadProtocol.nextOffset(null,0));rejects(()->UploadProtocol.nextOffset(null,Long.MAX_VALUE));
  check(UploadProtocol.videoLink("abcDEF12_-3").equals("https://youtu.be/abcDEF12_-3"));for(String bad:new String[]{null,"", "abc", "abcDEF12_/3","abcDEF12_-33"})rejects(()->UploadProtocol.videoLink(bad));
  check(UploadProtocol.CHUNK%(256*1024)==0);
  System.out.println(n+" upload protocol checks passed");
 }
}
