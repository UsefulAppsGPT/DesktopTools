package cz.desktoptools.pocket;
import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;
/** Session URLs are sensitive. Store encrypted in private no-backup storage, not in catalog or exports. */
final class ResumeStore {
    private static final String KEY="CameraKitPocketResumeV1";
    static final class State {final String session,hash,mime;final long size; State(String s,String h,long n,String m){session=s;hash=h;size=n;mime=m;}}
    private static AtomicFile file(Context c,String id){if(!UploadOutcome.validId(id))throw new IllegalArgumentException("id");File dir=new File(c.getNoBackupFilesDir(),"upload-resume");return new AtomicFile(new File(dir,id+".bin"));}
    static boolean exists(Context c,String id){return file(c,id).getBaseFile().exists()||new File(file(c,id).getBaseFile()+".bak").exists();}
    static void clear(Context c,String id){file(c,id).delete();}
    private static synchronized SecretKey key(boolean create)throws Exception{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);java.security.Key existing=ks.getKey(KEY,null);if(existing instanceof SecretKey)return (SecretKey)existing;if(!create)throw new IOException("Missing resume key");KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");kg.init(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());return kg.generateKey();}
    static void save(Context c,String id,State s)throws Exception{if(!UploadProtocol.validSession(s.session)||!ResumeRules.matches(s.hash,s.size,s.mime,s.hash,s.size,s.mime))throw new IOException("Invalid session");AtomicFile af=file(c,id);File dir=af.getBaseFile().getParentFile();if(!dir.exists()&&!dir.mkdirs())throw new IOException("Storage unavailable");Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(true));cipher.updateAAD(id.getBytes(StandardCharsets.UTF_8));byte[] plain=new JSONObject().put("session",s.session).put("hash",s.hash).put("size",s.size).put("mime",s.mime).toString().getBytes(StandardCharsets.UTF_8);byte[] iv=cipher.getIV(),body=cipher.doFinal(plain);if(iv.length!=12||body.length>16384)throw new IOException();FileOutputStream stream=af.startWrite();try{stream.write(iv);stream.write(body);af.finishWrite(stream);}catch(Exception e){af.failWrite(stream);throw e;}}
    static State load(Context c,String id)throws Exception{byte[] b=file(c,id).readFully();if(b.length<28||b.length>16400)throw new IOException();Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,b,0,12));cipher.updateAAD(id.getBytes(StandardCharsets.UTF_8));JSONObject o=new JSONObject(new String(cipher.doFinal(b,12,b.length-12),StandardCharsets.UTF_8));State s=new State(o.getString("session"),o.getString("hash"),o.getLong("size"),o.getString("mime"));if(!UploadProtocol.validSession(s.session)||!ResumeRules.matches(s.hash,s.size,s.mime,s.hash,s.size,s.mime))throw new IOException("Invalid stored session");return s;}
}
