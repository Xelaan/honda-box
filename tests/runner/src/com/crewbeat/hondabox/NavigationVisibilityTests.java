package com.crewbeat.hondabox;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Emulator regression: production screens never request hidden system bars. */
public final class NavigationVisibilityTests extends Instrumentation {
    private Activity activity;private int checks;
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    private void check(boolean value,String label){checks++;if(!value)throw new AssertionError(label);}
    private void main(Runnable action){Throwable[] error={null};runOnMainSync(()->{try{action.run();}catch(Throwable e){error[0]=e;}});if(error[0]!=null)throw new AssertionError(error[0]);waitForIdleSync();}
    private void normal(Window window,String label){
        int hidden=View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN;
        check((window.getDecorView().getSystemUiVisibility()&hidden)==0,label+" does not hide system bars");
        check((window.getAttributes().flags&WindowManager.LayoutParams.FLAG_FULLSCREEN)==0,label+" does not request fullscreen");
    }
    private void restore(SharedPreferences prefs,Map<String,?> values){SharedPreferences.Editor e=prefs.edit().clear();for(Map.Entry<String,?> entry:values.entrySet()){Object v=entry.getValue();String k=entry.getKey();if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);else if(v instanceof Long)e.putLong(k,(Long)v);else if(v instanceof Integer)e.putInt(k,(Integer)v);else if(v instanceof String)e.putString(k,(String)v);}e.commit();}
    @Override public void onStart(){Bundle out=new Bundle();int code=0;Context c=getTargetContext();String oldTheme=ThemeSettings.mode(c);Map<String,?> background=new HashMap<>(c.getSharedPreferences("background",0).getAll());
        if(!Build.HARDWARE.contains("ranchu")&&!Build.HARDWARE.contains("goldfish")){out.putString("failure","Emulator only");finish(1,out);return;}
        try{
            BackgroundSettings.stop(c);SystemClock.sleep(250);ProbeState.INSTANCE.newSession();ProbeState.INSTANCE.running(true);
            for(String theme:new String[]{ThemeSettings.DAY,ThemeSettings.NIGHT}){
                ThemeSettings.mode(c,theme);
                Intent[] screens={new Intent(c,MainActivity.class),new Intent(c,SettingsActivity.class),AudioPlayerActivity.intent(c,AudioMode.CD,false),new Intent(c,DebugActivity.class),new Intent(c,CarInfoActivity.class),new Intent(c,AnalyzerActivity.class)};
                for(Intent intent:screens){
                    activity=startActivitySync(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();SystemClock.sleep(150);
                    String name=activity.getClass().getSimpleName();main(()->normal(activity.getWindow(),name+" "+theme));
                    if(activity instanceof SettingsActivity){
                        main(()->{ViewGroup rail=activity.findViewById(android.R.id.content).findViewWithTag("settings-category-display");int selected=((TextView)rail.getChildAt(1)).getCurrentTextColor();for(String section:new String[]{"climate","sound","vehicle","system","about"}){ViewGroup row=activity.findViewById(android.R.id.content).findViewWithTag("settings-category-"+section);check(((TextView)row.getChildAt(1)).getCurrentTextColor()==selected,"sidebar foreground is consistent: "+section);}
                            activity.findViewById(android.R.id.content).findViewWithTag("settings-open-language").performClick();});
                        java.lang.reflect.Field field=SettingsActivity.class.getDeclaredField("detail");field.setAccessible(true);Dialog dialog=(Dialog)field.get(activity);main(()->normal(dialog.getWindow(),"settings dialog "+theme));main(dialog::dismiss);
                    }
                    if(Build.VERSION.SDK_INT>=30){long end=SystemClock.uptimeMillis()+2000;while(SystemClock.uptimeMillis()<end){WindowInsets insets=activity.getWindow().getDecorView().getRootWindowInsets();if(insets!=null&&insets.isVisible(WindowInsets.Type.navigationBars()))break;SystemClock.sleep(25);}main(()->{WindowInsets insets=activity.getWindow().getDecorView().getRootWindowInsets();check(insets!=null&&insets.isVisible(WindowInsets.Type.navigationBars()),name+" navigation remains visible");});}
                    main(()->activity.finish());activity=null;
                }
            }
            check(DuduSettingsUi.componentScale(2400,896)<1f,"tall ultrawide uses denser component sizing");check(DuduSettingsUi.componentScale(1280,480)<.8f,"short ultrawide applies the same sizing correction");check(DuduSettingsUi.componentScale(1280,720)==1f,"standard screen scale is preserved");
            check(!ProbeState.INSTANCE.snapshot().commandBusy,"navigation sends no car commands");out.putString("result","PASS: "+checks+" dock/navigation, sidebar contrast and sizing checks");
        }catch(Throwable e){code=1;out.putString("failure",android.util.Log.getStackTraceString(e));}
        finally{if(activity!=null)main(()->activity.finish());ProbeState.INSTANCE.newSession();ProbeState.INSTANCE.running(false);ThemeSettings.mode(c,oldTheme);restore(c.getSharedPreferences("background",0),background);BackgroundRecovery.schedule(c);}
        finish(code,out);
    }
}
