package cz.desktoptools.pocket;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import java.io.IOException;

/** User-started transfer. No tokens or source URIs are passed in notification intents or stored. */
public final class UploadService extends Service {
    static final String STORE="uploadOutcome", CHANNEL="pocket_upload", STOP="cz.desktoptools.pocket.STOP_UPLOAD";
    static final int NOTICE=9001;
    private static volatile Job active;
    private Job running;
    static final class Job {
        final String id,uri,title,token; final boolean kids,resume; final UploadGuard guard;
        volatile boolean stop; volatile int progress; volatile boolean started;
        Job(String i,String u,String t,boolean k,String a,UploadGuard g,boolean r){id=i;uri=u;title=t;kids=k;token=a;guard=g;resume=r;}
    }
    static boolean busy(){return active!=null;}
    static int progress(){Job j=active;return j==null?0:j.progress;}
    static void cancel(){Job j=active;if(j!=null)j.stop=true;}
    static synchronized boolean launch(Context c,String id,String uri,String title,boolean kids,String token,boolean resume){
        if(active!=null||!c.getSharedPreferences(STORE,0).getString("id","").isEmpty()||!UploadOutcome.validId(id)||token==null||token.isEmpty())return false;
        UploadGuard guard=new UploadGuard(c);if(!guard.blocked().isEmpty())return false;
        if(ResumeStore.exists(c,id)!=resume)return false;
        active=new Job(id,uri,title,kids,token,guard,resume);
        try{c.startForegroundService(new Intent(c,UploadService.class));return true;}catch(RuntimeException e){active=null;return false;}
    }
    private static synchronized void release(Job j){if(active==j)active=null;}
    @Override public IBinder onBind(Intent intent){return null;}
    private Notification notification(int percent,String text,boolean ongoing){
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_upload).setContentTitle("CameraKit • YouTube").setContentText(text).setContentIntent(open).setVisibility(Notification.VISIBILITY_PRIVATE).setOnlyAlertOnce(true).setOngoing(ongoing);
        if(ongoing){PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,UploadService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);b.setProgress(100,percent,percent==0).addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Zastavit",stop).build());}else b.setAutoCancel(true);
        return b.build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&STOP.equals(intent.getAction())){cancel();if(active==null)stopSelf();return START_NOT_STICKY;}
        Job j=active;if(j==null){stopSelf();return START_NOT_STICKY;}if(j.started)return START_NOT_STICKY;
        j.started=true;running=j;
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Přenosy CameraKit",NotificationManager.IMPORTANCE_LOW));
        try{startForeground(NOTICE,notification(0,"Příprava neveřejného videa",true));}
        catch(RuntimeException e){record(j,"",false);release(j);stopSelf();return START_NOT_STICKY;}
        new Thread(()->transfer(j,nm),"PocketUpload").start();return START_NOT_STICKY;
    }
    private boolean record(Job j,String link,boolean accepted){
        return getSharedPreferences(STORE,MODE_PRIVATE).edit().clear().putString("id",j.id).putString("link",link).putBoolean("accepted",accepted).putBoolean("cancelled",j.stop).commit();
    }
    private void transfer(Job j,NotificationManager nm){
        boolean accepted=false;String link=""; PowerManager.WakeLock lock=null;
        try{
            PowerManager power=getSystemService(PowerManager.class);lock=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"CameraKit:upload");lock.acquire(6*60*60*1000L);
            Uri uri=Uri.parse(j.uri);String mime=VideoSource.mime(this,uri);long total=-1;
            try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.SIZE},null,null,null)){if(c!=null&&c.moveToFirst()&&!c.isNull(0))total=c.getLong(0);}
            if(total<=0||total>UploadProtocol.MAX||mime==null||!mime.matches("video/[A-Za-z0-9.+-]+"))throw new IOException("Neplatný soubor");
            final long size=total;final String type=mime;
            // Hash source before creating a session; rehash on resume so different bytes cannot be appended.
            nm.notify(NOTICE,notification(0,"Ověřuji originál…",true));
            String hash;try(java.io.InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException();hash=CableRules.hash(new java.io.FilterInputStream(in){@Override public int read(byte[] b,int off,int len)throws IOException{if(j.stop||!j.guard.blocked().isEmpty())throw new IOException("Stopped");return super.read(b,off,len);}});}
            String existing="";if(j.resume){ResumeStore.State saved=ResumeStore.load(this,j.id);if(!ResumeRules.matches(saved.hash,saved.size,saved.mime,hash,size,type))throw new IOException("Source changed");existing=saved.session;}
            YouTubeUpload.Result r=YouTubeUpload.upload(()->getContentResolver().openInputStream(uri),size,type,j.title,j.kids,j.token,(done,all)->{
                int p=UploadOutcome.percent(done,all);if(p!=j.progress){j.progress=p;try{nm.notify(NOTICE,notification(p,"Nahrávání • "+p+" %",true));}catch(RuntimeException ignored){}}
            },new YouTubeUpload.Stop(){long last=-1000;boolean blocked;public boolean stopped(){if(j.stop||blocked)return true;long now=SystemClock.elapsedRealtime();if(now-last>=500){last=now;blocked=!j.guard.blocked().isEmpty();}return blocked;}},j.guard::connect,existing,session->ResumeStore.save(this,j.id,new ResumeStore.State(session,hash,size,type)));
            link=r.link;accepted=UploadOutcome.accepted(r.visibility,r.link);
        }catch(Exception ignored){/* no tokens, URI or response bodies in logs */}
        finally{
            if(lock!=null&&lock.isHeld())lock.release();
            boolean saved=record(j,link,accepted); final boolean success=accepted&&saved;
            if(success)ResumeStore.clear(this,j.id);
            // Finalize on the main thread: no new job until this service has been stopped.
            new Handler(Looper.getMainLooper()).post(()->{try{stopForeground(STOP_FOREGROUND_REMOVE);if(!j.stop)nm.notify(NOTICE+1,notification(100,success?"Video přijato • otevři Pocket":"Výsledek zkontroluj v YouTube Studio",false));}catch(RuntimeException ignored){}finally{stopSelf();release(j);}});
        }
    }
    @Override public void onTimeout(int startId,int fgsType){cancel();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
    @Override public void onDestroy(){if(running!=null)running.stop=true;super.onDestroy();}
}
