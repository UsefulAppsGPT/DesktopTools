package cz.desktoptools.pocket;
import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.IOException;
import java.util.*;
/** Only inspect the explicitly selected folder, no traversal of unrelated directories. */
final class DjiFolder {
    static final int MAX_ROWS=10000;
    static String key(Uri u){try{return SmartRules.documentKey(u.getAuthority(),DocumentsContract.getDocumentId(u));}catch(RuntimeException e){return "";}}
    static final class Result {final List<Uri> files=new ArrayList<>();boolean more;int scanned;}
    static Result scan(ContentResolver resolver,Uri tree,Set<String> known,int limit,boolean cable)throws IOException{
        Result r=new Result();String root=DocumentsContract.getTreeDocumentId(tree);
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,root);
        String[] columns={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};
        try(Cursor c=resolver.query(children,columns,null,null,null)){
            if(c==null)throw new IOException("Složka není dostupná");
            while(c.moveToNext()){
                if(r.scanned++>=MAX_ROWS){r.more=true;break;}
                String id=c.getString(0);if(!(cable?CableRules.candidate(c.getString(1),c.getString(2)):SmartRules.djiVideo(c.getString(1),c.getString(2)))||id==null)continue;
                Uri u=DocumentsContract.buildDocumentUriUsingTree(tree,id);String key=key(u);
                if(key.isEmpty()||!known.add(key))continue;
                if(r.files.size()>=limit){r.more=true;break;}r.files.add(u);
            }
        }return r;
    }
}
