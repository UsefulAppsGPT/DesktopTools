package cz.desktoptools.pocket;
import android.app.*;
import android.content.*;
import android.net.Uri;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.transformer.*;
import java.io.File;
import java.util.UUID;
@androidx.annotation.OptIn(markerClass = androidx.media3.common.util.UnstableApi.class)
final class CompatibilityExport {
    private Transformer transformer;
    private File output;
    private ProgressDialog dialog;
    boolean busy(){return transformer!=null;}
    void start(Activity a,Uri source){
        if(transformer!=null)return;
        File dir=new File(a.getCacheDir(),"compatibility");if(!dir.exists()&&!dir.mkdirs())throw new IllegalStateException("Cache unavailable");
        File[] old=dir.listFiles();if(old!=null)for(File f:old)if(f.isFile()&&f.getName().startsWith("Pocket-H264-")&&System.currentTimeMillis()-f.lastModified()>24L*60*60*1000)f.delete();
        output=new File(dir,"Pocket-H264-"+UUID.randomUUID()+".mp4");
        dialog=new ProgressDialog(a);dialog.setTitle("Kompatibilní MP4");dialog.setMessage("Převod H.264 / AAC… Nech aplikaci otevřenou. Originál se nemění.");dialog.setIndeterminate(true);dialog.setCancelable(false);dialog.setButton(ProgressDialog.BUTTON_NEGATIVE,"Zastavit",(d,w)->cancel());dialog.show();
        try{
            transformer=new Transformer.Builder(a).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC).addListener(new Transformer.Listener(){
                @Override public void onCompleted(Composition c,ExportResult r){transformer=null;dialog.dismiss();if(a.isDestroyed()){output.delete();return;}if(!output.isFile()||output.length()==0){output.delete();return;}Uri u=androidx.core.content.FileProvider.getUriForFile(a,a.getPackageName()+".compatibility",output);Intent i=new Intent(Intent.ACTION_SEND).setType("video/mp4").putExtra(Intent.EXTRA_STREAM,u);i.setClipData(ClipData.newRawUri("Compatible copy",u));i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);try{a.startActivity(Intent.createChooser(i,"Uložit nebo sdílet kompatibilní kopii"));}catch(RuntimeException e){android.widget.Toast.makeText(a,"Kopii nelze sdílet.",android.widget.Toast.LENGTH_LONG).show();}}
                @Override public void onError(Composition c,ExportResult r,ExportException e){transformer=null;dialog.dismiss();output.delete();if(!a.isDestroyed())android.widget.Toast.makeText(a,"Převod selhal. Kodek nebo formát nemusí telefon podporovat.",android.widget.Toast.LENGTH_LONG).show();}
            }).build();
            transformer.start(new EditedMediaItem.Builder(MediaItem.fromUri(source)).build(),output.getAbsolutePath());
        }catch(RuntimeException e){cancel();throw e;}
    }
    void cancel(){if(transformer!=null){transformer.cancel();transformer=null;if(output!=null)output.delete();}if(dialog!=null&&dialog.isShowing())dialog.dismiss();}
}
