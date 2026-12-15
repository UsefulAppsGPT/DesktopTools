package cz.desktoptools.pocket;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** A single user-approved upload. No credentials/session URLs in logs. Session checkpoint is encrypted by caller. */
final class YouTubeUpload {
    static final String SCOPE="https://www.googleapis.com/auth/youtube.upload";
    private static final String START="https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status";
    interface Source {InputStream open() throws IOException;}
    interface Progress {void update(long done,long total);}
    interface Stop {boolean stopped();}
    interface SessionSaver {void save(String session)throws Exception;}
    interface Connection {HttpURLConnection open(URL url)throws IOException;}
    static final class Result {final String link,visibility; Result(String l,String v){link=l;visibility=v;}}
    static final class Reply {int code;String range,location,body;}
    private static void check(Stop stop)throws IOException {if(stop.stopped())throw new IOException("Přenos zastaven.");}
    private static Reply request(String url,String method,String token,byte[] body,int len,String contentType,String range,long total,String mime,Stop stop,Connection connection)throws IOException{
        check(stop);HttpURLConnection c=connection.open(new URL(url));
        try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(20000);c.setReadTimeout(60000);c.setRequestMethod(method);c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("Accept","application/json");c.setDoOutput(true);c.setFixedLengthStreamingMode(len);
            if(contentType!=null)c.setRequestProperty("Content-Type",contentType);if(range!=null)c.setRequestProperty("Content-Range",range);
            if(method.equals("POST")){c.setRequestProperty("X-Upload-Content-Length",Long.toString(total));c.setRequestProperty("X-Upload-Content-Type",mime);}
            try(OutputStream out=c.getOutputStream()){for(int p=0;p<len;){check(stop);int n=Math.min(65536,len-p);out.write(body,p,n);p+=n;}}
            Reply r=new Reply();r.code=c.getResponseCode();r.range=c.getHeaderField("Range");r.location=c.getHeaderField("Location");
            if(r.code==200||r.code==201){try(InputStream in=c.getInputStream();ByteArrayOutputStream b=new ByteArrayOutputStream()){byte[] a=new byte[4096];int n;while((n=in.read(a))!=-1){if(b.size()+n>1024*1024)throw new IOException("Odpověď je příliš velká.");b.write(a,0,n);}r.body=new String(b.toByteArray(),StandardCharsets.UTF_8);}}
            return r;
        }finally{c.disconnect();}
    }
    private static Result result(Reply r)throws Exception{JSONObject o=new JSONObject(r.body);String link=UploadProtocol.videoLink(o.getString("id"));String visibility=o.optJSONObject("status")==null?"unknown":o.getJSONObject("status").optString("privacyStatus","unknown");return new Result(link,visibility);}
    private static boolean transientCode(int c){return c==408||c==429||c==500||c==502||c==503||c==504;}
    private static Reply probe(String session,String token,long total,Stop stop,Connection connection)throws Exception{
        for(int i=0;i<4;i++){check(stop);try{Reply r=request(session,"PUT",token,new byte[0],0,null,"bytes */"+total,total,null,stop,connection);if(!transientCode(r.code))return r;}catch(IOException e){check(stop);if(i==3)throw e;}Thread.sleep(1000L<<i);}throw new IOException("YouTube neodpovídá.");
    }
    private static void skip(InputStream in,long n,Stop stop)throws IOException{while(n>0){check(stop);long x=in.skip(n);if(x>0)n-=x;else if(in.read()==-1)throw new EOFException();else n--;}}
    static Result upload(Source source,long total,String mime,String title,boolean kids,String token,Progress progress,Stop stop,Connection connection,String existing,SessionSaver saver)throws Exception{
        if(total<=0||total>UploadProtocol.MAX||!mime.matches("video/[A-Za-z0-9.+-]+")||title.isEmpty()||title.codePointCount(0,title.length())>100||title.contains("<")||title.contains(">"))throw new IOException("Neplatné údaje videa.");
        String session=existing;long offset=0;
        if(session==null||session.isEmpty()){
            JSONObject metadata=new JSONObject().put("snippet",new JSONObject().put("title",title).put("categoryId","22")).put("status",new JSONObject().put("privacyStatus","unlisted").put("selfDeclaredMadeForKids",kids));
            byte[] json=metadata.toString().getBytes(StandardCharsets.UTF_8);
            Reply init=request(START,"POST",token,json,json.length,"application/json; charset=UTF-8",null,total,mime,stop,connection);
            if((init.code!=200&&init.code!=201)||!UploadProtocol.validSession(init.location))throw new IOException("YouTube odmítl zahájení (HTTP "+init.code+").");
            session=init.location;saver.save(session); // checkpoint before first byte; no automatic second POST.
        }else{
            if(!UploadProtocol.validSession(session))throw new IOException("Neplatná uložená relace.");
            Reply status=probe(session,token,total,stop,connection);
            if(status.code==200||status.code==201){progress.update(total,total);return result(status);}
            if(status.code!=308)throw new IOException("Relaci nelze obnovit; ověř Studio.");
            offset=UploadProtocol.nextOffset(status.range,total);progress.update(offset,total);
        }
        byte[] buf=new byte[UploadProtocol.CHUNK];int stalls=0;InputStream in=null;long streamAt=-1;
        try{while(offset<total){check(stop);if(in==null||streamAt!=offset){if(in!=null)in.close();in=source.open();if(in==null)throw new IOException("Soubor není dostupný.");skip(in,offset,stop);streamAt=offset;}
            int count=(int)Math.min(buf.length,total-offset);int p=0;while(p<count){check(stop);int n=in.read(buf,p,count-p);if(n<=0)throw new EOFException("Soubor se změnil nebo není dostupný.");p+=n;}streamAt+=count;
            if(streamAt==total&&in.read()!=-1)throw new IOException("Velikost souboru se změnila.");
            Reply r;try{r=request(session,"PUT",token,buf,count,mime,"bytes "+offset+"-"+(offset+count-1)+"/"+total,total,null,stop,connection);}catch(IOException e){check(stop);r=probe(session,token,total,stop,connection);}
            if(transientCode(r.code))r=probe(session,token,total,stop,connection);
            if(r.code==200||r.code==201){progress.update(total,total);return result(r);}
            if(r.code!=308)throw new IOException("Přenos nebyl potvrzen (HTTP "+r.code+").");
            long next=UploadProtocol.nextOffset(r.range,total);if(next>offset+count)throw new IOException("Neočekávaný stav přenosu.");if(next<=offset){if(++stalls>4)throw new IOException("Přenos nepokračuje.");Thread.sleep(1000L<<stalls);}else stalls=0;
            offset=next;progress.update(offset,total);
        }Reply r=probe(session,token,total,stop,connection);if(r.code==200||r.code==201)return result(r);throw new IOException("Dokončení nebylo potvrzeno.");}finally{if(in!=null)in.close();}
    }
}
