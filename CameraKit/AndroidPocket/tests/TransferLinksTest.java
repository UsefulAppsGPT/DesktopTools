import cz.desktoptools.pocket.TransferLinks;
import java.util.*;
public class TransferLinksTest {
 static int n=0;
 static void eq(Object a,Object b){n++;if(!Objects.equals(a,b))throw new AssertionError("Expected "+b+", got "+a);}
 public static void main(String[] args){
 String link="https://www.swisstransfer.com/d/abc-123";
 eq(TransferLinks.swiss(link),link);
 eq(TransferLinks.swiss("https://swisstransfer.com/d/abc-123/"),link);
 eq(TransferLinks.swiss("HTTPS://SWISSTRANSFER.COM/d/abc-123"),link);
 for(String bad:new String[]{"http://www.swisstransfer.com/d/a","https://swisstransfer.com.evil.example/d/a","https://swisstransfer.com@evil.example/d/a","https://evil@swisstransfer.com/d/a","https://swisstransfer.com:443/d/a","https://swisstransfer.com/d/","https://swisstransfer.com/d/../a","https://swisstransfer.com/d/%2Fa","https://swisstransfer.com/d/a?q=1","https://swisstransfer.com/d/a#z","file:///d/a","https://swisstransfer.com/d/a/b"})eq(TransferLinks.swiss(bad),"");
 eq(TransferLinks.fromText("Video: ("+link+").\n"+link),List.of(link));
 eq(TransferLinks.fromText("https://example.com/d/a"),List.of());
 eq(TransferLinks.fromText("https://swisstransfer.com/d/a https://swisstransfer.com/d/b"),List.of("https://www.swisstransfer.com/d/a","https://www.swisstransfer.com/d/b"));
 eq(TransferLinks.fromText("x".repeat(17000)),List.of());
 eq(TransferLinks.youtube("https://www.youtube.com/watch?v=abcdefghijk&t=12"),"https://youtu.be/abcdefghijk");
 eq(TransferLinks.youtube("https://youtu.be/abcdefghijk?si=xxx"),"https://youtu.be/abcdefghijk");
 eq(TransferLinks.youtube("https://www.youtube.com/shorts/abcdefghijk"),"https://youtu.be/abcdefghijk");
 eq(TransferLinks.youtube("https://youtube.com.evil/watch?v=abcdefghijk"),"");
 eq(TransferLinks.youtube("https://youtube.com/watch?v=abcdefghijk&v=12345678901"),"");
 eq(TransferLinks.youtube("https://youtu.be/abc"),"");
 String id="01234567-89ab-7cde-8123-456789abcdef";
 String mobile="https://swisstransfer.infomaniak.com/dl/"+id;
 eq(TransferLinks.swiss(mobile),mobile);
 eq(TransferLinks.swiss("  "+mobile+"/  "),mobile);
 eq(TransferLinks.swiss("HTTPS://SWISSTRANSFER.INFOMANIAK.COM/dl/"+id),mobile);
 eq(TransferLinks.swiss("https://www.swisstransfer.com/dl/"+id),"https://www.swisstransfer.com/dl/"+id);
 eq(TransferLinks.fromText("Soubor: ("+mobile+")."),List.of(mobile));
 eq(TransferLinks.fromText(mobile+"\n"+mobile),List.of(mobile));
 eq(TransferLinks.fromText(link+"\n"+mobile),List.of(link,mobile));
 for(String bad:new String[]{"https://swisstransfer.infomaniak.com.evil.example/dl/"+id,"https://evil@swisstransfer.infomaniak.com/dl/"+id,"https://swisstransfer.infomaniak.com@evil.example/dl/"+id,"https://swisstransfer.infomaniak.com:443/dl/"+id,"http://swisstransfer.infomaniak.com/dl/"+id,"https://infomaniak.com/dl/"+id,"https://swisstransfer.infomaniak.com/dl/","https://swisstransfer.infomaniak.com/dl/%2Fa","https://swisstransfer.infomaniak.com/dl/../a",mobile+"?x=1",mobile+"#x",mobile+"/extra","https://swisstransfer.infomaniak.com/d/"+id})eq(TransferLinks.swiss(bad),"");
 System.out.println(n+" link validation checks passed");
 }
}
