package cz.desktoptools.pocket;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;
public final class PocketWidget extends AppWidgetProvider {
    static void refresh(Context c,int total,int linked){c.getSharedPreferences("widgetCounts",0).edit().putInt("total",total).putInt("linked",linked).apply();AppWidgetManager m=AppWidgetManager.getInstance(c);draw(c,m,m.getAppWidgetIds(new ComponentName(c,PocketWidget.class)));}
    private static void draw(Context c,AppWidgetManager m,int[] ids){android.content.SharedPreferences p=c.getSharedPreferences("widgetCounts",0);for(int id:ids){RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.pocket_widget);v.setTextViewText(R.id.widget_count,p.getInt("total",0)+" videí • "+p.getInt("linked",0)+" YouTube");v.setOnClickPendingIntent(R.id.widget_root,PendingIntent.getActivity(c,44,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));m.updateAppWidget(id,v);}}
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){draw(c,m,ids);}
}
