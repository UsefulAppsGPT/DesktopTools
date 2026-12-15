package cz.desktoptools.pocket;
import android.content.*;
import android.net.*;
import android.os.*;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
/** Select a specific network, never fall back to another network during a transfer. */
final class UploadGuard {
    static final String STORE="uploadPolicy";
    final boolean wifiOnly,chargingOnly; final int minimum;
    final Context context; final ConnectivityManager manager; final Network network;
    UploadGuard(Context c){
        context=c.getApplicationContext();SharedPreferences p=context.getSharedPreferences(STORE,0);
        wifiOnly=p.getBoolean("wifi",true);chargingOnly=p.getBoolean("charging",false);minimum=p.getBoolean("battery",true)?20:0;
        manager=context.getSystemService(ConnectivityManager.class);network=manager==null?null:manager.getActiveNetwork();
    }
    String blocked(){
        try{
            NetworkCapabilities n=network==null||manager==null?null:manager.getNetworkCapabilities(network);
            Intent b=context.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int level=b==null?-1:b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=b==null?-1:b.getIntExtra(BatteryManager.EXTRA_SCALE,-1);
            int percent=level>=0&&scale>0&&level<=scale?(int)(100L*level/scale):-1;
            boolean charging=b!=null&&b.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0;
            return SmartRules.blocked(wifiOnly,chargingOnly,minimum,n!=null&&n.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),n!=null&&n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&!n.hasTransport(NetworkCapabilities.TRANSPORT_VPN),n==null||!n.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),n!=null&&n.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),percent,charging);
        }catch(RuntimeException e){return "Podmínky přenosu nelze ověřit.";}
    }
    HttpURLConnection connect(URL url)throws IOException{
        String why=blocked();if(!why.isEmpty()||network==null)throw new IOException(why);
        return (HttpURLConnection)network.openConnection(url);
    }
}
