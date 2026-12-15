package com.crewbeat.hondabox;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.Locale;

/** Temporary, app-scoped diagnostic. It never starts the vehicle service or saves package names. */
final class MiniWidgetDebugOverlay {
    private static final long DURATION_MS=120_000;
    private static MiniWidgetDebugOverlay active;
    private final Context context;
    private final WindowManager wm;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final HandlerThread reader=new HandlerThread("HondaWidgetDebug",android.os.Process.THREAD_PRIORITY_BACKGROUND);
    private final MiniWidgetVisibility visibility;
    private final long deadline=SystemClock.elapsedRealtime()+DURATION_MS;
    private boolean serviceRunning;
    private final LinearLayout panel;
    private final TextView timer,pkg,activity,home,filter,state;

    static boolean running(){return active!=null;}
    static void toggle(Activity a){
        if(active!=null){active.close();return;}
        if(!Settings.canDrawOverlays(a)){
            Toast.makeText(a,I18n.t(R.string.ui_overlay_permission_not_granted),Toast.LENGTH_LONG).show();
            try{a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+a.getPackageName())));}
            catch(ActivityNotFoundException|SecurityException ignored){}
            return;
        }
        MiniWidgetDebugOverlay test=new MiniWidgetDebugOverlay(a.getApplicationContext());
        try{test.start();}
        catch(RuntimeException unavailable){
            test.close();
            Toast.makeText(a,I18n.t(R.string.mini_debug_failed),Toast.LENGTH_LONG).show();
        }
    }

    private MiniWidgetDebugOverlay(Context c){
        context=c;wm=c.getSystemService(WindowManager.class);visibility=new MiniWidgetVisibility(c);
        panel=new LinearLayout(c);panel.setOrientation(LinearLayout.VERTICAL);panel.setTag("mini-debug-overlay");
        panel.setPadding(dp(16),dp(2),dp(10),dp(14));
        GradientDrawable bg=new GradientDrawable();bg.setColor(0xF51B2029);bg.setCornerRadius(dp(18));
        panel.setBackground(bg);
        LinearLayout header=new LinearLayout(c);header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=line(header,"title",15,0xFF95BDFF);title.setText(I18n.t(R.string.mini_debug_title));
        title.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        timer=line(header,"timer",14,0xFFB9C5D9);timer.setTypeface(Typeface.MONOSPACE);
        ImageButton close=new ImageButton(c);close.setTag("mini-debug-close");
        close.setImageDrawable(new MiniWidgetIcon("cancel",dp(20)));
        close.setContentDescription(I18n.t(R.string.player_title_help_close));
        close.setBackgroundColor(Color.TRANSPARENT);close.setOnClickListener(v->close());
        header.addView(close,new LinearLayout.LayoutParams(dp(48),dp(48)));panel.addView(header);
        pkg=line(panel,"package",18,Color.WHITE);pkg.setTypeface(DuduSettingsUi.font(c),Typeface.BOLD);
        activity=line(panel,"activity",13,0xFFC0CBDC);
        home=line(panel,"home",15,0xFFE1E7F0);home.setPadding(0,dp(6),0,0);
        filter=line(panel,"filter",15,Color.WHITE);
        state=line(panel,"state",14,0xFFC0CBDC);
    }
    private int dp(int n){return Math.round(n*context.getResources().getDisplayMetrics().density);}
    private TextView line(LinearLayout parent,String name,int size,int color){
        TextView text=new TextView(context);text.setTypeface(DuduSettingsUi.font(context));
        text.setTag("mini-debug-"+name);text.setTextSize(size);text.setTextColor(color);
        text.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
        parent.addView(text);return text;
    }
    private void start(){
        int type=Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE;
        int flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        int width=Math.min(dp(424),context.getResources().getDisplayMetrics().widthPixels-dp(24));
        WindowManager.LayoutParams params=new WindowManager.LayoutParams(width,-2,type,flags,PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.TOP|Gravity.END;params.x=dp(12);params.y=dp(48);
        params.setTitle("Honda Box active package");
        wm.addView(panel,params);active=this;
        MiniWidgetOverlay.setVisibilityListener(this::updateState);
        main.postDelayed(this::close,DURATION_MS);
        reader.start();
        Handler worker=new Handler(reader.getLooper());
        worker.post(new Runnable(){
            @Override public void run(){
                if(SystemClock.elapsedRealtime()>=deadline||!Settings.canDrawOverlays(context)){
                    main.post(MiniWidgetDebugOverlay.this::close);return;
                }
                MiniWidgetVisibility.Snapshot current=visibility.inspect(true);
                MiniWidget w=MiniWidget.read(context);
                boolean service=ProbeState.INSTANCE.isRunning();
                main.post(()->render(current,w,service));
                worker.postDelayed(this,1000);
            }
        });
    }
    private void render(MiniWidgetVisibility.Snapshot current,MiniWidget w,boolean service){
        if(active!=this)return;
        long seconds=(deadline-SystemClock.elapsedRealtime()+999)/1000;
        if(seconds<=0){close();return;}
        timer.setText(String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60));
        pkg.setText(current.issue==0?current.pkg:I18n.t(current.issue));
        String name=current.activity;
        if(name!=null&&current.pkg!=null&&name.startsWith(current.pkg+"."))name=name.substring(current.pkg.length());
        activity.setText(name);activity.setVisibility(name==null?View.GONE:View.VISIBLE);
        home.setText(I18n.t(R.string.mini_debug_home)+"  ·  "+(current.home==null?I18n.t(R.string.mini_debug_unknown):current.home));
        int mode=w.scope==MiniWidget.HOME?R.string.mini_home:w.scope==MiniWidget.SELECTED?R.string.mini_selected_apps:R.string.mini_all_apps;
        boolean match=current.allows(w);
        filter.setTextColor(match?0xFF6EDAB7:0xFFFFBD79);
        filter.setText(I18n.t(mode)+"  ·  "+I18n.t(match?R.string.mini_debug_match:R.string.mini_debug_block));
        serviceRunning=service;
        updateState();
    }
    private void updateState(){
        int status=!MiniWidget.enabled(context)?R.string.mini_debug_widget_off:
                !serviceRunning?R.string.mini_debug_service_off:!BackgroundRecovery.awake(context)?R.string.mini_debug_asleep:
                MiniWidgetEditor.visible()?R.string.mini_debug_editing:
                MiniWidgetOverlay.isShowing()?R.string.mini_debug_visible:R.string.mini_debug_hidden;
        state.setText(I18n.t(status));
    }
    private void close(){
        if(active==this){
            active=null;
            MiniWidgetOverlay.setVisibilityListener(null);
        }
        main.removeCallbacksAndMessages(null);
        reader.quit();
        try{wm.removeViewImmediate(panel);}catch(IllegalArgumentException ignored){}
    }
}
