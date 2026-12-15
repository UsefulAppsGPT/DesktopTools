package cz.desktoptools.pocket;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import java.io.IOException;
import java.util.Locale;
/** Resolve generic provider MIME only after confirming a video track. */
final class VideoSource {
    static String mime(Context context,Uri uri)throws IOException{
        String type=context.getContentResolver().getType(uri);if(CableRules.videoMime(type))return type;
        String name=null;try(Cursor c=context.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}
        if(!CableRules.candidate(name,type))throw new IOException("Nepodporovaný typ videa");
        MediaExtractor e=new MediaExtractor();try{e.setDataSource(context,uri,null);for(int i=0;i<e.getTrackCount()&&i<32;i++){String m=e.getTrackFormat(i).getString(MediaFormat.KEY_MIME);if(CableRules.videoMime(m))return name.toLowerCase(Locale.ROOT).endsWith(".mov")?"video/quicktime":"video/mp4";}}finally{try{e.release();}catch(Exception ignored){}}
        throw new IOException("Video stopa nebyla rozpoznána");
    }
}
