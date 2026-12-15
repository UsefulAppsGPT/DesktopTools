package cz.desktoptools.pocket;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.ClipData;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.AtomicFile;
import android.view.View;
import android.view.WindowInsets;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

// Native prototype; Google authorization tokens stay in memory only.
public class MainActivity extends Activity {
    private static final int PICK=20, PICK_VIDEO=21, BACKUP_OUT=22, BACKUP_IN=23, RELINK=24, LIMIT=5*1024*1024, PAGE=20;
    private int bg=0xff15121d, card=0xff211c2c, ink=0xfff2ecff, muted=0xffb5aac9, accent=0xffbda4ff, secondary=0xff352c46, primaryInk=0xff241736;
    private boolean glass, light;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final ExecutorService updateWorker=Executors.newSingleThreadExecutor();
    private volatile boolean updateClosed=false;
    private boolean updateBusy=false;
    private TextView updateStatus;

    private ArrayList<Video> videos=new ArrayList<>();
    private final Set<String> favorites=new HashSet<>();
    private LinearLayout results;
    private TextView summary;
    private EditText search;
    private Spinner filter, sort;
    private TextView dashboard, storageStatus;
    private Button albumButton;
    private String album="";
    private final Set<String> unavailable=new HashSet<>();
    private int page=1, tab=0, auditOffset=0;
    private LinearLayout libraryTools, transferTools, settingsTools, nav;
    private ScrollView scroll;
    private final java.util.concurrent.ThreadPoolExecutor thumbs = new java.util.concurrent.ThreadPoolExecutor(1,1,0L,java.util.concurrent.TimeUnit.MILLISECONDS,new java.util.concurrent.ArrayBlockingQueue<>(30),new java.util.concurrent.ThreadPoolExecutor.AbortPolicy());
    private final android.util.LruCache<String,android.graphics.Bitmap> thumbCache=new android.util.LruCache<String,android.graphics.Bitmap>(6*1024*1024){@Override protected int sizeOf(String k,android.graphics.Bitmap b){return b.getByteCount();}};
    private final Set<String> thumbPending=new HashSet<>(), thumbFailed=new HashSet<>();
    private final Map<String,ImageView> visibleThumbs=new HashMap<>();
    private static final int MAX_BATCH=50;
    private final Set<String> selected=new LinkedHashSet<>();
    private static final String PENDING="pendingTransfer";
    private TextView pendingStatus;
    private AtomicFile storage;
    private boolean importing=false,storageFault=false;
    private String relinkId="";
    private static final int YT_AUTH=25, DJI_TREE=26, CABLE_TREE=27, ARCHIVE_TREE=28, CAMERA_PICK=29, SYNC_OUT=30, SYNC_IN=31, ARCHIVE_FILE=32;
    private final ExecutorService archiveWorker=Executors.newSingleThreadExecutor();
    private final CompatibilityExport compatibility=new CompatibilityExport();
    private final ArrayList<Uri> archiveSources=new ArrayList<>();
    private static final String DJI_FOLDER="djiFolder", CABLE_FOLDER="cableFolder";
    private Video authorizingVideo;
    private ArrayList<Video> authorizingBatch;
    private final ArrayDeque<Video> batchQueue=new ArrayDeque<>();
    private String batchToken="";
    private boolean batchKids,activityVisible;
    private boolean authorizingKids,authorizingResume;
    private String authorizingTitle;
    private boolean authorizing=false;
    private boolean trackingUpload=false;
    private String lastUploadStatus="Žádný aktivní upload";
    private TextView youtubeStatus;
    private final android.os.Handler uploadUi=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable uploadTick=new Runnable(){public void run(){syncUpload();if(!isDestroyed())uploadUi.postDelayed(this,1000);}};
    private String uploadMarker(Video v){return "youtubeAttempt_"+v.id;}

    private static final class Video {
        String id,name,activity,date,duration,size,yt,original,expiry,localUri="",resolution="";
        boolean localEdit=false, metadataEdit=false, detached=false, youtubeReview=false;
        Video() {}
        Video(JSONObject o,boolean local) throws JSONException {
            id=o.getString("id"); if(!id.matches("[0-9a-f]{32}"))throw new JSONException("Neplatné ID");
            name=bounded(o,"name",500); activity=bounded(o,"activity",300);date=bounded(o,"date",10);
            duration=bounded(o,"duration",32);resolution=bounded(o,"resolution",32);size=bounded(o,"size",40);expiry=bounded(o,"expiry",10);
            LocalDate.parse(date); if(!expiry.isEmpty())LocalDate.parse(expiry);
            yt=verified(bounded(o,"youtube",4096),true); youtubeReview=local&&o.optBoolean("youtubeReview",false); original=verified(bounded(o,"original",4096),false);
            if(local){detached=o.optBoolean("detached",false);localUri=bounded(o,"localUri",4096);localEdit=o.optBoolean("localEdit",false);metadataEdit=o.optBoolean("metadataEdit",false);if(!localUri.isEmpty()&&!"content".equals(Uri.parse(localUri).getScheme()))throw new JSONException("Neplatný lokální soubor");}
            if(yt.isEmpty()&&original.isEmpty()&&localUri.isEmpty()&&!detached)throw new JSONException("Chybí podporovaný odkaz");
        }
        JSONObject json() throws JSONException {return new JSONObject().put("id",id).put("name",name).put("activity",activity).put("date",date).put("duration",duration).put("resolution",resolution).put("size",size).put("youtube",yt).put("original",original).put("expiry",expiry).put("localUri",localUri).put("localEdit",localEdit).put("metadataEdit",metadataEdit).put("detached",detached).put("youtubeReview",youtubeReview);
        }
        boolean originalReady(){return !original.isEmpty()&&(expiry.isEmpty()||!LocalDate.parse(expiry).isBefore(LocalDate.now()));}
        String share(){return name+(yt.isEmpty()?"":"\nSledovat: "+yt)+(originalReady()?"\nOriginál: "+original:"");}
    }
    private static String bounded(JSONObject o,String k,int n)throws JSONException{String s=o.optString(k,"");if(s.length()>n)throw new JSONException("Příliš dlouhé pole "+k);return s;}
    private static String verified(String text,boolean yt)throws JSONException{
        if(text.isEmpty())return "";
        if(!yt){String swiss=TransferLinks.swiss(text);if(!swiss.isEmpty())return swiss;}
        try{
            java.net.URI u=new java.net.URI(text);String host=u.getHost();String path=u.getPath();
            if(!"https".equals(u.getScheme())||host==null||u.getUserInfo()!=null||u.getPort()!=-1||path==null)throw new Exception();
            host=host.toLowerCase(Locale.ROOT);
            boolean ok=yt?(host.equals("youtu.be")||host.equals("youtube.com")||host.equals("www.youtube.com")):
                ((host.equals("file.kiwi")||host.equals("www.file.kiwi")||host.equals("filekiwi.download")||host.equals("www.filekiwi.download"))&&path.length()>1);
            if(!ok)throw new Exception();return text;
        }catch(Exception e){throw new JSONException("Nepodporovaný odkaz");}
    }
    private static byte[] readBounded(InputStream in)throws IOException{
        if(in==null)throw new IOException("Soubor nelze otevřít");
        try(InputStream f=in;ByteArrayOutputStream b=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=f.read(buf))!=-1){if(b.size()+n>LIMIT)throw new IOException("Export přesahuje 5 MB");b.write(buf,0,n);}return b.toByteArray();
        }
    }
    private static ArrayList<Video> parse(byte[] data,boolean local)throws Exception{
        JSONObject root=new JSONObject(new String(data,StandardCharsets.UTF_8));if(root.getInt("version")!=1)throw new JSONException("Nepodporovaná verze exportu");
        JSONArray a=root.getJSONArray("videos");if(a.length()>5000)throw new JSONException("Příliš velká videotéka");
        ArrayList<Video> list=new ArrayList<>();Set<String> ids=new HashSet<>();
        for(int i=0;i<a.length();i++){Video v=new Video(a.getJSONObject(i),local);if(ids.add(v.id))list.add(v);}
        list.sort((x,y)->y.date.compareTo(x.date));return list;
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    private GradientDrawable shape(int color,int radius){
        if(glass && color==card)return GlassStyle.panel(this,light,true,radius);
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private void appearance(){
        android.content.SharedPreferences prefs=getPreferences(0);
        boolean enabled=prefs.getBoolean("glassEffects",true);
        String theme=prefs.getString("appearanceTheme","system");
        CheckBox effects=new CheckBox(this);effects.setText("Skleněné efekty a animace");effects.setChecked(enabled);
        RadioGroup group=new RadioGroup(this);String[] modes={"system","light","dark"};String[] labels={"Podle systému","Světlý","Tmavý"};
        int[] modeIds=new int[modes.length];
        for(int i=0;i<modes.length;i++){RadioButton b=new RadioButton(this);modeIds[i]=View.generateViewId();b.setId(modeIds[i]);b.setText(labels[i]);group.addView(b);if(modes[i].equals(theme))group.check(b.getId());}
        LinearLayout form=column();form.setPadding(dp(20),dp(8),dp(20),dp(8));form.addView(effects);form.addView(group);
        dialogBuilder().setTitle("Vzhled Pocketu").setMessage("Změna se použije při příštím spuštění aplikace. Probíhající práce nebude přerušena.").setView(form).setNegativeButton("Storno",null).setPositiveButton("Uložit",(d,w)->{int selectedId=group.getCheckedRadioButtonId();String mode="system";for(int i=0;i<modeIds.length;i++){if(modeIds[i]==selectedId){mode=modes[i];break;}}if(prefs.edit().putBoolean("glassEffects",effects.isChecked()).putString("appearanceTheme",mode).commit())notice("Uloženo. Nový vzhled při dalším spuštění.");else notice("Nastavení se nepodařilo uložit.");}).show();
    }
    private void styleDialog(AlertDialog dialog){GlassStyle.dialog(this,dialog,light,glass);}
    private AlertDialog.Builder dialogBuilder(){return new AlertDialog.Builder(this){@Override public AlertDialog show(){AlertDialog d=super.show();styleDialog(d);return d;}};}

    private Button styled(String s,boolean primary,Runnable run){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(13);b.setTextColor(primary?primaryInk:ink);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(10),dp(8),dp(10),dp(8));b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33bda4ff),shape(primary?accent:secondary,glass?22:12),null));b.setOnClickListener(v->run.run());return b;}
    private Button btn(String s,Runnable run){return styled(s,false,run);}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private GradientDrawable rounded(int c){return shape(c,16);}
    private void addAction(LinearLayout parent,Button b){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(5),0,dp(5));parent.addView(b,lp);}
    private void pair(LinearLayout parent,Button a,Button b){LinearLayout row=new LinearLayout(this);LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(0,-2,1);l.setMargins(0,dp(5),dp(4),dp(5));row.addView(a,l);LinearLayout.LayoutParams r=new LinearLayout.LayoutParams(0,-2,1);r.setMargins(dp(4),dp(5),0,dp(5));row.addView(b,r);parent.addView(row);}
    private void importCatalog(){if(importing||storageFault){notice("Katalog není připraven k zápisu.");return;}Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,PICK);}catch(Exception e){notice("Výběr souboru není dostupný.");}}
    private void forgetPending(){if(pendingIds().isEmpty())return;dialogBuilder().setTitle("Zapomenout rozpracovaný výběr?").setMessage("Přenos ve SwissTransferu se tím nezruší a uložené odkazy zůstanou.").setNegativeButton("Storno",null).setPositiveButton("Zapomenout",(d,w)->{if(!getPreferences(0).edit().remove(PENDING).commit())notice("Změnu se nepodařilo uložit.");render();}).show();}
    private void switchTab(int n){tab=n;page=1;libraryTools.setVisibility(n==0?View.VISIBLE:View.GONE);transferTools.setVisibility(n==1?View.VISIBLE:View.GONE);settingsTools.setVisibility(n==2?View.VISIBLE:View.GONE);nav.removeAllViews();String[] labels={"Videotéka","Přenosy","Nastavení"};for(int j=0;j<3;j++){final int k=j;Button b=styled(labels[j],j==n,()->switchTab(k));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));nav.addView(b,lp);}render();scroll.scrollTo(0,0);if(glass&&android.animation.ValueAnimator.areAnimatorsEnabled()){nav.setAlpha(.88f);nav.animate().alpha(1f).setDuration(150).start();}}
    @Override public void onCreate(Bundle b){
        glass=getPreferences(0).getBoolean("glassEffects",true);String mode=getPreferences(0).getString("appearanceTheme","system");
        light="light".equals(mode)||("system".equals(mode)&&(getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)!=android.content.res.Configuration.UI_MODE_NIGHT_YES);
        if(light){setTheme(R.style.PocketLightTheme);bg=0xfff5f2fa;card=0xffeee8f5;ink=0xff21182e;muted=0xff51455e;accent=0xff62409b;secondary=0xffe0d7ef;primaryInk=0xffffffff;}
        super.onCreate(b);storage=new AtomicFile(new File(getFilesDir(),"pocket.json"));if(b!=null){relinkId=b.getString("relinkId","");album=b.getString("album","");ArrayList<String> savedSources=b.getStringArrayList("archiveSources");if(savedSources!=null)for(String x:savedSources)archiveSources.add(Uri.parse(x));}favorites.addAll(getPreferences(0).getStringSet("favorites",Collections.emptySet()));
        LinearLayout root=column();if(glass)root.setBackground(GlassStyle.backdrop(light));else root.setBackgroundColor(bg);root.setPadding(dp(14),dp(10),dp(14),dp(8));
        root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(14)+i.getSystemWindowInsetLeft(),dp(10)+i.getSystemWindowInsetTop(),dp(14)+i.getSystemWindowInsetRight(),dp(8)+i.getSystemWindowInsetBottom());return i;});
        TextView heading=text("CameraKit",25,ink);heading.setTypeface(null,android.graphics.Typeface.BOLD);root.addView(heading);root.addView(text("POCKET  /  0.13.2 GLASS DEV",11,accent));
        scroll=new ScrollView(this);scroll.setFillViewport(true);LinearLayout body=column();scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        libraryTools=column();body.addView(libraryTools);dashboard=text("",14,accent);dashboard.setPadding(dp(12),dp(10),dp(12),dp(10));dashboard.setBackground(shape(card,12));libraryTools.addView(dashboard);addAction(libraryTools,styled("+ Přidat videa",true,()->pickVideo()));addAction(libraryTools,btn("Najít nová DJI videa",()->scanFolder(false)));addAction(libraryTools,btn("Najít videa z kabelu",()->scanFolder(true)));
        pair(libraryTools,btn("Kalendář videí",()->showCalendar()),btn("Kopírovat z USB / kamery",()->pickCameraFile()));
        search=new EditText(this);search.setSingleLine();search.setTextSize(15);search.setTextColor(ink);search.setHintTextColor(muted);search.setHint("Hledat název, datum, aktivitu…");search.setPadding(dp(12),dp(10),dp(12),dp(10));search.setBackground(shape(card,12));libraryTools.addView(search);albumButton=btn("Alba: všechna",()->chooseAlbum());addAction(libraryTools,albumButton);
        filter=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"Všechna videa","Oblíbené","YouTube","Originály","Bez originálu","Vypršelé odkazy","Místní videa","Bez YouTube","Chybějící originál"});adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);filter.setAdapter(adapter);libraryTools.addView(filter);sort=new Spinner(this);ArrayAdapter<String> order=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"Nejnovější první","Nejstarší první","Název A–Z","Největší první","Nejdelší první"});order.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);sort.setAdapter(order);libraryTools.addView(sort);summary=text("",12,muted);libraryTools.addView(summary);
        transferTools=column();body.addView(transferTools);transferTools.addView(text("YouTube přenos",20,ink));youtubeStatus=text("Žádný aktivní upload",14,muted);transferTools.addView(youtubeStatus);addAction(transferTools,btn("Zastavit YouTube přenos",()->{clearBatch();UploadService.cancel();syncUpload();}));addAction(transferTools,btn("YouTube: dávka vybraných videí",()->confirmBatch()));transferTools.addView(text("Sdílení originálů",20,ink));pendingStatus=text("",14,muted);transferTools.addView(pendingStatus);addAction(transferTools,styled("Vložit odkaz SwissTransfer",true,()->manualLink()));pair(transferTools,btn("Odeslat výběr",()->sendSelected()),btn("Zrušit výběr",()->{selected.clear();render();}));addAction(transferTools,btn("Zapomenout rozpracovaný přenos",()->forgetPending()));addAction(transferTools,btn("Sdílet odkazy výběru",()->shareSelected()));addAction(transferTools,btn("Porovnat obsah 2 vybraných videí",()->compareSelected()));addAction(transferTools,btn("Zálohovat originály výběru",()->archiveSelected()));addAction(transferTools,btn("Výměna odkazů s PC (výběr)",()->syncMenu()));transferTools.addView(text("Videa označ ve videotéce. Hotový odkaz vlož nebo nasdílej zpět ze SwissTransferu.",13,muted));
        settingsTools=column();body.addView(settingsTools);settingsTools.addView(text("Vzhled",20,ink));addAction(settingsTools,btn("Liquid Glass / motiv",()->appearance()));settingsTools.addView(text("Data a soukromí",20,ink));storageStatus=text("",14,muted);storageStatus.setPadding(dp(12),dp(10),dp(12),dp(10));storageStatus.setBackground(shape(card,12));settingsTools.addView(storageStatus);addAction(settingsTools,btn("Povolit upozornění na přenosy",()->{if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},91);else notice("Upozornění jsou povolena nebo je spravuje Android.");}));addAction(settingsTools,btn("Zkontrolovat přístup k originálům",()->auditOrigins()));addAction(settingsTools,btn("Záloha a obnova",()->backupMenu()));addAction(settingsTools,btn("Importovat CameraKit JSON",()->importCatalog()));settingsTools.addView(text("Záloha obsahuje názvy a odkazy, nikoli originální videa. Uchovávej ji soukromě. YouTube upload je experimentální, vždy po potvrzení a pouze s požadovanou neveřejnou viditelností.",14,muted));
        settingsTools.addView(text("Chytrý import a upload",20,ink));addAction(settingsTools,btn("Vybrat složku DJI",()->chooseFolder(false)));addAction(settingsTools,btn("Vybrat složku pro kabelové kopie",()->chooseFolder(true)));addAction(settingsTools,btn("Podmínky YouTube uploadu",()->uploadPolicy()));settingsTools.addView(text("Obě složky se prohledávají na vyžádání, bez podsložek. Kabel nejprve nech dokončit kopírování. Odeslání vždy potvrzuješ.",13,muted));
        settingsTools.addView(text("Aktualizace Pocketu",20,ink));updateStatus=text("Verze 0.13.2 • kontrola stabilního kanálu",14,muted);settingsTools.addView(updateStatus);
        addAction(settingsTools,btn("Zkontrolovat aktualizace",()->checkUpdates()));addAction(settingsTools,btn("Otevřít stránku vydání",()->openReleases()));settingsTools.addView(text("Pouze kontrola dostupnosti na vyžádání. Pocket APK nestahuje ani neinstaluje. Před případnou ruční aktualizací ověř podpis a zálohuj katalog.",13,muted));
        results=column();body.addView(results);nav=new LinearLayout(this);if(glass){nav.setBackground(GlassStyle.panel(this,light,true,30));nav.setPadding(dp(5),dp(4),dp(5),dp(4));nav.setElevation(dp(5));}LinearLayout.LayoutParams navParams=new LinearLayout.LayoutParams(-1,-2);navParams.setMargins(dp(5),dp(8),dp(5),dp(5));root.addView(nav,navParams);setContentView(root);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){} public void onTextChanged(CharSequence s,int st,int before,int count){page=1;render();}public void afterTextChanged(Editable e){}});
        filter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){page=1;render();}public void onNothingSelected(AdapterView<?> p){}});
        sort.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){page=1;render();}public void onNothingSelected(AdapterView<?> p){}});
        try{videos=parse(readBounded(storage.openRead()),true);}catch(FileNotFoundException e){}catch(Exception e){storageFault=true;notice("Katalog nelze otevřít. Změny jsou zablokovány, aby se nepřepsala původní data.");}syncUpload();switchTab(0);handleIncoming(getIntent());
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==ARCHIVE_FILE){if(result==RESULT_OK&&data!=null&&data.getData()!=null)copyArchiveFile(data.getData());else archiveSources.clear();return;}if(request==SYNC_OUT||request==SYNC_IN){if(result==RESULT_OK&&data!=null&&data.getData()!=null)syncFile(data.getData(),request==SYNC_OUT);return;}if(request==CAMERA_PICK){if(result==RESULT_OK&&data!=null&&data.getData()!=null){archiveSources.clear();archiveSources.add(data.getData());try{getContentResolver().takePersistableUriPermission(data.getData(),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}chooseArchiveTree();}return;}if(request==ARCHIVE_TREE){if(result==RESULT_OK&&data!=null&&data.getData()!=null)copyArchive(data.getData());else archiveSources.clear();return;}if(request==DJI_TREE||request==CABLE_TREE){if(result==RESULT_OK&&data!=null&&data.getData()!=null)saveFolder(data.getData(),request==CABLE_TREE);return;}if(request==YT_AUTH){
        if(!authorizing)return;
        if(result!=RESULT_OK||data==null){endAuthorization("Přihlášení zrušeno.");return;}
        try{authorized(com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(data));}catch(Exception e){endAuthorization("Google přihlášení se nepodařilo. Zkontroluj Android OAuth klienta.");}return;
    }if(request==BACKUP_OUT||request==BACKUP_IN||request==RELINK){if(result==RESULT_OK&&data!=null&&data.getData()!=null){if(request==BACKUP_OUT)writeBackup(data.getData());else if(request==BACKUP_IN)readBackup(data.getData());else relink(data.getData());}return;}if(request==PICK_VIDEO&&result==RESULT_OK&&data!=null){addLocal(data);return;}if(request!=PICK||result!=RESULT_OK||data==null||data.getData()==null||importing||storageFault)return;Uri uri=data.getData();
        dialogBuilder().setTitle("Sloučit videotéku?").setMessage("Nový export doplní katalog. Mobilní videa a ručně přiřazené odkazy zůstanou zachované. Žádné video se neposílá na internet.").setNegativeButton("Storno",null).setPositiveButton("Importovat",(d,w)->{
            if(importing||storageFault)return;importing=true;worker.execute(()->{try{byte[] bytes=readBounded(getContentResolver().openInputStream(uri));ArrayList<Video> incoming=parse(bytes,false);ArrayList<Video> next=merge(videos,incoming);persist(next);runOnUiThread(()->{if(isDestroyed())return;videos=next;page=1;importing=false;render();notice("Videotéka importována.");});}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;importing=false;notice("Import selhal. Původní videotéka zůstala zachována.");});}});
        }).show();
    }
    private static String fold(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT);}
    private void showDetails(Video v){ArrayList<String> labels=new ArrayList<>();ArrayList<Runnable> actions=new ArrayList<>();
        if(!v.localUri.isEmpty()){labels.add("Přehrát místní video");actions.add(()->playLocal(v));labels.add("Kompatibilní MP4 (H.264 / AAC)");actions.add(()->convertVideo(v));labels.add("Zálohovat originál do složky / USB");actions.add(()->archiveOne(v));labels.add("Uložit originál přes systém (i cloud)");actions.add(()->archiveFile(v));labels.add("Technické údaje a kodek");actions.add(()->inspectVideo(v));labels.add("Odeslat přes SwissTransfer");actions.add(()->sendFile(v));if(v.yt.isEmpty()&&ResumeStore.exists(this,v.id)){labels.add("Pokračovat v uloženém YouTube přenosu");actions.add(()->resumeYouTube(v));}if(v.yt.isEmpty()){labels.add(needsReview(v)?"YouTube – ověř výsledek":"Nahrát na YouTube");actions.add(()->confirmYouTube(v));}}
        if(needsReview(v)&&(!v.yt.isEmpty()||v.localUri.isEmpty())){labels.add("Ověřit předchozí YouTube přenos");actions.add(()->reviewUpload(v));}
        if(v.detached||!v.localUri.isEmpty()){labels.add(v.localUri.isEmpty()?"Znovu připojit originál":"Změnit / znovu připojit originál");actions.add(()->pickRelink(v));}
        labels.add("Upravit název, datum, aktivitu a YouTube");actions.add(()->editLocal(v));labels.add("Přiřadit / upravit SwissTransfer odkaz");actions.add(()->linkDialog(v,""));
        if(!v.yt.isEmpty()){labels.add("Otevřít YouTube");actions.add(()->open(v.yt));labels.add("QR kód YouTube");actions.add(()->showQr(v.yt));}if(v.originalReady()){labels.add("Otevřít originál");actions.add(()->open(v.original));labels.add("QR kód originálu");actions.add(()->showQr(v.original));}if(!v.yt.isEmpty()||v.originalReady()){labels.add("Sdílet odkazy");actions.add(()->share(v.share()));labels.add("Kopírovat odkazy");actions.add(()->copyLinks(v.share()));}
        labels.add("Odebrat pouze z katalogu");actions.add(()->removeCatalog(v));
        dialogBuilder().setTitle(v.name).setItems(labels.toArray(new String[0]),(d,n)->actions.get(n).run()).setNegativeButton("Zavřít",null).show();
    }
    private void thumbnail(Video v,ImageView image){if(v.localUri.isEmpty())return;String key=v.localUri;visibleThumbs.put(key,image);android.graphics.Bitmap cached=thumbCache.get(key);if(cached!=null){image.setImageBitmap(cached);return;}if(thumbFailed.contains(key)||!thumbPending.add(key))return;
        try{thumbs.execute(()->{android.graphics.Bitmap bitmap=null;android.media.MediaMetadataRetriever mm=new android.media.MediaMetadataRetriever();try{mm.setDataSource(this,Uri.parse(key));if(android.os.Build.VERSION.SDK_INT>=27)bitmap=mm.getScaledFrameAtTime(0,android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC,240,136);}catch(Exception ignored){}finally{try{mm.release();}catch(Exception ignored){}}final android.graphics.Bitmap result=bitmap;runOnUiThread(()->{thumbPending.remove(key);if(isDestroyed())return;if(result!=null){thumbCache.put(key,result);ImageView target=visibleThumbs.get(key);if(target!=null)target.setImageBitmap(result);}else if(thumbFailed.size()<5000)thumbFailed.add(key);});});}catch(java.util.concurrent.RejectedExecutionException e){thumbPending.remove(key);}
    }
    private void copyLinks(String value){android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(cm==null){notice("Schránka není dostupná.");return;}cm.setPrimaryClip(ClipData.newPlainText("CameraKit",value));notice("Odkazy zkopírovány.");}
    private void renderHistory(){
        Map<String,List<Video>> groups=new LinkedHashMap<>();for(Video v:videos)if(!v.original.isEmpty())groups.computeIfAbsent(v.original,k->new ArrayList<>()).add(v);
        TextView heading=text("Uložené přenosy • "+groups.size(),18,ink);heading.setPadding(0,dp(18),0,dp(6));results.addView(heading);int shown=0;
        for(Map.Entry<String,List<Video>> e:groups.entrySet()){if(shown++>=page*PAGE)break;List<Video> group=e.getValue();LinearLayout c=column();c.setBackground(rounded(card));c.setPadding(dp(12),dp(12),dp(12),dp(8));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(6),0,dp(4));results.addView(c,lp);c.addView(text(group.size()+" videí • "+group.get(0).name,15,ink));
            Set<String> dates=new HashSet<>();for(Video v:group)dates.add(v.expiry);String status=dates.size()==1?LibraryTools.expiryLabel(group.get(0).expiry,LocalDate.now()):"Různá data platnosti – zkontroluj jednotlivá videa";c.addView(text(status,12,muted));String link=e.getKey();pair(c,btn("Kopírovat",()->copyLinks(link)),btn("Detail",()->{StringBuilder names=new StringBuilder();for(Video v:group){if(names.length()>3000){names.append("\n…");break;}names.append(v.name).append(" • ").append(LibraryTools.expiryLabel(v.expiry,LocalDate.now())).append("\n");}dialogBuilder().setTitle("Uložený přenos").setMessage(names.toString()).setNegativeButton("Zavřít",null).setPositiveButton("Otevřít odkaz",(d,w)->open(link)).show();}));
        }if(groups.size()>page*PAGE)addAction(results,btn("Další přenosy",()->{page++;render();}));if(groups.isEmpty())results.addView(text("Zatím žádný uložený odkaz na originál.",13,muted));
    }
    private void render(){if(results==null)return;results.removeAllViews();visibleThumbs.clear();int count=pendingIds().size();pendingStatus.setText((count==0?"Žádný rozpracovaný přenos":"Čeká na odkaz: "+count+" videí")+"  •  Vybráno "+selected.size());int online=0,local=0,favCount=0;for(Video v:videos){if(!v.yt.isEmpty())online++;if(!v.localUri.isEmpty())local++;if(favorites.contains(v.id))favCount++;}if(!storageFault)PocketWidget.refresh(this,videos.size(),online);dashboard.setText(videos.size()+" videí   •   "+online+" YouTube   •   "+favCount+" ★\n"+local+" připojených originálů");albumButton.setText(album.isEmpty()?"Alba: všechna":"Album: "+album);if(tab==2){updateStorage();return;}
        ArrayList<Video> shown=new ArrayList<>();String q=fold(search.getText().toString()).trim();int f=filter.getSelectedItemPosition();Set<String> pending=pendingIds();for(Video v:videos){if(tab==1){if(!pending.contains(v.id)&&!selected.contains(v.id))continue;}else{if(!PocketTools.inAlbum(v.activity,album)||!LibraryTools.matches(v.name+" "+v.activity+" "+v.date,q))continue;if(f==1&&!favorites.contains(v.id)||f==2&&v.yt.isEmpty()||f==3&&!v.originalReady()||f==4&&v.originalReady()||f==5&&(v.original.isEmpty()||v.originalReady())||f==6&&v.localUri.isEmpty()||f==7&&!v.yt.isEmpty()||f==8&&!(v.detached||unavailable.contains(v.id)))continue;}shown.add(v);}int order=sort.getSelectedItemPosition();Comparator<Video> cmp;switch(order){case 1:cmp=Comparator.comparing(v->v.date);break;case 2:cmp=Comparator.comparing(v->LibraryTools.fold(v.name));break;case 3:cmp=Comparator.comparingDouble((Video v)->LibraryTools.sizeGB(v.size)).reversed();break;case 4:cmp=Comparator.comparingLong((Video v)->LibraryTools.durationSeconds(v.duration)).reversed();break;default:cmp=Comparator.comparing((Video v)->v.date).reversed();}shown.sort(cmp.thenComparing(v->v.id));summary.setText(shown.size()+" / "+videos.size()+" videí  •  vybráno "+selected.size());if(shown.isEmpty()){TextView empty=text(tab==1?"Žádná vybraná ani rozpracovaná videa.":"Zatím nic k zobrazení. Přidej video nebo změň filtr.",15,muted);empty.setPadding(dp(8),dp(22),dp(8),dp(12));results.addView(empty);}
        for(int i=0;i<Math.min(shown.size(),page*PAGE);i++){Video v=shown.get(i);LinearLayout c=column();c.setBackground(rounded(card));c.setPadding(dp(12),dp(12),dp(12),dp(7));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(8),0,dp(4));results.addView(c,lp);
            LinearLayout row=new LinearLayout(this);row.setGravity(android.view.Gravity.CENTER_VERTICAL);android.widget.FrameLayout thumb=new android.widget.FrameLayout(this);thumb.setBackground(shape(secondary,10));thumb.setClipToOutline(true);TextView play=text("▶",23,accent);play.setGravity(android.view.Gravity.CENTER);thumb.addView(play,new android.widget.FrameLayout.LayoutParams(-1,-1));ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);thumb.addView(image,new android.widget.FrameLayout.LayoutParams(-1,-1));row.addView(thumb,new LinearLayout.LayoutParams(dp(96),dp(66)));thumbnail(v,image);thumb.setContentDescription("Přehrát "+v.name);thumb.setOnClickListener(x->{if(!v.yt.isEmpty())open(v.yt);else if(!v.localUri.isEmpty())playLocal(v);else showDetails(v);});
            LinearLayout info=column();info.setPadding(dp(12),0,0,0);TextView name=text(v.name,16,ink);name.setTypeface(null,android.graphics.Typeface.BOLD);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(name);info.addView(text(v.date+"  •  "+v.activity,12,muted));info.addView(text((v.duration.isEmpty()?"":v.duration+"  •  ")+v.size+(v.resolution.isEmpty()?"":"  •  "+v.resolution),12,muted));row.addView(info,new LinearLayout.LayoutParams(0,-2,1));c.addView(row);info.setOnClickListener(x->showDetails(v));
            String status=(!v.yt.isEmpty()?"YouTube odkaz":"Bez YouTube")+"  ·  "+(v.originalReady()?"Originál: odkaz":!v.original.isEmpty()?"Originál: vypršel":pending.contains(v.id)?"Čeká na odkaz":"Bez originálu");if(needsReview(v))status+="  ·  Ověř YouTube";if(unavailable.contains(v.id)||v.detached)status+="  ·  Originál nepřístupný / odpojený";TextView st=text(status,12,muted);st.setPadding(0,dp(7),0,0);c.addView(st);
            LinearLayout controls=new LinearLayout(this);controls.setGravity(android.view.Gravity.CENTER_VERTICAL);{CheckBox check=new CheckBox(this);check.setText("Vybrat");check.setTextColor(ink);check.setTextSize(12);check.setChecked(selected.contains(v.id));check.setOnCheckedChangeListener((button,checked)->{if(checked&&selected.size()>=MAX_BATCH){check.setChecked(false);notice("Maximálně 50 videí v dávce.");return;}if(checked)selected.add(v.id);else selected.remove(v.id);summary.setText(shown.size()+" / "+videos.size()+" videí  •  vybráno "+selected.size());pendingStatus.setText((count==0?"Žádný rozpracovaný přenos":"Čeká na odkaz: "+count+" videí")+"  •  Vybráno "+selected.size());});controls.addView(check,new LinearLayout.LayoutParams(0,-2,1));}Button fav=btn(favorites.contains(v.id)?"★":"☆",()->{if(!favorites.add(v.id))favorites.remove(v.id);getPreferences(0).edit().putStringSet("favorites",new HashSet<>(favorites)).apply();render();});fav.setContentDescription("Přepnout oblíbené");controls.addView(fav,new LinearLayout.LayoutParams(dp(48),-2));Button more=btn("Detail ›",()->showDetails(v));LinearLayout.LayoutParams ml=new LinearLayout.LayoutParams(dp(90),-2);ml.setMargins(dp(5),0,0,0);controls.addView(more,ml);c.addView(controls);
        }
        if(shown.size()>page*PAGE)addAction(results,btn("Zobrazit dalších "+PAGE,()->{page++;render();}));if(tab==1)renderHistory();
    }
    private boolean needsReview(Video v){return v.youtubeReview||getPreferences(0).getBoolean(uploadMarker(v),false)||ResumeStore.exists(this,v.id);}
    private void chooseAlbum(){
        TreeMap<String,String> groups=new TreeMap<>();Map<String,Integer> counts=new HashMap<>();for(Video v:videos){String label=PocketTools.albumLabel(v.activity);String key=PocketTools.albumKey(v.activity);groups.putIfAbsent(key,label);counts.put(key,counts.getOrDefault(key,0)+1);}
        ArrayList<String> keys=new ArrayList<>(),labels=new ArrayList<>();keys.add("");labels.add("Všechna videa ("+videos.size()+")");for(Map.Entry<String,String> e:groups.entrySet()){keys.add(e.getValue());labels.add(e.getValue()+" ("+counts.get(e.getKey())+")");}
        int checked=0;for(int j=1;j<keys.size();j++)if(PocketTools.albumKey(keys.get(j)).equals(PocketTools.albumKey(album)))checked=j;
        dialogBuilder().setTitle("Alba podle aktivity").setSingleChoiceItems(labels.toArray(new String[0]),checked,(d,n)->{album=keys.get(n);page=1;d.dismiss();render();}).setNegativeButton("Zavřít",null).show();
    }
    private void updateStorage(){
        double known=0;int unknown=0,local=0;for(Video v:videos)if(!v.localUri.isEmpty()){local++;double n=LibraryTools.sizeGB(v.size);if(n<0)unknown++;else known+=n;}
        try{android.os.StatFs st=new android.os.StatFs(getFilesDir().getAbsolutePath());long free=st.getAvailableBytes();storageStatus.setText(PocketTools.storageText(free,known,local,unknown,unavailable.size()));}catch(Exception e){storageStatus.setText("Volné místo nelze zjistit. Připojených souborů: "+local);}
    }
    private void auditOrigins(){
        if(importing||storageFault){notice("Katalog právě není připraven.");return;}ArrayList<Video> local=new ArrayList<>();for(Video v:videos)if(!v.localUri.isEmpty())local.add(v);if(local.isEmpty()){notice("Žádné připojené originály.");return;}
        // Bounded check, user can repeat on individual missing items via relink.
        int start=auditOffset>=local.size()?0:auditOffset;int end=Math.min(start+100,local.size());ArrayList<Video> batch=new ArrayList<>(local.subList(start,end));auditOffset=end==local.size()?0:end;
        importing=true;notice("Kontroluji přístup k souborům…");worker.execute(()->{Set<String> failed=new HashSet<>();for(Video v:batch){if(Thread.currentThread().isInterrupted())break;try(android.os.ParcelFileDescriptor fd=getContentResolver().openFileDescriptor(Uri.parse(v.localUri),"r")){if(fd==null)failed.add(v.id);}catch(Exception e){failed.add(v.id);}}
            runOnUiThread(()->{if(isDestroyed())return;importing=false;for(Video v:batch)unavailable.remove(v.id);unavailable.addAll(failed);render();notice("Kontrola "+(start+1)+"–"+end+" / "+local.size()+": "+failed.size()+" nyní nepřístupných. "+(end<local.size()?"Další stisk zkontroluje další dávku. ":"")+"Žádné soubory nebyly změněny.");});});
    }
    private void releaseIfUnused(String uri){if(uri.isEmpty())return;for(Video item:videos)if(uri.equals(item.localUri))return;releaseUri(Uri.parse(uri));}
    private void removeCatalog(Video v){
        if(importing||storageFault||!videos.contains(v))return;if(pendingIds().contains(v.id)||needsReview(v)){notice("Nejdřív vyřeš rozpracovaný přenos nebo ověř YouTube Studio.");return;}
        dialogBuilder().setTitle("Odebrat pouze z katalogu?").setMessage("Záznam a jeho uložené odkazy zmizí z Pocketu. Originální soubor ani videa na YouTube či SwissTransferu se nesmažou. "+v.name).setNegativeButton("Storno",null).setPositiveButton("Odebrat",(d,w)->{if(importing||storageFault||!videos.contains(v)||pendingIds().contains(v.id)||needsReview(v))return;ArrayList<Video> next=new ArrayList<>(videos);next.remove(v);try{persist(next);}catch(Exception e){notice("Záznam se nepodařilo odebrat.");return;}videos=next;selected.remove(v.id);favorites.remove(v.id);unavailable.remove(v.id);getPreferences(0).edit().putStringSet("favorites",new HashSet<>(favorites)).apply();releaseIfUnused(v.localUri);thumbCache.remove(v.localUri);thumbFailed.remove(v.localUri);render();notice("Odebráno z katalogu. Originál zůstal nedotčen.");}).show();
    }
    private void shareSelected(){
        if(importing||storageFault)return;ArrayList<String> lines=new ArrayList<>();for(Video v:videos)if(selected.contains(v.id)&&(!v.yt.isEmpty()||v.originalReady()))lines.add(v.share());if(lines.isEmpty()){notice("Vyber videa s uloženými odkazy.");return;}String value=String.join("\n\n",lines);if(value.length()>200000){notice("Výběr je příliš dlouhý. Rozděl ho.");return;}
        dialogBuilder().setTitle("Sdílet odkazy?").setMessage("Odkazy k "+lines.size()+" videím. Neveřejné odkazy může otevřít každý, kdo je získá.").setNegativeButton("Storno",null).setNeutralButton("Kopírovat",(d,w)->copyLinks(value)).setPositiveButton("Sdílet",(d,w)->share(value)).show();
    }
    private void chooseFolder(boolean cable){
        if(importing||storageFault||updateBusy)return;
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),cable?CABLE_TREE:DJI_TREE);}catch(RuntimeException e){notice("Výběr složky není dostupný.");}
    }
    private void saveFolder(Uri tree,boolean cable){
        if(importing||storageFault)return;
        try{
            if(!"content".equals(tree.getScheme())||!android.provider.DocumentsContract.isTreeUri(tree))throw new IOException();
            getContentResolver().takePersistableUriPermission(tree,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if(!getPreferences(0).edit().putString(cable?CABLE_FOLDER:DJI_FOLDER,tree.toString()).commit())throw new IOException();
            notice("Složka uložena. Přístup k dříve vybraným složkám zůstává kvůli existujícím videím.");
        }catch(Exception e){notice("Trvalý přístup ke složce se nepodařilo uložit.");return;}
        scanFolder(cable);
    }
    private void scanFolder(boolean cable){
        if(importing||storageFault||updateBusy){notice("Nejprve dokonči aktuální operaci.");return;}
        String saved=getPreferences(0).getString(cable?CABLE_FOLDER:DJI_FOLDER,"");if(saved.isEmpty()){chooseFolder(cable);return;}
        Set<String> known=new HashSet<>();for(Video v:videos){String k=DjiFolder.key(Uri.parse(v.localUri));if(!k.isEmpty())known.add(k);}
        importing=true;worker.execute(()->{try{
            DjiFolder.Result r=DjiFolder.scan(getContentResolver(),Uri.parse(saved),known,MAX_BATCH,cable);
            runOnUiThread(()->{if(isDestroyed())return;importing=false;
                if(r.files.isEmpty()){notice(r.more?"Limit kontroly složky dosažen; zkus menší složku.":"Žádná nová odpovídající videa v této složce.");return;}
                dialogBuilder().setTitle(cable?"Nalezeny kabelové kopie":"Nalezena DJI videa").setMessage("Přidat "+r.files.size()+" nových videí do katalogu? Originály zůstanou ve složce, nic se nenahrává."+(r.more?" Další dávku najdeš opakováním kontroly.":"")).setNegativeButton("Storno",null).setPositiveButton("Přidat",(d,w)->importFolder(saved,r.files,cable)).show();
            });
        }catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;importing=false;notice("Složka není dostupná. Vyber ji znovu v nastavení.");});}});
    }
    private void importFolder(String folder,List<Uri> files,boolean cable){
        if(importing||storageFault||updateBusy||!folder.equals(getPreferences(0).getString(cable?CABLE_FOLDER:DJI_FOLDER,"")))return;
        ArrayList<Video> next=new ArrayList<>(videos);Set<String> known=new HashSet<>();for(Video v:videos){String k=DjiFolder.key(Uri.parse(v.localUri));if(!k.isEmpty())known.add(k);}
        importing=true;worker.execute(()->{try{int count=0,failed=0;for(Uri u:files){String k=DjiFolder.key(u);if(k.isEmpty()||!known.add(k))continue;if(next.size()>=5000){failed++;continue;}try{Video v=readLocal(u);v.activity=cable?"Kabelový import":"DJI";next.add(v);count++;}catch(Exception e){failed++;}}
            if(count>0)persist(next);final int a=count,f=failed;
            runOnUiThread(()->{if(isDestroyed())return;videos=next;importing=false;page=1;render();notice((cable?"Kabel":"DJI")+": přidáno "+a+" • nedostupné "+f);});
        }catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;importing=false;render();notice("Import selhal; původní katalog zůstal zachován.");});}});
    }
    private void uploadPolicy(){
        if(importing||authorizing||UploadService.busy()){notice("Podmínky lze měnit mimo přenos.");return;}
        android.content.SharedPreferences prefs=getSharedPreferences(UploadGuard.STORE,0);
        boolean[] checked={prefs.getBoolean("wifi",true),prefs.getBoolean("charging",false),prefs.getBoolean("battery",true)};
        dialogBuilder().setTitle("Podmínky YouTube uploadu").setMultiChoiceItems(new String[]{"Pouze neomezená Wi-Fi (doporučeno)","Pouze při připojené nabíječce","Minimálně 20 % baterie"},checked,(d,i,on)->checked[i]=on).setNegativeButton("Storno",null).setPositiveButton("Uložit",(d,w)->{
            if(importing||UploadService.busy())return;
            if(!prefs.edit().putBoolean("wifi",checked[0]).putBoolean("charging",checked[1]).putBoolean("battery",checked[2]).commit()){notice("Nastavení se nepodařilo uložit.");return;}notice(checked[0]?"Podmínky uloženy.":"Podmínky uloženy. Mobilní data jsou povolena.");
        }).show();
    }
    private void pickVideo(){if(importing||storageFault){notice("Katalog není připraven k zápisu.");return;}Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(i,PICK_VIDEO);}catch(Exception e){notice("Výběr videa není dostupný.");}}
    private ArrayList<Video> merge(ArrayList<Video> old,ArrayList<Video> incoming){
        Map<String,Video> m=new LinkedHashMap<>();for(Video v:old)m.put(v.id,v);
        for(Video v:incoming){Video before=m.get(v.id);if(before!=null){v.localUri=before.localUri;v.detached=before.detached;v.youtubeReview=needsReview(before);if(v.resolution.isEmpty())v.resolution=before.resolution;if(v.duration.isEmpty())v.duration=before.duration;if(before.metadataEdit){v.name=before.name;v.activity=before.activity;v.date=before.date;v.yt=before.yt;v.metadataEdit=true;}if(before.localEdit){v.original=before.original;v.expiry=before.expiry;v.localEdit=true;}}m.put(v.id,v);}ArrayList<Video> next=new ArrayList<>(m.values());next.sort((x,y)->y.date.compareTo(x.date));return next;
    }
    private void persist(ArrayList<Video> list)throws Exception{if(storageFault)throw new IOException("Katalog není připraven k zápisu");if(list.size()>5000)throw new IOException("Katalog je plný");JSONArray arr=new JSONArray();for(Video v:list)arr.put(v.json());byte[] bytes=new JSONObject().put("version",1).put("videos",arr).toString().getBytes(StandardCharsets.UTF_8);if(bytes.length>LIMIT)throw new IOException("Katalog je příliš velký");FileOutputStream out=storage.startWrite();try{out.write(bytes);storage.finishWrite(out);}catch(IOException e){storage.failWrite(out);throw e;}}
    private void addLocal(Intent data){
        if(importing||storageFault)return;
        LinkedHashSet<Uri> picked=new LinkedHashSet<>();ClipData clip=data.getClipData();if(clip!=null){if(clip.getItemCount()>MAX_BATCH){notice("Vyber maximálně 50 videí najednou.");return;}for(int i=0;i<clip.getItemCount();i++){Uri u=clip.getItemAt(i).getUri();if(u!=null)picked.add(u);}}if(data.getData()!=null)picked.add(data.getData());
        if(picked.isEmpty()||picked.size()>MAX_BATCH){notice("Vyber 1 až 50 videí.");return;}
        ArrayList<Video> next=new ArrayList<>(videos);Set<String> known=new HashSet<>();for(Video v:videos){known.add(v.localUri);String key=DjiFolder.key(Uri.parse(v.localUri));if(!key.isEmpty())known.add("doc:"+key);}Set<Uri> prior=new HashSet<>();for(android.content.UriPermission permission:getContentResolver().getPersistedUriPermissions())if(permission.isReadPermission())prior.add(permission.getUri());
        ArrayList<Uri> ready=new ArrayList<>(), acquired=new ArrayList<>();int duplicates=0,failed=0;
        for(Uri uri:picked){if(!"content".equals(uri.getScheme())){failed++;continue;}String key=DjiFolder.key(uri);if(known.contains(uri.toString())||(!key.isEmpty()&&known.contains("doc:"+key))){duplicates++;continue;}try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);ready.add(uri);known.add(uri.toString());if(!key.isEmpty())known.add("doc:"+key);if(!prior.contains(uri))acquired.add(uri);}catch(Exception e){failed++;}}
        final int skipped=duplicates,initialFailed=failed;if(ready.isEmpty()){notice("Přidáno 0 • duplicity "+skipped+" • nedostupné "+failed);return;}
        importing=true;render();worker.execute(()->{int added=0,errors=initialFailed;Set<Uri> used=new HashSet<>();try{
            for(Uri uri:ready){if(next.size()>=5000){errors++;continue;}try{Video v=readLocal(uri);next.add(v);used.add(uri);added++;}catch(Exception e){errors++;}}
            if(added>0)persist(next);for(Uri u:acquired)if(!used.contains(u))releaseUri(u);final int aCount=added,eCount=errors;
            runOnUiThread(()->{if(isDestroyed())return;videos=next;importing=false;page=1;render();notice("Přidáno "+aCount+" • duplicity "+skipped+" • nedostupné "+eCount);});
        }catch(Exception e){for(Uri u:acquired)releaseUri(u);runOnUiThread(()->{if(isDestroyed())return;importing=false;render();notice("Import selhal. Původní katalog zůstal zachován.");});}});
    }
    private void releaseUri(Uri uri){try{getContentResolver().releasePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}}
    private Video readLocal(Uri uri)throws Exception{
        String type=getContentResolver().getType(uri);
        try(android.os.ParcelFileDescriptor fd=getContentResolver().openFileDescriptor(uri,"r")){if(fd==null||fd.getStatSize()==0)throw new IOException("Soubor není dostupný nebo je prázdný");}
        String name="Video",size="Neznámá velikost";try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){if(c!=null&&c.moveToFirst()){if(!c.isNull(0))name=c.getString(0);if(!c.isNull(1)&&c.getLong(1)>=0)size=String.format(Locale.ROOT,"%.2f GB",c.getLong(1)/1e9);}}
        if(!CableRules.videoMime(type)&&!CableRules.candidate(name,type))throw new IOException("Nepodporovaný typ");if(name.length()>500)name=name.substring(0,500);Video v=new Video();v.id=UUID.randomUUID().toString().replace("-","");v.name=name;v.activity="Mobilní import";v.date=VideoMetadata.date(name,LocalDate.now().toString());v.duration="";
        android.media.MediaMetadataRetriever mm=new android.media.MediaMetadataRetriever();try{mm.setDataSource(this,uri);v.date=VideoMetadata.recordedDate(name,mm.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DATE),v.date);v.duration=VideoMetadata.duration(mm.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION));v.resolution=LibraryTools.resolution(mm.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH),mm.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT),mm.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION));}catch(Exception ignored){}finally{try{mm.release();}catch(Exception ignored){}}
        if(!CableRules.videoMime(type))VideoSource.mime(this,uri);
        v.size=size;v.yt="";v.original="";v.expiry="";v.localUri=uri.toString();return v;
    }
    private Set<String> pendingIds(){return new LinkedHashSet<>(getPreferences(0).getStringSet(PENDING,Collections.emptySet()));}
    private void sendSelected(){ArrayList<Video> batch=new ArrayList<>();for(Video v:videos)if(selected.contains(v.id)){if(v.localUri.isEmpty()){notice("Výběr obsahuje video bez místního originálu. Pro SwissTransfer vyber jen místní videa.");return;}batch.add(v);}sendBatch(batch);}
    private void sendFile(Video v){sendBatch(Collections.singletonList(v));}
    private void compareSelected(){
        if(importing||storageFault||updateBusy)return;
        ArrayList<Video> pair=new ArrayList<>();for(Video v:videos)if(selected.contains(v.id))pair.add(v);
        if(pair.size()!=2||pair.get(0).localUri.isEmpty()||pair.get(1).localUri.isEmpty()){notice("Vyber právě dvě videa s místním originálem.");return;}
        dialogBuilder().setTitle("Porovnat obsah?").setMessage("Přečte se celý obsah obou souborů. U velkých videí to může trvat a spotřebovat baterii. Nejprve dokonči kopírování. Nic se nemaže ani nenahrává.").setNegativeButton("Storno",null).setPositiveButton("Porovnat",(d,w)->{
            if(importing||storageFault||updateBusy||UploadService.busy())return;importing=true;notice("Porovnávám soubory…");worker.execute(()->{String result;try{
                String[] hashes=new String[2];for(int j=0;j<2;j++){try(InputStream in=getContentResolver().openInputStream(Uri.parse(pair.get(j).localUri))){hashes[j]=CableRules.hash(in);}}
                result=hashes[0].equals(hashes[1])?"Přečtený obsah obou souborů je shodný (SHA-256).":"Obsah souborů se liší. Může jít o jinou verzi stejného záběru.";
            }catch(Exception e){result="Porovnání selhalo. Zkontroluj dostupnost obou originálů.";}final String message=result;
            runOnUiThread(()->{if(isDestroyed())return;importing=false;dialogBuilder().setTitle("Výsledek porovnání").setMessage(message).setPositiveButton("OK",null).show();});});}).show();
    }
    private void inspectVideo(Video v){
        if(importing||storageFault||updateBusy)return;importing=true;worker.execute(()->{
            String result;android.media.MediaExtractor extractor=new android.media.MediaExtractor();
            try{extractor.setDataSource(this,Uri.parse(v.localUri),null);StringBuilder b=new StringBuilder();
                for(int j=0;j<extractor.getTrackCount()&&j<32;j++){android.media.MediaFormat f=extractor.getTrackFormat(j);String mime=f.getString(android.media.MediaFormat.KEY_MIME);if(mime==null||!mime.startsWith("video/"))continue;
                    b.append("Kodek: ").append(mime).append("\n");
                    for(String key:new String[]{android.media.MediaFormat.KEY_WIDTH,android.media.MediaFormat.KEY_HEIGHT,android.media.MediaFormat.KEY_FRAME_RATE,android.media.MediaFormat.KEY_BIT_RATE,android.media.MediaFormat.KEY_PROFILE}){try{if(f.containsKey(key))b.append(key).append(": ").append(f.getInteger(key)).append("\n");}catch(RuntimeException ignored){}}
                    try{String decoder=new android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).findDecoderForFormat(f);b.append(decoder==null?"Systém nenahlásil odpovídající dekodér.\n":"Nalezen dekodér: "+decoder+"\n");}catch(RuntimeException ignored){}break;
                }result=b.length()==0?"Video stopa nebyla rozpoznána.":b.toString();
            }catch(Exception e){result="Technické údaje nelze načíst. Soubor může být nedostupný, neúplný nebo v nepodporovaném formátu.";}finally{try{extractor.release();}catch(Exception ignored){}}final String message=result+"\nNejde o úplný test přehrávání. Pokud je obraz černý, zkus jiný přehrávač nebo kompatibilní kopii H.264. Originál Pocket nemění.";
            runOnUiThread(()->{if(isDestroyed())return;importing=false;dialogBuilder().setTitle("Technické údaje").setMessage(message).setNegativeButton("Zavřít",null).setPositiveButton("Přehrát",(d,w)->playLocal(v)).show();});});
    }
    private void playLocal(Video v){try{Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(v.localUri),"video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,"Vyber přehrávač"));}catch(Exception e){notice("Video není dostupné nebo chybí přehrávač.");}}
    private void sendBatch(List<Video> batch){
        if(importing||storageFault)return;
        if(batch.isEmpty()||batch.size()>MAX_BATCH){notice("Vyber 1 až 50 místních videí.");return;}
        ArrayList<Video> snapshot=new ArrayList<>(batch);String message= snapshot.size()+" videí. Vyber SwissTransfer v nabídce Androidu a potvrď přenos v něm. Limit služby je 50 GB na přenos; velikost před odesláním zkontroluj. Pocket nepozná dokončení uploadu.";
        if(!pendingIds().isEmpty())message+="\nPředchozí rozpracovaný výběr bude nahrazen, nikoli jeho uložené odkazy.";
        dialogBuilder().setTitle("Předat originály?").setMessage(message).setNegativeButton("Storno",null).setPositiveButton("Vybrat aplikaci",(d,w)->{
            if(importing||storageFault)return;try{ArrayList<Uri> uris=new ArrayList<>();Set<String> ids=new LinkedHashSet<>();TransferBatch sizes=new TransferBatch();
                for(Video v:snapshot){Uri u=Uri.parse(v.localUri);VideoSource.mime(this,u);try(android.os.ParcelFileDescriptor fd=getContentResolver().openFileDescriptor(u,"r")){if(fd==null)throw new IOException();long size=fd.getStatSize();if(!sizes.add(size)){notice("Známá velikost přesahuje 50 GB. Rozděl přenos.");return;}}uris.add(u);ids.add(v.id);}
                Intent send=new Intent(uris.size()==1?Intent.ACTION_SEND:Intent.ACTION_SEND_MULTIPLE).setType("video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                if(uris.size()==1)send.putExtra(Intent.EXTRA_STREAM,uris.get(0));else send.putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris);
                ClipData clips=ClipData.newRawUri("video",uris.get(0));for(int j=1;j<uris.size();j++)clips.addItem(new ClipData.Item(uris.get(j)));send.setClipData(clips);
                Set<String> previous=pendingIds();if(!getPreferences(0).edit().putStringSet(PENDING,ids).commit()){notice("Rozpracovaný přenos se nepodařilo uložit.");return;}
                try{startActivity(Intent.createChooser(send,"Vyber SwissTransfer"));}catch(Exception e){getPreferences(0).edit().putStringSet(PENDING,previous).commit();throw e;}render();if(sizes.unknownCount()>0)notice("Některé velikosti nejsou známé. Limit ověř ve SwissTransferu.");
            }catch(Exception e){notice("Video není dostupné nebo chybí vhodná aplikace. Zkus SwissTransfer otevřít ručně.");}
        }).show();
    }
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleIncoming(i);}
    private void handleIncoming(Intent i){if(i==null||!Intent.ACTION_SEND.equals(i.getAction()))return;CharSequence s;try{s=i.getCharSequenceExtra(Intent.EXTRA_TEXT);}catch(RuntimeException e){notice("Sdílený text nelze přečíst.");return;}i.setAction(null);i.removeExtra(Intent.EXTRA_TEXT);if(s==null)return;List<String> links=TransferLinks.fromText(s.toString());if(links.isEmpty()){notice("Ve sdíleném textu není podporovaný odkaz SwissTransfer.");return;}if(links.size()==1)chooseVideo(links.get(0));else dialogBuilder().setTitle("Vyber odkaz").setItems(links.toArray(new String[0]),(d,n)->chooseVideo(links.get(n))).setNegativeButton("Storno",null).show();}
    private void manualLink(){if(importing||storageFault){notice("Katalog není připraven k zápisu.");return;}EditText e=new EditText(this);e.setHint("Vlož celý odkaz nebo sdílený text");e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);LinearLayout form=column();form.setPadding(dp(18),0,dp(18),0);form.addView(e);AlertDialog dialog=dialogBuilder().setTitle("Vložit odkaz SwissTransfer").setView(form).setNegativeButton("Storno",null).setPositiveButton("Pokračovat",null).create();dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(y->{List<String> links=TransferLinks.fromText(e.getText().toString());if(links.isEmpty()){e.setError("Neplatný odkaz. Zkopíruj celou HTTPS adresu ze SwissTransferu.");return;}dialog.dismiss();if(links.size()==1)chooseVideo(links.get(0));else dialogBuilder().setTitle("Vyber odkaz").setItems(links.toArray(new String[0]),(dlg,n)->chooseVideo(links.get(n))).setNegativeButton("Storno",null).show();}));dialog.show();styleDialog(dialog);}
    private void chooseVideo(String link){
        if(importing||storageFault){notice("Katalog není připraven k zápisu. Zkus odkaz vložit znovu.");return;}
        if(videos.isEmpty()){notice("Nejdřív přidej video do katalogu.");return;}
        ArrayList<Video> choices=new ArrayList<>(videos);Set<String> pending=pendingIds();choices.sort((a,b)->Boolean.compare(pending.contains(b.id),pending.contains(a.id)));
        String[] names=new String[choices.size()];boolean[] checked=new boolean[choices.size()];
        for(int n=0;n<names.length;n++){Video v=choices.get(n);names[n]=(pending.contains(v.id)?"Čeká • ":"")+v.name+" • "+v.date;checked[n]=pending.contains(v.id);}
        dialogBuilder().setTitle("Ke kterým videím patří odkaz?").setMultiChoiceItems(names,checked,(d,n,c)->checked[n]=c).setNegativeButton("Storno",null).setPositiveButton("Pokračovat",(d,w)->{ArrayList<Video> batch=new ArrayList<>();for(int n=0;n<checked.length;n++)if(checked[n])batch.add(choices.get(n));if(batch.isEmpty()||batch.size()>MAX_BATCH){notice("Vyber 1 až 50 videí.");return;}batchLink(batch,link);}).show();
    }
    private void batchLink(List<Video> batch,String link){
        if(importing||storageFault)return;
        LinearLayout form=column();form.setPadding(dp(18),0,dp(18),0);TextView url=text(link,13,ink);form.addView(url);
        EditText expiry=new EditText(this);expiry.setSingleLine();expiry.setHint("Platnost do RRRR-MM-DD (volitelně)");form.addView(expiry);
        StringBuilder names=new StringBuilder();int replaced=0;for(Video v:batch){if(names.length()<750)names.append(v.name).append("\n");if(!v.original.isEmpty()&&!v.original.equals(link))replaced++;}
        String message="Stejný odkaz uložíš k "+batch.size()+" videím. Ověř, že všechna jsou v tomto přenosu. Platnost není ověřována online.\n"+names+(replaced>0?"\nPozor: nahradíš "+replaced+" existujících odkazů.":"");
        AlertDialog dialog=dialogBuilder().setTitle("Potvrdit přiřazení").setMessage(message).setView(form).setNegativeButton("Storno",null).setPositiveButton("Uložit",null).create();
        dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(y->{if(importing||storageFault)return;String date=expiry.getText().toString().trim();try{if(!date.isEmpty()&&(!LocalDate.parse(date).toString().equals(date)||date.length()!=10))throw new Exception();}catch(Exception e){expiry.setError("Použij RRRR-MM-DD");return;}
            Map<String,Video> updates=new HashMap<>();try{for(Video v:batch){Video copy=new Video(v.json(),true);copy.original=link;copy.expiry=date;copy.localEdit=true;updates.put(copy.id,copy);}ArrayList<Video> next=new ArrayList<>();for(Video v:videos)next.add(updates.getOrDefault(v.id,v));persist(next);videos=next;Set<String> pending=pendingIds();pending.removeAll(updates.keySet());getPreferences(0).edit().putStringSet(PENDING,pending).commit();selected.removeAll(updates.keySet());dialog.dismiss();render();notice("Odkaz uložen k "+batch.size()+" videím.");}catch(Exception e){notice("Uložení selhalo. Původní katalog zůstal zachován.");}
        }));dialog.show();styleDialog(dialog);
    }
    private void linkDialog(Video v,String preset){if(importing||storageFault){notice("Katalog není připraven k zápisu.");return;}LinearLayout form=column();form.setPadding(dp(18),0,dp(18),0);EditText link=new EditText(this);link.setHint("SwissTransfer odkaz");link.setSingleLine();link.setText(preset.isEmpty()?v.original:preset);form.addView(link);EditText expiry=new EditText(this);expiry.setHint("Platnost do RRRR-MM-DD (volitelně)");expiry.setSingleLine();expiry.setText(preset.isEmpty()?v.expiry:"");form.addView(expiry);AlertDialog dialog=dialogBuilder().setTitle(v.name).setMessage("Odkaz se uloží pouze do tohoto videa. Datum platnosti zadej podle SwissTransferu.").setView(form).setNegativeButton("Storno",null).setPositiveButton("Uložit",null).create();dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(y->{if(importing)return;String raw=link.getText().toString().trim(),value=TransferLinks.swiss(raw),date=expiry.getText().toString().trim();if(value.isEmpty()){link.setError("Zadej platný odkaz SwissTransfer");return;}try{if(!date.isEmpty()){if(!LocalDate.parse(date).toString().equals(date)||date.length()!=10)throw new Exception();}}catch(Exception e){expiry.setError("Použij RRRR-MM-DD");return;}String prev=v.original,prevDate=v.expiry;boolean prevEdit=v.localEdit;v.original=value;v.expiry=date;v.localEdit=true;try{persist(videos);Set<String> pending=pendingIds();pending.remove(v.id);getPreferences(0).edit().putStringSet(PENDING,pending).commit();dialog.dismiss();render();notice("Odkaz uložen.");}catch(Exception e){v.original=prev;v.expiry=prevDate;v.localEdit=prevEdit;notice("Uložení selhalo; původní odkaz zachován.");}}));dialog.show();styleDialog(dialog);}
    private void editLocal(Video v){if(importing||storageFault)return;LinearLayout form=column();form.setPadding(dp(18),0,dp(18),0);EditText name=new EditText(this),activity=new EditText(this),yt=new EditText(this),recorded=new EditText(this);name.setSingleLine();name.setHint("Název");name.setText(v.name);activity.setSingleLine();activity.setHint("Aktivita");activity.setText(v.activity);yt.setSingleLine();yt.setHint("YouTube odkaz (volitelné)");yt.setText(v.yt);recorded.setSingleLine();recorded.setHint("Datum záznamu RRRR-MM-DD");recorded.setText(v.date);form.addView(name);form.addView(activity);form.addView(recorded);form.addView(yt);
        AlertDialog dialog=dialogBuilder().setTitle("Údaje videa").setMessage("Ručně vložený YouTube odkaz nemá ověřenou viditelnost.").setView(form).setNegativeButton("Storno",null).setPositiveButton("Uložit",null).create();dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(y->{if(importing||storageFault)return;String n=name.getText().toString().trim(),a=activity.getText().toString().trim(),raw=yt.getText().toString().trim(),link=TransferLinks.youtube(raw);if(n.isEmpty()||n.length()>500){name.setError("Zadej 1–500 znaků");return;}if(a.length()>300){activity.setError("Max. 300 znaků");return;}if(!raw.isEmpty()&&link.isEmpty()){yt.setError("Vlož odkaz na YouTube video");return;}String date=recorded.getText().toString().trim();try{if(date.length()!=10||!LocalDate.parse(date).toString().equals(date))throw new Exception();}catch(Exception e){recorded.setError("Použij platné RRRR-MM-DD");return;}String prev=v.name,prevActivity=v.activity,prevYt=v.yt,prevDate=v.date;boolean prevMeta=v.metadataEdit;v.name=n;v.activity=a;v.date=date;v.yt=link;v.metadataEdit=true;try{persist(videos);dialog.dismiss();render();notice("Údaje uloženy.");}catch(Exception e){v.name=prev;v.activity=prevActivity;v.yt=prevYt;v.date=prevDate;v.metadataEdit=prevMeta;notice("Změny se nepodařilo uložit.");}}));dialog.show();styleDialog(dialog);}
    private void open(String link){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link)));}catch(Exception e){notice("Nemáš aplikaci pro otevření odkazu.");}}
    private void share(String value){Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,value);startActivity(Intent.createChooser(i,"Sdílet video"));}
    private boolean canUpdate(){return !importing&&!authorizing&&!compatibility.busy()&&!UploadService.busy()&&!pendingUploadOutcome()&&!storageFault;}
    private boolean updateAlive(){return !updateClosed&&!isDestroyed()&&!isFinishing();}
    private void openReleases(){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(UpdateRules.RELEASES_PAGE)));}
        catch(android.content.ActivityNotFoundException e){notice("Prohlížeč není dostupný.");}
    }
    private void checkUpdates(){
        if(updateBusy)return;if(!canUpdate()){notice("Nejdřív dokonči práci s katalogem nebo YouTube přenos.");return;}
        updateBusy=true;updateStatus.setText("Kontrola dostupnosti…");
        updateWorker.execute(()->{try{PocketUpdater.Release r=PocketUpdater.check();android.content.pm.PackageInfo p=PocketUpdater.installed(this);boolean newer=r!=null&&UpdateRules.newVersion(PocketUpdater.code(p),r.code), debug=PocketUpdater.debug(p);
            runOnUiThread(()->{if(!updateAlive())return;updateBusy=false;if(!newer){updateStatus.setText("Není hlášena novější stabilní verze.");return;}updateStatus.setText("Hlášená verze "+r.version+(debug?" • ladicí instalace":""));
                dialogBuilder().setTitle("Pocket "+r.version).setMessage("Údaj pochází z HTTPS kanálu, nikoli z ověřeného podpisu APK. Pocket nic nestahuje ani neinstaluje. Před aktualizací zálohuj katalog a ověř podpis.\n\n"+(debug?"Ladicí podpis nemusí být kompatibilní s release verzí.\n\n":"")+r.notes).setNegativeButton("Zavřít",null).setPositiveButton("Stránka vydání",(a,b)->openReleases()).show();});
        }catch(Exception e){runOnUiThread(()->{if(!updateAlive())return;updateBusy=false;updateStatus.setText("Kontrola se nezdařila. Kanál nemusí být publikovaný.");notice("Dostupnost aktualizace zatím nelze zjistit.");});}});
    }
    private void syncMenu(){if(importing||storageFault||updateBusy)return;if(selected.isEmpty()){notice("Nejdřív označ místní videa ve videotéce (max. 50).");return;}dialogBuilder().setTitle("Výměna odkazů s notebookem").setMessage("Offline JSON podle SHA-256 originálu. Přenášej jen mezi vlastními zařízeními. Import pouze doplní prázdné odkazy, nepřepíše existující ani neověřené YouTube pokusy. Viditelnost importovaného YouTube odkazu není ověřena.").setNeutralButton("Storno",null).setPositiveButton("Export",(d,w)->{try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"CameraKit-Sync-"+LocalDate.now()+".json"),SYNC_OUT);}catch(Exception e){notice("Výběr souboru není dostupný.");}}).setNegativeButton("Import",(d,w)->{try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),SYNC_IN);}catch(Exception e){notice("Výběr souboru není dostupný.");}}).show();}
    private void syncFile(Uri target,boolean export){if(importing||storageFault||updateBusy||UploadService.busy())return;ArrayList<Video> source=new ArrayList<>();for(Video v:videos)if(selected.contains(v.id)&&!v.localUri.isEmpty())source.add(v);if(source.isEmpty()){notice("Žádné vybrané místní video.");return;}
        importing=true;notice("Počítám SHA-256 vybraných originálů…");worker.execute(()->{try{Map<String,JSONObject> incoming=new HashMap<>();JSONArray output=new JSONArray();ArrayList<Video> next=new ArrayList<>(videos);int changed=0,skipped=0;
            if(!export){JSONObject root=new JSONObject(new String(readBounded(getContentResolver().openInputStream(target)),StandardCharsets.UTF_8));if(!"CameraKitLinkSync".equals(root.optString("format"))||root.getInt("version")!=1)throw new IOException();JSONArray rows=root.getJSONArray("videos");if(rows.length()>5000)throw new IOException();for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);String hash=row.getString("sha256");if(!hash.matches("[0-9a-f]{64}")||incoming.put(hash,row)!=null)throw new IOException();String rawY=bounded(row,"youtube",4096),y=TransferLinks.youtube(rawY);if(!rawY.isEmpty()&&y.isEmpty())throw new IOException();String o=verified(bounded(row,"original",4096),false),exp=bounded(row,"expiry",10);if(!exp.isEmpty()){LocalDate.parse(exp);if(o.isEmpty())throw new IOException();}}}
            Set<String> seen=new HashSet<>();for(Video v:source){String hash;try(InputStream in=getContentResolver().openInputStream(Uri.parse(v.localUri))){hash=CableRules.hash(in);}catch(Exception e){skipped++;continue;}
                if(export){if(!seen.add(hash)){skipped++;continue;}String y=needsReview(v)?"":TransferLinks.youtube(v.yt);String o=v.originalReady()?v.original:"";if(y.isEmpty()&&o.isEmpty())continue;output.put(new JSONObject().put("sha256",hash).put("youtube",y).put("original",o).put("expiry",o.isEmpty()?"":v.expiry));}
                else{JSONObject row=incoming.get(hash);if(row==null)continue;Video copy=new Video(v.json(),true);String rawY=bounded(row,"youtube",4096),y=TransferLinks.youtube(rawY);if(!rawY.isEmpty()&&y.isEmpty())throw new IOException();String o=verified(bounded(row,"original",4096),false),exp=bounded(row,"expiry",10);boolean edit=false;if(copy.yt.isEmpty()&&!needsReview(v)&&!y.isEmpty()){copy.yt=y;copy.metadataEdit=true;edit=true;}if(copy.original.isEmpty()&&!o.isEmpty()&&(exp.isEmpty()||!LocalDate.parse(exp).isBefore(LocalDate.now()))){copy.original=o;copy.expiry=exp;copy.localEdit=true;edit=true;}if(edit){next.set(next.indexOf(v),copy);changed++;}}
            }
            if(export){byte[] b=new JSONObject().put("format","CameraKitLinkSync").put("version",1).put("videos",output).toString().getBytes(StandardCharsets.UTF_8);if(b.length>LIMIT)throw new IOException();try(OutputStream out=getContentResolver().openOutputStream(target,"wt")){if(out==null)throw new IOException();out.write(b);}}else if(changed>0)persist(next);
            final int count=export?output.length():changed,missed=skipped;runOnUiThread(()->{if(isDestroyed())return;importing=false;if(!export)videos=next;render();notice((export?"Exportované odkazy: ":"Doplněné položky: ")+count+" • přeskočeno: "+missed);});
        }catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;importing=false;notice("Výměna selhala. Nepoužívej neúplný export.");});}});}
    private void showCalendar(){ArrayList<String> dates=new ArrayList<>();for(Video v:videos)dates.add(v.date);Map<String,Integer> counts=ArchiveRules.days(dates);if(counts.isEmpty()){notice("Zatím žádná data záznamů.");return;}calendarMonth(java.time.YearMonth.from(LocalDate.parse(counts.keySet().iterator().next())),counts);}
    private void calendarMonth(java.time.YearMonth month,Map<String,Integer> counts){
        LinearLayout panel=column();panel.setPadding(dp(6),dp(4),dp(6),dp(4));AlertDialog dialog=dialogBuilder().setTitle(month.format(java.time.format.DateTimeFormatter.ofPattern("LLLL yyyy",new Locale("cs","CZ")))).setView(panel).setNegativeButton("Zavřít",null).create();
        pair(panel,btn("‹ Měsíc",()->{dialog.dismiss();calendarMonth(month.minusMonths(1),counts);}),btn("Měsíc ›",()->{dialog.dismiss();calendarMonth(month.plusMonths(1),counts);}));
        LinearLayout labels=new LinearLayout(this);for(String label:new String[]{"Po","Út","St","Čt","Pá","So","Ne"}){TextView t=text(label,11,muted);t.setGravity(android.view.Gravity.CENTER);labels.addView(t,new LinearLayout.LayoutParams(0,dp(26),1));}panel.addView(labels);
        int offset=month.atDay(1).getDayOfWeek().getValue()-1;int cells=((offset+month.lengthOfMonth()+6)/7)*7;
        for(int i=0;i<cells;i+=7){LinearLayout row=new LinearLayout(this);for(int j=0;j<7;j++){int day=i+j-offset+1;boolean in=day>=1&&day<=month.lengthOfMonth();String key=in?month.atDay(day).toString():"";int n=counts.getOrDefault(key,0);TextView t=text(in?String.valueOf(day)+(n>0?"\n"+n+"×":""):"",12,n>0?primaryInk:muted);t.setGravity(android.view.Gravity.CENTER);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(44),1);lp.setMargins(dp(1),dp(1),dp(1),dp(1));row.addView(t,lp);if(n>0){t.setBackground(shape(accent,6));t.setContentDescription(key+", "+n+" videí");t.setOnClickListener(v->{dialog.dismiss();switchTab(0);album="";filter.setSelection(0);search.setText(key);page=1;render();});}}panel.addView(row);}
        TextView legend=text("Barevné dny obsahují videa. Klepnutím zobrazíš záznamy.",12,muted);legend.setPadding(dp(6),dp(8),dp(6),0);panel.addView(legend);dialog.show();styleDialog(dialog);
    }
    private void showQr(String link){dialogBuilder().setTitle("Zobrazit soukromý odkaz jako QR?").setMessage("Kdokoli s QR kódem může odkaz použít. Kód se vytváří místně.").setNegativeButton("Storno",null).setPositiveButton("Zobrazit",(d,w)->{try{com.google.zxing.common.BitMatrix m=new com.google.zxing.qrcode.QRCodeWriter().encode(link,com.google.zxing.BarcodeFormat.QR_CODE,512,512);android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(512,512,android.graphics.Bitmap.Config.ARGB_8888);int[] px=new int[512*512];for(int y=0;y<512;y++)for(int x=0;x<512;x++)px[y*512+x]=m.get(x,y)?Color.BLACK:Color.WHITE;b.setPixels(px,0,512,0,0,512,512);ImageView view=new ImageView(this);view.setAdjustViewBounds(true);view.setImageBitmap(b);view.setContentDescription("QR kód odkazu");dialogBuilder().setTitle("QR odkaz").setView(view).setNegativeButton("Zavřít",null).setPositiveButton("Kopírovat",(a,z)->copyLinks(link)).show();}catch(Exception e){notice("QR kód nelze vytvořit.");}}).show();}
    private void convertVideo(Video v){if(importing||storageFault||updateBusy)return;dialogBuilder().setTitle("Vytvořit kompatibilní kopii?").setMessage("Převede video na MP4 H.264 / AAC podle možností telefonu. Originál se nemění. Převod může trvat a spotřebovat místo; výsledek si ulož přes nabídku sdílení. HDR a 4K nemusí fungovat.").setNegativeButton("Storno",null).setPositiveButton("Převést",(d,w)->{if(importing||updateBusy||storageFault)return;try{compatibility.start(this,Uri.parse(v.localUri));}catch(Exception e){notice("Převod nelze spustit.");}}).show();}
    private void pickCameraFile(){if(importing||storageFault||updateBusy)return;try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),CAMERA_PICK);}catch(Exception e){notice("Kamera není dostupná v systémovém výběru.");}}
    private void archiveOne(Video v){if(importing||storageFault||updateBusy)return;archiveSources.clear();archiveSources.add(Uri.parse(v.localUri));chooseArchiveTree();}
    private void archiveSelected(){if(importing||storageFault||updateBusy)return;archiveSources.clear();for(Video v:videos)if(selected.contains(v.id)&&!v.localUri.isEmpty())archiveSources.add(Uri.parse(v.localUri));if(archiveSources.isEmpty()){notice("Vyber místní videa.");return;}chooseArchiveTree();}
    private void archiveFile(Video v){if(importing||storageFault||updateBusy)return;dialogBuilder().setTitle("Uložit novou kopii originálu?").setMessage("Vyber cílovou aplikaci nebo úložiště v dialogu Androidu. Kopie bude ověřena čtením přes poskytovatele, pokud to dovolí. Tím není potvrzeno dokončení cloudové synchronizace. Originál se nemění.").setNegativeButton("Storno",null).setPositiveButton("Vybrat umístění",(d,w)->{if(importing||storageFault||updateBusy)return;archiveSources.clear();archiveSources.add(Uri.parse(v.localUri));try{String mime=VideoSource.mime(this,Uri.parse(v.localUri));String name=ArchiveRules.safeName(v.name);if(!name.toLowerCase(Locale.ROOT).matches(".*\\.(mp4|mov|m4v)$"))name+=mime.equals("video/quicktime")?".mov":".mp4";startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"CameraKit-"+UUID.randomUUID().toString().substring(0,8)+"-"+name),ARCHIVE_FILE);}catch(Exception e){archiveSources.clear();notice("Systémové uložení není dostupné.");}}).show();}
    private void copyArchiveFile(Uri dest){if(importing||storageFault||updateBusy||archiveSources.size()!=1)return;Uri source=archiveSources.remove(0);importing=true;notice("Kopíruji a ověřuji originál…");archiveWorker.execute(()->{boolean success=false;try{ArchiveCopy.copyTo(this,source,dest);success=true;}catch(Exception ignored){}final boolean verified=success;runOnUiThread(()->{if(isDestroyed())return;importing=false;notice(verified?"Kopie ověřena SHA-256 při čtení od poskytovatele. Cloudové doručení ověř v cílové aplikaci.":"Kopii se nepodařilo ověřit. Nepovažuj ji za zálohu.");render();});});}
    private void chooseArchiveTree(){dialogBuilder().setTitle("Cílová složka pro kopie").setMessage("Vyber jinou složku telefonu, USB nebo poskytovatele úložiště, pokud jej Android nabízí. Vzniknou nové soubory; zdroj se nemění. Kopie se po zápisu znovu přečtou a ověří SHA-256. Cloudové doručení tím není potvrzeno.").setNegativeButton("Storno",(d,w)->archiveSources.clear()).setPositiveButton("Vybrat složku",(d,w)->{try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION),ARCHIVE_TREE);}catch(Exception e){archiveSources.clear();notice("Výběr složky není dostupný.");}}).show();}
    private void copyArchive(Uri tree){if(importing||storageFault||updateBusy||archiveSources.isEmpty())return;ArrayList<Uri> sources=new ArrayList<>(archiveSources);archiveSources.clear();importing=true;notice("Kopíruji a ověřuji. Nech Pocket otevřený.");archiveWorker.execute(()->{int ok=0,fail=0;for(Uri source:sources){if(Thread.currentThread().isInterrupted())break;try{ArchiveCopy.copy(this,source,tree);ok++;}catch(Exception e){fail++;}}final int verified=ok,failed=fail;runOnUiThread(()->{if(isDestroyed())return;importing=false;notice("Ověřeno: "+verified+" / "+sources.size()+". Neověřeno: "+(sources.size()-verified)+". Originály nebyly smazány. Neověřené kopie nepoužívej.");render();});});}
    private void notice(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putString("relinkId",relinkId);out.putString("album",album);ArrayList<String> src=new ArrayList<>();for(Uri u:archiveSources)src.add(u.toString());out.putStringArrayList("archiveSources",src);}
    private void backupMenu(){
        if(importing||storageFault){notice("Katalog není připraven.");return;}
        dialogBuilder().setTitle("Přenosná záloha videotéky").setMessage("Záloha obsahuje názvy, data, oblíbené, odkazy a stav nejasných pokusů o YouTube upload, nikoli videa ani oprávnění k souborům. Odkazy může otevřít každý, kdo je získá. Uchovej JSON soukromě. Při obnově se existující položky nepřepisují.")
            .setNeutralButton("Storno",null).setPositiveButton("Exportovat",(d,w)->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"CameraKit-Pocket-zaloha-"+LocalDate.now()+".json");try{startActivityForResult(i,BACKUP_OUT);}catch(Exception e){notice("Výběr souboru není dostupný.");}})
            .setNegativeButton("Obnovit",(d,w)->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,BACKUP_IN);}catch(Exception e){notice("Výběr souboru není dostupný.");}}).show();
    }
    private void writeBackup(Uri uri){
        if(importing||storageFault)return;
        try{JSONArray arr=new JSONArray();for(Video v:videos){JSONObject o=v.json();o.remove("localUri");o.remove("localEdit");o.remove("metadataEdit");o.put("detached",v.detached||!v.localUri.isEmpty());o.put("youtubeReview",needsReview(v));arr.put(o);}
            JSONArray fav=new JSONArray();for(Video v:videos)if(favorites.contains(v.id))fav.put(v.id);
            byte[] data=new JSONObject().put("format","CameraKitPocketBackup").put("version",1).put("videos",arr).put("favorites",fav).toString().getBytes(StandardCharsets.UTF_8);if(data.length>LIMIT)throw new IOException();
            try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException();out.write(data);out.flush();}notice("Záloha vytvořena. Uchovej ji soukromě.");
        }catch(Exception e){notice("Export selhal. Nepoužívej neúplný soubor.");}
    }
    private void readBackup(Uri uri){
        if(importing||storageFault)return;
        try{JSONObject root=new JSONObject(new String(readBounded(getContentResolver().openInputStream(uri)),StandardCharsets.UTF_8));if(!"CameraKitPocketBackup".equals(root.optString("format"))||root.getInt("version")!=1)throw new IOException();
            JSONArray a=root.getJSONArray("videos"),fav=root.getJSONArray("favorites");if(a.length()>5000||fav.length()>5000)throw new IOException();
            ArrayList<Video> next=new ArrayList<>(videos);Set<String> ids=new HashSet<>();for(Video v:videos)ids.add(v.id);Set<String> backupIds=new HashSet<>();int added=0;
            for(int j=0;j<a.length();j++){JSONObject o=a.getJSONObject(j);o.remove("localUri");o.remove("localEdit");o.remove("metadataEdit");Video v=new Video(o,true);v.localEdit=true;v.metadataEdit=true;if(!backupIds.add(v.id))throw new IOException();if(ids.add(v.id)){next.add(v);added++;}else if(v.youtubeReview){for(int k=0;k<next.size();k++){Video old=next.get(k);if(old.id.equals(v.id)&&!old.youtubeReview){Video copy=new Video(old.json(),true);copy.youtubeReview=true;next.set(k,copy);break;}}}}
            if(next.size()>5000)throw new IOException();Set<String> newFav=new HashSet<>(favorites);for(int j=0;j<fav.length();j++){String id=fav.getString(j);if(!backupIds.contains(id))throw new IOException();newFav.add(id);}
            next.sort((x,y)->y.date.compareTo(x.date));final int count=added;
            dialogBuilder().setTitle("Obnovit zálohu?").setMessage("Přidá se "+count+" nových položek. Stávající názvy a odkazy zůstanou beze změny. Oblíbené a upozornění na nejasný upload se sloučí. Originály bude případně nutné znovu vybrat.").setNegativeButton("Storno",null).setPositiveButton("Obnovit",(d,w)->{if(importing||storageFault)return;try{persist(next);videos=next;favorites.addAll(newFav);boolean ok=getPreferences(0).edit().putStringSet("favorites",new HashSet<>(favorites)).commit();render();notice(ok?"Záloha obnovena.":"Katalog obnoven, oblíbené se nepodařilo uložit.");}catch(Exception e){notice("Obnova selhala. Původní katalog zůstal zachován.");}}).show();
        }catch(Exception e){notice("Zálohu nelze načíst. Původní katalog zůstal zachován.");}
    }
    private void pickRelink(Video v){if(importing||storageFault)return;relinkId=v.id;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(i,RELINK);}catch(Exception e){notice("Výběr souboru není dostupný.");}}
    private void relink(Uri uri){
        if(importing||storageFault||!"content".equals(uri.getScheme()))return;
        Video target=null;for(Video v:videos){if(v.localUri.equals(uri.toString())&&!v.id.equals(relinkId)){notice("Soubor již je připojen k jinému videu.");return;}if(v.id.equals(relinkId)&&(v.detached||!v.localUri.isEmpty()))target=v;}
        if(target==null)return;final Video v=target;
        dialogBuilder().setTitle("Připojit originál?").setMessage("Ověř, že vybraný soubor skutečně odpovídá položce: "+v.name+". Pocket zatím neověřuje shodu obsahu. Odkazy a název se nezmění.").setNegativeButton("Storno",null).setPositiveButton("Připojit",(d,w)->{if(importing||storageFault||!videos.contains(v))return;String old=v.localUri;boolean detached=v.detached;boolean acquired=false;boolean prior=false;try{
            VideoSource.mime(this,uri);try(android.os.ParcelFileDescriptor fd=getContentResolver().openFileDescriptor(uri,"r")){if(fd==null)throw new IOException();}
            for(android.content.UriPermission permission:getContentResolver().getPersistedUriPermissions())if(permission.isReadPermission()&&permission.getUri().equals(uri))prior=true;
            getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);acquired=!prior;v.localUri=uri.toString();v.detached=false;persist(videos);
        }catch(Exception e){v.localUri=old;v.detached=detached;if(acquired)releaseUri(uri);notice("Soubor se nepodařilo připojit. Původní záznam zůstal zachován.");return;}
        if(!old.isEmpty()&&!old.equals(v.localUri))releaseIfUnused(old);unavailable.remove(v.id);thumbCache.remove(old);thumbCache.remove(v.localUri);thumbFailed.remove(old);thumbFailed.remove(v.localUri);render();notice("Originál připojen.");}).show();
    }
    private void reviewUpload(Video v){
        if(importing||storageFault||pendingUploadOutcome()||!videos.contains(v)||!needsReview(v))return;
        dialogBuilder().setTitle("Ověř předchozí pokus v YouTube Studio")
            .setMessage(v.yt.isEmpty()?"Předchozí pokus mohl vytvořit video. Pokud existuje, nejdřív ulož jeho odkaz v Údajích videa. Další pokus povol jen po ověření, že video nevzniklo.":"Ověř, že uložený odkaz skutečně odpovídá výsledku předchozího pokusu. Potvrzením odstraníš pouze upozornění v Pocketu.")
            .setNeutralButton("Studio",(d,w)->open("https://studio.youtube.com/"))
            .setNegativeButton("Storno",null).setPositiveButton(v.yt.isEmpty()?"Ověřeno – video neexistuje":"Ověřeno – odkaz odpovídá",(d,w)->{if(importing||storageFault||!videos.contains(v))return;boolean old=v.youtubeReview;v.youtubeReview=false;try{persist(videos);}catch(Exception e){v.youtubeReview=old;notice("Stav se nepodařilo uložit.");return;}ResumeStore.clear(this,v.id);if(!getPreferences(0).edit().remove(uploadMarker(v)).commit())notice("Stav se nepodařilo uložit.");render();}).show();
    }
    private void clearBatch(){batchQueue.clear();batchToken="";}
    private void confirmBatch(){if(importing||storageFault||updateBusy||authorizing||UploadService.busy()||pendingUploadOutcome())return;ArrayList<Video> list=new ArrayList<>();for(Video v:videos)if(selected.contains(v.id)&&!v.localUri.isEmpty()&&v.yt.isEmpty()&&!needsReview(v))list.add(v);if(list.isEmpty()){notice("Vyber místní videa bez YouTube odkazu a bez nejasného pokusu.");return;}
        String blocked=new UploadGuard(this).blocked();if(!blocked.isEmpty()){notice(blocked);return;}LinearLayout form=column();form.setPadding(dp(18),0,dp(18),0);RadioGroup kids=new RadioGroup(this);RadioButton yes=new RadioButton(this),no=new RadioButton(this);yes.setId(View.generateViewId());no.setId(View.generateViewId());yes.setText("Všechna jsou určena pro děti");no.setText("Žádné není určeno pro děti");kids.addView(yes);kids.addView(no);form.addView(kids);
        AlertDialog dialog=dialogBuilder().setTitle("Schválit dávku "+list.size()+" neveřejných videí?").setMessage("Nahrávat se budou jen vybraná videa bez existujícího odkazu. Jedna společná volba pro děti musí být pravdivá pro celou dávku; jinak ji rozděl. Po potvrzení Google účtu nebudou další jednotlivé dotazy. Další video se spustí jen při otevřeném Pocketu po potvrzeném úspěchu předchozího. Chyba, odchod z aplikace nebo Zastavit zruší čekající frontu; aktivní přenos při odchodu může pokračovat.").setView(form).setNegativeButton("Storno",null).setPositiveButton("Přihlásit",null).create();dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(y->{if(importing||authorizing||storageFault)return;if(kids.getCheckedRadioButtonId()==-1){notice("Vyber pravdivou volbu pro celou dávku.");return;}for(Video v:list)if(!BatchRules.validTitle(v.name)){notice("Názvy všech videí musí mít 1–100 znaků, bez špičatých závorek.");return;}dialog.dismiss();authorizingBatch=list;authorizingKids=kids.getCheckedRadioButtonId()==yes.getId();beginAuthorization();}));dialog.show();styleDialog(dialog);
    }
    private void startNextBatch(){if(!activityVisible||batchQueue.isEmpty()||batchToken.isEmpty()||isDestroyed()||isFinishing()){clearBatch();return;}if(importing||storageFault||updateBusy||UploadService.busy()||pendingUploadOutcome()){clearBatch();return;}Video v=batchQueue.removeFirst();if(!videos.contains(v)||!v.yt.isEmpty()||needsReview(v)){clearBatch();notice("Fronta zastavena: položka se změnila.");return;}startYouTube(v,v.name.trim(),batchKids,batchToken,false);}
    private void confirmYouTube(Video v){
        if(importing||storageFault||authorizing||UploadService.busy()||!v.yt.isEmpty())return;
        if(pendingUploadOutcome()){notice("Nejprve vyřeš výsledek předchozího přenosu.");return;}
        if(needsReview(v)){reviewUpload(v);return;}
        String blocked=new UploadGuard(this).blocked();if(!blocked.isEmpty()){notice(blocked);return;}
        LinearLayout form=column();form.setPadding(dp(18),0,dp(18),0);EditText title=new EditText(this);title.setSingleLine();title.setText(v.name);title.setHint("Název na YouTube");form.addView(title);
        RadioGroup kids=new RadioGroup(this);RadioButton yes=new RadioButton(this),no=new RadioButton(this);yes.setId(View.generateViewId());no.setId(View.generateViewId());yes.setText("Ano, video je určeno pro děti");no.setText("Ne, video není určeno pro děti");kids.addView(yes);kids.addView(no);form.addView(kids);
        AlertDialog dialog=dialogBuilder().setTitle("Nahrát neveřejné video?").setMessage("Video bude odesláno na zvolený YouTube účet. Kdokoli s odkazem jej může sledovat a sdílet. Přenos může pokračovat při zhasnutém displeji. Použij nastavené podmínky přenosu. Při jejich porušení se přenos zastaví; před opakováním ověř Studio. Během přenosu je katalog uzamčen pro úpravy. Originál se nezmění.").setView(form).setNegativeButton("Storno",null).setPositiveButton("Přihlásit a pokračovat",null).create();
        dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(y->{if(importing||storageFault||authorizing)return;String t=title.getText().toString().trim();if(t.isEmpty()||t.codePointCount(0,t.length())>100||t.contains("<")||t.contains(">")){title.setError("Název musí mít 1–100 znaků, bez < a >");return;}if(kids.getCheckedRadioButtonId()==-1){notice("Vyber, zda je video určeno pro děti.");return;}dialog.dismiss();authorizingBatch=null;authorizingResume=false;authorizingVideo=v;authorizingTitle=t;authorizingKids=kids.getCheckedRadioButtonId()==yes.getId();beginAuthorization();}));dialog.show();styleDialog(dialog);
    }
    private void resumeYouTube(Video v){if(importing||storageFault||authorizing||UploadService.busy()||pendingUploadOutcome()||!v.yt.isEmpty()||!ResumeStore.exists(this,v.id))return;String blocked=new UploadGuard(this).blocked();if(!blocked.isEmpty()){notice(blocked);return;}dialogBuilder().setTitle("Pokračovat v původním přenosu?").setMessage("Použij stejný Google účet a kanál jako minule. Pocket ověří obsah zdroje, zeptá se YouTube na přijaté bajty a použije pouze původní relaci. Pokud vypršela, nový upload se nespustí. Název a volba pro děti zůstávají z původního přenosu.").setNegativeButton("Storno",null).setPositiveButton("Přihlásit a pokračovat",(d,w)->{if(importing||authorizing)return;authorizingBatch=null;authorizingResume=true;authorizingVideo=v;authorizingTitle="Resume";authorizingKids=false;beginAuthorization();}).show();}
    private void beginAuthorization(){
        authorizing=true;importing=true;
        try{com.google.android.gms.auth.api.identity.AuthorizationRequest req=com.google.android.gms.auth.api.identity.AuthorizationRequest.builder().setRequestedScopes(Collections.singletonList(new com.google.android.gms.common.api.Scope(YouTubeUpload.SCOPE))).build();
            com.google.android.gms.auth.api.identity.Identity.getAuthorizationClient(this).authorize(req).addOnSuccessListener(this,r->{if(isDestroyed()||!authorizing)return;try{if(r.hasResolution()){android.app.PendingIntent pending=r.getPendingIntent();if(pending==null)throw new IOException();startIntentSenderForResult(pending.getIntentSender(),YT_AUTH,null,0,0,0);}else authorized(r);}catch(Exception e){endAuthorization("Nelze otevřít Google přihlášení.");}}).addOnFailureListener(this,e->endAuthorization("Google autorizace selhala. Zkontroluj Android OAuth a podpis APK."));
        }catch(Exception e){endAuthorization("Google Play Services nejsou dostupné.");}
    }
    private void endAuthorization(String message){authorizing=false;importing=false;authorizingVideo=null;authorizingTitle=null;authorizingBatch=null;clearBatch();if(!isDestroyed()){render();notice(message);}}
    private void authorized(com.google.android.gms.auth.api.identity.AuthorizationResult r){
        if(!authorizing||isDestroyed())return;String token=r.getAccessToken();if(authorizingBatch!=null){ArrayList<Video> list=authorizingBatch;boolean kids=authorizingKids;authorizingBatch=null;authorizing=false;if(token==null||token.isEmpty()||r.getGrantedScopes()==null||!r.getGrantedScopes().contains(YouTubeUpload.SCOPE)){endAuthorization("Oprávnění k YouTube nebylo uděleno.");return;}dialogBuilder().setTitle("Spustit schválenou dávku?").setMessage("Ověř správný Google účet a kanál. Nahraje se až "+list.size()+" vybraných videí jako neveřejná, po jednom. Jakákoli chyba zastaví frontu.").setNegativeButton("Storno",(d,w)->endAuthorization("Dávka zrušena.")).setOnCancelListener(d->endAuthorization("Dávka zrušena.")).setPositiveButton("Spustit dávku",(d,w)->{importing=false;clearBatch();batchQueue.addAll(list);batchKids=kids;batchToken=token;startNextBatch();}).show();return;}Video v=authorizingVideo;String title=authorizingTitle;boolean kids=authorizingKids,resume=authorizingResume;
        if(token==null||token.isEmpty()||v==null||r.getGrantedScopes()==null||!r.getGrantedScopes().contains(YouTubeUpload.SCOPE)){endAuthorization("Oprávnění k YouTube nebylo uděleno.");return;}
        authorizing=false;authorizingVideo=null;authorizingTitle=null;
        dialogBuilder().setTitle(resume?"Potvrdit pokračování?":"Potvrdit odeslání?").setMessage(resume?"Použít původní relaci se stejným Google účtem? Nové video se automaticky nezakládá.":"Nahrát „"+title+"“ jako neveřejné video na autorizovaný účet Google? Zkontroluj, že jde o tvůj správný kanál.")
            .setNegativeButton("Storno",(d,w)->endAuthorization("Odeslání zrušeno."))
            .setOnCancelListener(d->endAuthorization("Odeslání zrušeno."))
            .setPositiveButton(resume?"Pokračovat":"Nahrát",(d,w)->startYouTube(v,title,kids,token,resume)).show();
    }
    private boolean pendingUploadOutcome(){return !getSharedPreferences(UploadService.STORE,0).getString("id","").isEmpty();}
    private void startYouTube(Video v,String title,boolean kids,String token,boolean resume){
        if(isDestroyed()||storageFault||UploadService.busy()||pendingUploadOutcome()||(!resume&&needsReview(v))||ResumeStore.exists(this,v.id)!=resume||!videos.contains(v)||!v.yt.isEmpty()){endAuthorization("Přenos nelze spustit.");return;}
        String blocked=new UploadGuard(this).blocked();if(!blocked.isEmpty()){endAuthorization(blocked);return;}
        try{
            if(!getPreferences(0).edit().putBoolean(uploadMarker(v),true).commit())throw new IOException();
            v.youtubeReview=true;persist(videos);
            if(!UploadService.launch(this,v.id,v.localUri,title,kids,token,resume))throw new IOException();
            trackingUpload=true;importing=true;switchTab(1);syncUpload();
        }catch(Exception e){endAuthorization("Přenos nelze bezpečně spustit. Před opakováním zkontroluj YouTube Studio.");}
    }
    private void syncUpload(){
        if(youtubeStatus==null||isDestroyed())return;
        if(UploadService.busy()){trackingUpload=true;importing=true;youtubeStatus.setText("Nahrávání na YouTube • "+UploadService.progress()+" % • neveřejné");return;}
        if(trackingUpload){trackingUpload=false;importing=false;lastUploadStatus="Přenos skončil. Pokud chybí odkaz, ověř stav v YouTube Studio.";render();}
        if(importing||storageFault)return;
        android.content.SharedPreferences outcome=getSharedPreferences(UploadService.STORE,0);
        String id=outcome.getString("id","");if(id.isEmpty()){youtubeStatus.setText(lastUploadStatus);return;}
        String link=outcome.getString("link","");boolean accepted=outcome.getBoolean("accepted",false);boolean continueBatch=false;Video found=null;for(Video v:videos)if(v.id.equals(id)){found=v;break;}
        if(found!=null&&accepted&&UploadOutcome.mayApply(id,found.id,found.yt,link)){
            String prev=found.yt;boolean prevEdit=found.metadataEdit,prevReview=found.youtubeReview;
            found.yt=link;found.metadataEdit=true;found.youtubeReview=false;
            try{persist(videos);}catch(Exception e){found.yt=prev;found.metadataEdit=prevEdit;found.youtubeReview=prevReview;youtubeStatus.setText("Video přijato, zápis katalogu selhal. Ověř Studio.");return;}
            if(!getPreferences(0).edit().remove(uploadMarker(found)).commit()){youtubeStatus.setText("Odkaz uložen; stav vyžaduje kontrolu.");return;}
            continueBatch=BatchRules.next(true,outcome.getBoolean("cancelled",false),activityVisible,!batchQueue.isEmpty());lastUploadStatus="Video přijato, odkaz uložen. Zpracování může ještě trvat.";youtubeStatus.setText(lastUploadStatus);
        }else{
            lastUploadStatus="Přenos nepotvrzen. Před opakováním zkontroluj YouTube Studio.";youtubeStatus.setText(lastUploadStatus);
        }
        if(!outcome.edit().clear().commit())return;
        render();if(continueBatch)startNextBatch();else clearBatch();
    }
    @Override protected void onResume(){super.onResume();activityVisible=true;uploadUi.removeCallbacks(uploadTick);uploadUi.post(uploadTick);}
    @Override protected void onStop(){activityVisible=false;clearBatch();uploadUi.removeCallbacks(uploadTick);super.onStop();}
    @Override protected void onDestroy(){uploadUi.removeCallbacks(uploadTick);thumbs.shutdownNow();thumbCache.evictAll();worker.shutdown();archiveWorker.shutdownNow();compatibility.cancel();updateClosed=true;updateWorker.shutdownNow();super.onDestroy();}
}
