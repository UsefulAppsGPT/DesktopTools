package cz.desktoptools.pocket;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import java.util.function.Consumer;

/** Original native implementation. No offscreen bitmap capture or continuous GPU blur. */
final class GlassStyle {
    private GlassStyle() {}
    private static int dp(Activity a,int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
    static GradientDrawable backdrop(boolean light){
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR,light?new int[]{0xfff9f7fc,0xffe5ddf1,0xfff4f1f8}:new int[]{0xff141321,0xff302342,0xff151826});
    }
    static GradientDrawable panel(Activity a,boolean light,boolean enabled,int radius){
        int[] colors=light?new int[]{0xeefdfaff,0xece9e0f3}:new int[]{0xe841364f,0xee242034};
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors);
        if(!enabled)d.setColor(light?0xffeee8f5:0xff211c2c);
        d.setCornerRadius(dp(a,radius));if(enabled)d.setStroke(dp(a,1),light?0x99ffffff:0x55ffffff);return d;
    }
    static void dialog(Activity a,AlertDialog d,boolean light,boolean enabled){
        if(!enabled)return;
        Window w=d.getWindow();if(w==null)return;
        // Keep dialog text on its native opaque surface. Blur only the real window behind it.
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.60f);
        if(Build.VERSION.SDK_INT>=31)Api31.blur(a,w);
    }
    @android.annotation.TargetApi(31)
    private static final class Api31 {
        static void blur(Activity a,Window w){
            WindowManager wm=a.getWindowManager();View decor=w.getDecorView();
            Consumer<Boolean> change=enabled->{
                if(enabled){w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);WindowManager.LayoutParams params=w.getAttributes();params.setBlurBehindRadius(Math.min(36,dp(a,12)));w.setAttributes(params);w.setDimAmount(.40f);}
                else{w.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);w.setDimAmount(.60f);}
            };
            change.accept(wm.isCrossWindowBlurEnabled());
            wm.addCrossWindowBlurEnabledListener(change);
            decor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                public void onViewAttachedToWindow(View v){}
                public void onViewDetachedFromWindow(View v){wm.removeCrossWindowBlurEnabledListener(change);v.removeOnAttachStateChangeListener(this);}
            });
        }
    }
}
