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

// Native, offline prototype. No WebView, INTERNET permission or OAuth credentials.
public class MainActivity extends Activity {
    private static final int PICK=20, PICK_VIDEO=21, LIMIT=5*1024*1024, PAGE=50;
    private final int bg=0xff15121d, card=0xff211c2c, ink=0xfff2ecff, muted=0xffb5aac9, accent=0xffbda4ff;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private ArrayList<Video> videos=new ArrayList<>();
    private final Set<String> favorites=new HashSet<>();
    private LinearLayout results;
    private TextView summary;
    private EditText search;
    private Spinner filter;
    private int page=1;
    private static final int MAX_BATCH=50;
    private final Set<String> selected=new LinkedHashSet<>();
    private static final String PENDING="pendingTransfer";
    private TextView pendingStatus;
    private AtomicFile storage;
    private boolean importing=false,storageFault=false;
    private static final class Video {
        String id,name,activity,date,duration,size,yt,original,expiry,localUri="";
        boolean localEdit=false, metadataEdit=false;
        Video() {}
        Video(JSONObject o,boolean local) throws JSONException {
            id=o.getString("id"); if(!id.matches("[0-9a-f]{32}"))throw new JSONException("Neplatné ID");
            name=bounded(o,"name",500); activity=bounded(o,"activity",300);date=bounded(o,"date",10);
            duration=bounded(o,"duration",32);size=bounded(o,"size",40);expiry=bounded(o,"expiry",10);
            LocalDate.parse(date); if(!expiry.isEmpty())LocalDate.parse(expiry);
            yt=verified(bounded(o,"youtube",4096),true); original=verified(bounded(o,"original",4096),false);
            if(local){localUri=bounded(o,"localUri",4096);localEdit=o.optBoolean("localEdit",false);metadataEdit=o.optBoolean("metadataEdit",false);if(!localUri.isEmpty()&&!"content".equals(Uri.parse(localUri).getScheme()))throw new JSONException("Neplatný lokální soubor");}
            if(yt.isEmpty()&&original.isEmpty()&&localUri.isEmpty())throw new JSONException("Chybí podporovaný odkaz");
        }
        JSONObject json() throws JSONException {return new JSONObject().put("id",id).put("name",name).put("activity",activity).put("date",date).put("duration",duration).put("size",size).put("youtube",yt).put("original",original).put("expiry",expiry).put("localUri",localUri).put("localEdit",localEdit).put("metadataEdit",metadataEdit);
        }
        boolean originalReady(){return !original.isEmpty()&&(expiry.isEmpty()||!LocalDate.parse(expiry).isBefore(LocalDate.now()));}
        String share(){return name+(yt.isEmpty()?"":"\nSledovat: "+yt)+(originalReady()?"\nOriginál: "+original:"");}
    }
    private static String bounded(JSONObject o,String k,int n)throws JSONException{String s=o.optString(k,"");if(s.length()>n)throw new JSONException("Příliš dlouhé pole "+k);return s;}
    private static String verified(String text,boolean yt)throws JSONException{
        if(text.isEmpty())return "";
        try{
            java.net.URI u=new java.net.URI(text);String host=u.getHost();String path=u.getPath();
            if(!"https".equals(u.getScheme())||host==null||u.getUserInfo()!=null||u.getPort()!=-1||path==null)throw new Exception();
            host=host.toLowerCase(Locale.ROOT);
            boolean ok=yt?(host.equals("youtu.be")||host.equals("youtube.com")||host.equals("www.youtube.com")):
                ((host.equals("swisstransfer.com")||host.equals("www.swisstransfer.com"))&&path.startsWith("/d/")&&path.length()>3)||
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
    private Button btn(String s,Runnable run){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(accent);b.setOnClickListener(v->run.run());return b;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private GradientDrawable rounded(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(16));return d;}
    @Override public void onCreate(Bundle b){super.onCreate(b);storage=new AtomicFile(new File(getFilesDir(),"pocket.json"));favorites.addAll(getPreferences(0).getStringSet("favorites",Collections.emptySet()));
        LinearLayout root=column();root.setBackgroundColor(bg);root.setPadding(dp(16),dp(16),dp(16),dp(8));
        root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(16)+i.getSystemWindowInsetLeft(),dp(12)+i.getSystemWindowInsetTop(),dp(16)+i.getSystemWindowInsetRight(),dp(8)+i.getSystemWindowInsetBottom());return i;});
        root.addView(text("CameraKit Pocket",26,ink));root.addView(text("Lokální videotéka  /  0.3 dev",13,muted));
        root.addView(btn("+ Přidat video z telefonu",()->pickVideo()));
        root.addView(btn("Vložit odkaz SwissTransfer",()->manualLink()));
        LinearLayout actions=new LinearLayout(this); actions.addView(btn("Odeslat výběr",()->sendSelected()),new LinearLayout.LayoutParams(0,-2,1));actions.addView(btn("Zrušit výběr",()->{selected.clear();render();}),new LinearLayout.LayoutParams(0,-2,1));root.addView(actions);
        pendingStatus=text("",12,muted);root.addView(pendingStatus);pendingStatus.setOnClickListener(v->{if(pendingIds().isEmpty())return;new AlertDialog.Builder(this).setTitle("Zapomenout rozpracovaný výběr?").setMessage("Přenos ve SwissTransferu se tím nezruší a uložené odkazy zůstanou.").setNegativeButton("Storno",null).setPositiveButton("Zapomenout",(d,w)->{if(!getPreferences(0).edit().remove(PENDING).commit())notice("Změnu se nepodařilo uložit.");render();}).show();});
        root.addView(btn("Importovat CameraKit JSON",()->{if(importing||storageFault){notice("Katalog není připraven k zápisu.");return;}Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,PICK);}catch(Exception e){notice("Výběr souboru není dostupný.");}}));
        search=new EditText(this);search.setSingleLine();search.setTextColor(ink);search.setHintTextColor(muted);search.setHint("Hledat video, datum, aktivitu…");root.addView(search);
        filter=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"Všechna videa","Oblíbené","YouTube","Originály","Bez originálu","Vypršelé odkazy","Místní videa"});adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);filter.setAdapter(adapter);root.addView(filter);summary=text("",13,muted);root.addView(summary);
        ScrollView scroll=new ScrollView(this);results=column();scroll.addView(results);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){} public void onTextChanged(CharSequence s,int st,int before,int count){page=1;render();}public void afterTextChanged(Editable e){}});
        filter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){page=1;render();}public void onNothingSelected(AdapterView<?> p){}});
        try{videos=parse(readBounded(storage.openRead()),true);}catch(FileNotFoundException e){}catch(Exception e){storageFault=true;notice("Katalog nelze otevřít. Změny jsou zablokovány, aby se nepřepsala původní data.");}render();handleIncoming(getIntent());
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==PICK_VIDEO&&result==RESULT_OK&&data!=null){addLocal(data);return;}if(request!=PICK||result!=RESULT_OK||data==null||data.getData()==null||importing||storageFault)return;Uri uri=data.getData();
        new AlertDialog.Builder(this).setTitle("Sloučit videotéku?").setMessage("Nový export doplní katalog. Mobilní videa a ručně přiřazené odkazy zůstanou zachované. Žádné video se neposílá na internet.").setNegativeButton("Storno",null).setPositiveButton("Importovat",(d,w)->{
            importing=true;worker.execute(()->{try{byte[] bytes=readBounded(getContentResolver().openInputStream(uri));ArrayList<Video> incoming=parse(bytes,false);ArrayList<Video> next=merge(videos,incoming);persist(next);runOnUiThread(()->{if(isDestroyed())return;videos=next;page=1;importing=false;render();notice("Videotéka importována.");});}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;importing=false;notice("Import selhal. Původní videotéka zůstala zachována.");});}});
        }).show();
    }
    private static String fold(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT);}
    private void render(){if(results==null)return;results.removeAllViews();if(pendingStatus!=null){int count=pendingIds().size();pendingStatus.setText(count==0?"Žádný rozpracovaný přenos":"Rozpracovaný přenos: "+count+" videí • čeká na přiřazení odkazu");}ArrayList<Video> shown=new ArrayList<>();String q=fold(search.getText().toString()).trim();int f=filter.getSelectedItemPosition();for(Video v:videos){if(!fold(v.name+" "+v.activity+" "+v.date).contains(q))continue;if(f==1&&!favorites.contains(v.id)||f==2&&v.yt.isEmpty()||f==3&&!v.originalReady()||f==4&&v.originalReady()||f==5&&(v.original.isEmpty()||v.originalReady())||f==6&&v.localUri.isEmpty())continue;shown.add(v);}summary.setText(shown.size()+" / "+videos.size()+" videí  •  vybráno "+selected.size());if(shown.isEmpty())results.addView(text("Žádná odpovídající videa. Přidej video z telefonu nebo importuj export.",15,muted));
        for(int i=0;i<Math.min(shown.size(),page*PAGE);i++){Video v=shown.get(i);LinearLayout c=column();c.setBackground(rounded(card));c.setPadding(dp(14),dp(12),dp(14),dp(8));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(8),0,dp(6));results.addView(c,lp);c.addView(text(v.name,18,ink));c.addView(text(v.date+"  •  "+v.activity+"  •  "+v.duration+"  •  "+v.size,13,muted));if(!v.localUri.isEmpty()){c.addView(text("Místní video • datum importu nebo DJI názvu",12,muted));CheckBox check=new CheckBox(this);check.setText("Vybrat do přenosu");check.setTextColor(ink);check.setChecked(selected.contains(v.id));check.setOnCheckedChangeListener((button,checked)->{if(checked&&selected.size()>=MAX_BATCH){check.setChecked(false);notice("Maximálně 50 videí v dávce.");return;}if(checked)selected.add(v.id);else selected.remove(v.id);summary.setText(shown.size()+" / "+videos.size()+" videí  •  vybráno "+selected.size());});c.addView(check);c.addView(btn("Odeslat originál přes SwissTransfer",()->sendFile(v)));c.addView(btn("Přehrát místní video",()->playLocal(v)));}
        c.addView(btn("Přiřadit / upravit SwissTransfer odkaz",()->linkDialog(v,"")));
        if(!v.localUri.isEmpty())c.addView(btn("Upravit název, aktivitu a YouTube",()->editLocal(v)));
        c.addView(btn(favorites.contains(v.id)?"★ Oblíbené":"☆ Přidat mezi oblíbené",()->{if(!favorites.add(v.id))favorites.remove(v.id);getPreferences(0).edit().putStringSet("favorites",new HashSet<>(favorites)).apply();render();}));if(!v.yt.isEmpty())c.addView(btn("Přehrát YouTube",()->open(v.yt)));if(v.originalReady()){c.addView(text(v.expiry.isEmpty()?"Odkaz uložen • platnost neověřena":"Platnost do: "+v.expiry,12,muted));c.addView(btn("Otevřít originál",()->open(v.original)));}else if(!v.original.isEmpty())c.addView(text("Odkaz pravděpodobně vypršel",13,muted));if(!v.yt.isEmpty()||v.originalReady())c.addView(btn("Sdílet odkazy",()->share(v.share())));}
        if(shown.size()>page*PAGE)results.addView(btn("Zobrazit dalších "+PAGE,()->{page++;render();}));
    }
    private void pickVideo(){if(importing||storageFault){notice("Katalog není připraven k zápisu.");return;}Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(i,PICK_VIDEO);}catch(Exception e){notice("Výběr videa není dostupný.");}}
    private ArrayList<Video> merge(ArrayList<Video> old,ArrayList<Video> incoming){
        Map<String,Video> m=new LinkedHashMap<>();for(Video v:old)m.put(v.id,v);
        for(Video v:incoming){Video before=m.get(v.id);if(before!=null){v.localUri=before.localUri;if(before.metadataEdit){v.name=before.name;v.activity=before.activity;v.yt=before.yt;v.metadataEdit=true;}if(before.localEdit){v.original=before.original;v.expiry=before.expiry;v.localEdit=true;}}m.put(v.id,v);}ArrayList<Video> next=new ArrayList<>(m.values());next.sort((x,y)->y.date.compareTo(x.date));return next;
    }
    private void persist(ArrayList<Video> list)throws Exception{if(storageFault)throw new IOException("Katalog není připraven k zápisu");if(list.size()>5000)throw new IOException("Katalog je plný");JSONArray arr=new JSONArray();for(Video v:list)arr.put(v.json());byte[] bytes=new JSONObject().put("version",1).put("videos",arr).toString().getBytes(StandardCharsets.UTF_8);if(bytes.length>LIMIT)throw new IOException("Katalog je příliš velký");FileOutputStream out=storage.startWrite();try{out.write(bytes);storage.finishWrite(out);}catch(IOException e){storage.failWrite(out);throw e;}}
    private void addLocal(Intent data){if(importing||storageFault)return;Uri uri=data.getData();if(uri==null||!"content".equals(uri.getScheme())){notice("Vyber video přes systémový výběr.");return;}
        for(Video v:videos)if(v.localUri.equals(uri.toString())){notice("Tento soubor již je v katalogu.");return;}
        try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){notice("Poskytovatel nedovolil trvalý přístup. Vyber video z místního úložiště.");return;}
        importing=true;worker.execute(()->{try{
            String type=getContentResolver().getType(uri);if(type==null||!type.startsWith("video/"))throw new IOException("Nepodporovaný typ");
            String name="Video",size="Neznámá velikost";try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE},null,null,null)){if(c!=null&&c.moveToFirst()){if(!c.isNull(0))name=c.getString(0);if(!c.isNull(1))size=String.format(Locale.ROOT,"%.2f GB",c.getLong(1)/1e9);}}
            if(name.length()>500)name=name.substring(0,500);Video v=new Video();v.id=UUID.randomUUID().toString().replace("-","");v.name=name;v.activity="Mobilní import";v.date=LocalDate.now().toString();
            java.util.regex.Matcher m=java.util.regex.Pattern.compile("^DJI_(\\d{4})(\\d{2})(\\d{2})").matcher(name);if(m.find())try{v.date=LocalDate.parse(m.group(1)+"-"+m.group(2)+"-"+m.group(3)).toString();}catch(Exception ignored){}
            v.duration="";v.size=size;v.yt="";v.original="";v.expiry="";v.localUri=uri.toString();ArrayList<Video> next=new ArrayList<>(videos);next.add(0,v);persist(next);
            runOnUiThread(()->{if(isDestroyed())return;videos=next;importing=false;page=1;render();notice("Video přidáno. Originál zůstal na místě.");});
        }catch(Exception e){try{getContentResolver().releasePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}runOnUiThread(()->{if(isDestroyed())return;importing=false;notice("Video se nepodařilo přidat.");});}});
    }
    private Set<String> pendingIds(){return new LinkedHashSet<>(getPreferences(0).getStringSet(PENDING,Collections.emptySet()));}
    private void sendSelected(){ArrayList<Video> batch=new ArrayList<>();for(Video v:videos)if(selected.contains(v.id)&&!v.localUri.isEmpty())batch.add(v);sendBatch(batch);}
    private void sendFile(Video v){sendBatch(Collections.singletonList(v));}
    private void playLocal(Video v){try{Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(v.localUri),"video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}catch(Exception e){notice("Video není dostupné nebo chybí přehrávač.");}}
    private void sendBatch(List<Video> batch){
        if(importing||storageFault)return;
        if(batch.isEmpty()||batch.size()>MAX_BATCH){notice("Vyber 1 až 50 místních videí.");return;}
        ArrayList<Video> snapshot=new ArrayList<>(batch);String message= snapshot.size()+" videí. Vyber SwissTransfer v nabídce Androidu a potvrď přenos v něm. Limit služby je 50 GB na přenos; velikost před odesláním zkontroluj. Pocket nepozná dokončení uploadu.";
        if(!pendingIds().isEmpty())message+="\nPředchozí rozpracovaný výběr bude nahrazen, nikoli jeho uložené odkazy.";
        new AlertDialog.Builder(this).setTitle("Předat originály?").setMessage(message).setNegativeButton("Storno",null).setPositiveButton("Vybrat aplikaci",(d,w)->{
            try{ArrayList<Uri> uris=new ArrayList<>();Set<String> ids=new LinkedHashSet<>();TransferBatch sizes=new TransferBatch();
                for(Video v:snapshot){Uri u=Uri.parse(v.localUri);String type=getContentResolver().getType(u);if(type==null||!type.startsWith("video/"))throw new IOException();try(android.os.ParcelFileDescriptor fd=getContentResolver().openFileDescriptor(u,"r")){if(fd==null)throw new IOException();long size=fd.getStatSize();if(!sizes.add(size)){notice("Známá velikost přesahuje 50 GB. Rozděl přenos.");return;}}uris.add(u);ids.add(v.id);}
                Intent send=new Intent(uris.size()==1?Intent.ACTION_SEND:Intent.ACTION_SEND_MULTIPLE).setType("video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                if(uris.size()==1)send.putExtra(Intent.EXTRA_STREAM,uris.get(0));else send.putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris);
                ClipData clips=ClipData.newRawUri("video",uris.get(0));for(int j=1;j<uris.size();j++)clips.addItem(new ClipData.Item(uris.get(j)));send.setClipData(clips);
                Set<String> previous=pendingIds();if(!getPreferences(0).edit().putStringSet(PENDING,ids).commit()){notice("Rozpracovaný přenos se nepodařilo uložit.");return;}
                try{startActivity(Intent.createChooser(send,"Vyber SwissTransfer"));}catch(Exception e){getPreferences(0).edit().putStringSet(PENDING,previous).commit();throw e;}render();if(sizes.unknownCount()>0)notice("Některé velikosti nejsou známé. Limit ověř ve SwissTransferu.");
            }catch(Exception e){notice("Video není dostupné nebo chybí vhodná aplikace. Zkus SwissTransfer otevřít ručně.");}
        }).show();
    }
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handleIncoming(i);}
    private void handleIncoming(Intent i){if(i==null||!Intent.ACTION_SEND.equals(i.getAction()))return;CharSequence s;try{s=i.getCharSequenceExtra(Intent.EXTRA_TEXT);}catch(RuntimeException e){notice("Sdílený text nelze přečíst.");return;}i.setAction(null);i.removeExtra(Intent.EXTRA_TEXT);if(s==null)return;List<String> links=TransferLinks.fromText(s.toString());if(links.isEmpty()){notice("Ve sdíleném textu není podporovaný odkaz SwissTransfer.");return;}if(links.size()==1)chooseVideo(links.get(0));else new AlertDialog.Builder(this).setTitle("Vyber odkaz").setItems(links.toArray(new String[0]),(d,n)->chooseVideo(links.get(n))).setNegativeButton("Storno",null).show();}
    private void manualLink(){if(importing||storageFault){notice("Katalog není připraven k zápisu.");return;}EditText e=new EditText(this);e.setSingleLine();e.setHint("https://www.swisstransfer.com/d/…");new AlertDialog.Builder(this).setTitle("Vložit odkaz").setView(e).setNegativeButton("Storno",null).setPositiveButton("Pokračovat",(d,w)->{String link=TransferLinks.swiss(e.getText().toString());if(link.isEmpty())notice("Neplatný odkaz SwissTransfer.");else chooseVideo(link);}).show();}
    private void chooseVideo(String link){
        if(importing||storageFault){notice("Katalog není připraven k zápisu. Zkus odkaz vložit znovu.");return;}
        if(videos.isEmpty()){notice("Nejdřív přidej video do katalogu.");return;}
        ArrayList<Video> choices=new ArrayList<>(videos);Set<String> pending=pendingIds();choices.sort((a,b)->Boolean.compare(pending.contains(b.id),pending.contains(a.id)));
        String[] names=new String[choices.size()];boolean[] checked=new boolean[choices.size()];
        for(int n=0;n<names.length;n++){Video v=choices.get(n);names[n]=(pending.contains(v.id)?"Čeká • ":"")+v.name+" • "+v.date;checked[n]=pending.contains(v.id);}
        new AlertDialog.Builder(this).setTitle("Ke kterým videím patří odkaz?").setMultiChoiceItems(names,checked,(d,n,c)->checked[n]=c).setNegativeButton("Storno",null).setPositiveButton("Pokračovat",(d,w)->{ArrayList<Video> batch=new ArrayList<>();for(int n=0;n<checked.length;n++)if(checked[n])batch.add(choices.get(n));if(batch.isEmpty()||batch.size()>MAX_BATCH){notice("Vyber 1 až 50 videí.");return;}batchLink(batch,link);}).show();
    }
    private void batchLink(List<Video> batch,String link){
        if(importing||storageFault)return;
        LinearLayout form=column();form.setPadding(dp(18),0,dp(18),0);TextView url=text(link,13,ink);form.addView(url);
        EditText expiry=new EditText(this);expiry.setSingleLine();expiry.setHint("Platnost do RRRR-MM-DD (volitelně)");form.addView(expiry);
        StringBuilder names=new StringBuilder();int replaced=0;for(Video v:batch){if(names.length()<750)names.append(v.name).append("\n");if(!v.original.isEmpty()&&!v.original.equals(link))replaced++;}
        String message="Stejný odkaz uložíš k "+batch.size()+" videím. Ověř, že všechna jsou v tomto přenosu. Platnost není ověřována online.\n"+names+(replaced>0?"\nPozor: nahradíš "+replaced+" existujících odkazů.":"");
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Potvrdit přiřazení").setMessage(message).setView(form).setNegativeButton("Storno",null).setPositiveButton("Uložit",null).create();
        dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(y->{if(importing||storageFault)return;String date=expiry.getText().toString().trim();try{if(!date.isEmpty()&&(!LocalDate.parse(date).toString().equals(date)||date.length()!=10))throw new Exception();}catch(Exception e){expiry.setError("Použij RRRR-MM-DD");return;}
            Map<String,Video> updates=new HashMap<>();try{for(Video v:batch){Video copy=new Video(v.json(),true);copy.original=link;copy.expiry=date;copy.localEdit=true;updates.put(copy.id,copy);}ArrayList<Video> next=new ArrayList<>();for(Video v:videos)next.add(updates.getOrDefault(v.id,v));persist(next);videos=next;Set<String> pending=pendingIds();pending.removeAll(updates.keySet());getPreferences(0).edit().putStringSet(PENDING,pending).commit();selected.removeAll(updates.keySet());dialog.dismiss();render();notice("Odkaz uložen k "+batch.size()+" videím.");}catch(Exception e){notice("Uložení selhalo. Původní katalog zůstal zachován.");}
        }));dialog.show();
    }
    private void linkDialog(Video v,String preset){if(importing||storageFault){notice("Katalog není připraven k zápisu.");return;}LinearLayout form=column();form.setPadding(dp(18),0,dp(18),0);EditText link=new EditText(this);link.setHint("SwissTransfer odkaz");link.setSingleLine();link.setText(preset.isEmpty()?v.original:preset);form.addView(link);EditText expiry=new EditText(this);expiry.setHint("Platnost do RRRR-MM-DD (volitelně)");expiry.setSingleLine();expiry.setText(preset.isEmpty()?v.expiry:"");form.addView(expiry);AlertDialog dialog=new AlertDialog.Builder(this).setTitle(v.name).setMessage("Odkaz se uloží pouze do tohoto videa. Datum platnosti zadej podle SwissTransferu.").setView(form).setNegativeButton("Storno",null).setPositiveButton("Uložit",null).create();dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(y->{if(importing)return;String raw=link.getText().toString().trim(),value=TransferLinks.swiss(raw),date=expiry.getText().toString().trim();if(value.isEmpty()){link.setError("Zadej platný odkaz SwissTransfer");return;}try{if(!date.isEmpty()){if(!LocalDate.parse(date).toString().equals(date)||date.length()!=10)throw new Exception();}}catch(Exception e){expiry.setError("Použij RRRR-MM-DD");return;}String prev=v.original,prevDate=v.expiry;boolean prevEdit=v.localEdit;v.original=value;v.expiry=date;v.localEdit=true;try{persist(videos);Set<String> pending=pendingIds();pending.remove(v.id);getPreferences(0).edit().putStringSet(PENDING,pending).commit();dialog.dismiss();render();notice("Odkaz uložen.");}catch(Exception e){v.original=prev;v.expiry=prevDate;v.localEdit=prevEdit;notice("Uložení selhalo; původní odkaz zachován.");}}));dialog.show();}
    private void editLocal(Video v){if(importing||storageFault)return;LinearLayout form=column();form.setPadding(dp(18),0,dp(18),0);EditText name=new EditText(this),activity=new EditText(this),yt=new EditText(this);name.setSingleLine();name.setHint("Název");name.setText(v.name);activity.setSingleLine();activity.setHint("Aktivita");activity.setText(v.activity);yt.setSingleLine();yt.setHint("YouTube odkaz (volitelné)");yt.setText(v.yt);form.addView(name);form.addView(activity);form.addView(yt);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Údaje videa").setMessage("YouTube odkaz vlož až po ručním uploadu. Jeho viditelnost CameraKit zatím neověřuje.").setView(form).setNegativeButton("Storno",null).setPositiveButton("Uložit",null).create();dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(y->{if(importing||storageFault)return;String n=name.getText().toString().trim(),a=activity.getText().toString().trim(),raw=yt.getText().toString().trim(),link=TransferLinks.youtube(raw);if(n.isEmpty()||n.length()>500){name.setError("Zadej 1–500 znaků");return;}if(a.length()>300){activity.setError("Max. 300 znaků");return;}if(!raw.isEmpty()&&link.isEmpty()){yt.setError("Vlož odkaz na YouTube video");return;}String prev=v.name,prevActivity=v.activity,prevYt=v.yt;boolean prevMeta=v.metadataEdit;v.name=n;v.activity=a;v.yt=link;v.metadataEdit=true;try{persist(videos);dialog.dismiss();render();notice("Údaje uloženy.");}catch(Exception e){v.name=prev;v.activity=prevActivity;v.yt=prevYt;v.metadataEdit=prevMeta;notice("Změny se nepodařilo uložit.");}}));dialog.show();}
    private void open(String link){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link)));}catch(Exception e){notice("Nemáš aplikaci pro otevření odkazu.");}}
    private void share(String value){Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,value);startActivity(Intent.createChooser(i,"Sdílet video"));}
    private void notice(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    @Override protected void onDestroy(){worker.shutdown();super.onDestroy();}
}
