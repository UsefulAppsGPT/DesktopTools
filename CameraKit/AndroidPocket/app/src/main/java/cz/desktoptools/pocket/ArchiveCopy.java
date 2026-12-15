package cz.desktoptools.pocket;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.*;
import java.io.*;
import java.util.UUID;
final class ArchiveCopy {
    static String copy(Context context,Uri source,Uri tree)throws Exception{
        ContentResolver r=context.getContentResolver();String name="video.mp4";long size=-1;
        try(Cursor c=r.query(source,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){if(c!=null&&c.moveToFirst()){if(!c.isNull(0))name=c.getString(0);if(!c.isNull(1))size=c.getLong(1);}}
        String mime=VideoSource.mime(context,source);
        Uri parent=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
        String destName=UUID.randomUUID().toString().substring(0,12)+"-"+ArchiveRules.safeName(name);
        Uri dest=DocumentsContract.createDocument(r,parent,mime,destName);if(dest==null)throw new IOException("Cannot create destination");
        return copyTo(context,source,dest);
    }
    static String copyTo(Context context,Uri source,Uri dest)throws Exception{
        ContentResolver r=context.getContentResolver();long size=-1;
        try(Cursor c=r.query(source,new String[]{OpenableColumns.SIZE},null,null,null)){if(c!=null&&c.moveToFirst()&&!c.isNull(0))size=c.getLong(0);}
        // Destination must be a newly created document. Never overwrite the source.
        String srcKey=DjiFolder.key(source),dstKey=DjiFolder.key(dest);
        if(source.equals(dest)||(!srcKey.isEmpty()&&srcKey.equals(dstKey)))throw new IOException("Same document");
        VideoSource.mime(context,source);
        String hash;try(InputStream in=r.openInputStream(source);OutputStream out=r.openOutputStream(dest,"w")){hash=ArchiveRules.copy(in,out,size);}
        String actual;try(InputStream in=r.openInputStream(dest)){actual=CableRules.hash(in);}if(!hash.equals(actual))throw new IOException("Verification failed");return hash;
    }
}
