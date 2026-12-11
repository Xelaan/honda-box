package com.crewbeat.hondabox;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import com.crewbeat.vehicle.api.VehicleDataClient.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;

/** Runs on a disposable head-unit emulator with overlay access. No real adapter is needed. */
public final class MiniWidgetTests extends Instrumentation {
    private int checks;
    private Bundle args;
    private Activity activity;
    private Dialog editor;
    private MiniWidgetOverlay overlay;
    private void check(boolean ok,String label){checks++;if(!ok)throw new AssertionError(label);}
    @Override public void onCreate(Bundle extras){super.onCreate(extras);args=extras;start();}
    private Object field(Object target,String key)throws Exception{
        Field f=target.getClass().getDeclaredField(key);f.setAccessible(true);return f.get(target);
    }
    private View tag(String name){return editor.getWindow().getDecorView().findViewWithTag(name);}
    private void click(View v){
        check(v!=null,"missing control");runOnMainSync(v::performClick);waitForIdleSync();
    }
    private void shot(String name)throws Exception{
        if(!"1".equals(args.getString("shots")))return;
        Thread.sleep(400);Bitmap image=getUiAutomation().takeScreenshot();
        try(FileOutputStream file=new FileOutputStream(new File(getTargetContext().getExternalFilesDir(null),"widget-"+name+".png"))){
            image.compress(Bitmap.CompressFormat.PNG,100,file);
        }finally{image.recycle();}
    }
    private void pointer(long down,int action,float x,float y){
        MotionEvent event=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,x,y,0);
        event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{getUiAutomation().injectInputEvent(event,true);}finally{event.recycle();}
    }
    private void drag(View start,View end,boolean hold)throws Exception{
        int[] from=new int[2];int[] to=new int[2];start.getLocationOnScreen(from);
        from[0]+=start.getWidth()/2;from[1]+=start.getHeight()/2;
        if(end!=null){
            end.getLocationOnScreen(to);to[0]+=end.getWidth()/2;to[1]+=end.getHeight()/2;
        }else{
            to[0]=from[0]+activity.getResources().getDisplayMetrics().widthPixels/4;
            to[1]=from[1]+activity.getResources().getDisplayMetrics().heightPixels/3;
        }
        long t=SystemClock.uptimeMillis();pointer(t,MotionEvent.ACTION_DOWN,from[0],from[1]);
        if(hold)Thread.sleep(ViewConfiguration.getLongPressTimeout()+250);
        for(int i=1;i<=12;i++){
            pointer(t,MotionEvent.ACTION_MOVE,from[0]+(to[0]-from[0])*i/12f,from[1]+(to[1]-from[1])*i/12f);
            Thread.sleep(21);
        }
        pointer(t,MotionEvent.ACTION_UP,to[0],to[1]);Thread.sleep(380);waitForIdleSync();
    }
    private void systemAccessChecks(Context c)throws Exception{
        View root=activity.getWindow().getDecorView();
        click(root.findViewWithTag("settings-category-system"));
        View tile=root.findViewWithTag("settings-open-usage-access");
        String status=I18n.t(MiniWidgetVisibility.hasAccess(c)?R.string.ui_permission_granted:R.string.ui_permission_not_granted);
        check(tile!=null&&tile.getContentDescription().toString().contains(status),"System card shows usage access state");
        check(root.findViewWithTag("settings-open-permission")!=null,"overlay permission is separate");
        shot("system-access");
        click(tile);
        Dialog panel=(Dialog)field(activity,"detail");
        View content=panel.getWindow().getDecorView();
        check(content.findViewWithTag("settings-manage-usage-access")!=null,"manage usage access from System");
        check(!MiniWidget.enabled(c),"opening permission details does not enable widget");
        shot("system-access-detail");
        runOnMainSync(panel::dismiss);waitForIdleSync();
        click(root.findViewWithTag("settings-category-vehicle"));
    }
    private void appFilterChecks(Context c,MiniWidget draft)throws Exception{
        MiniWidgetVisibility visibility=new MiniWidgetVisibility(c);
        boolean granted=MiniWidgetVisibility.hasAccess(c);
        check(draft.scope==MiniWidget.ALL&&visibility.allows(draft),"all apps works without usage access");
        click(tag("mini-apps"));click(tag("mini-scope-1"));
        String home=MiniWidgetVisibility.defaultHome(c);
        check(home!=null&&!home.equals(c.getPackageName()),"detect emulator launcher");
        check(draft.scope==MiniWidget.HOME&&!visibility.allows(draft),"Home filter excludes the settings editor");
        check((tag("mini-usage")!=null)==!granted,"permission shortcut only when needed");
        shot("home-app");
        click(tag("mini-scope-2"));
        check(!tag("mini-confirm").isEnabled(),"no accidental fallback to all apps on empty selection");
        for(int i=0;i<40&&tag("mini-app-"+home)==null;i++){Thread.sleep(80);waitForIdleSync();}
        GridView grid=(GridView)tag("mini-app-grid");
        check(grid!=null&&grid.getChildCount()>=2&&tag("mini-app-"+home)!=null,"list includes real Home package");
        runOnMainSync(()->{
            grid.performItemClick(grid.getChildAt(0),0,0);
            grid.performItemClick(grid.getChildAt(1),1,1);
        });
        waitForIdleSync();
        check(draft.apps.size()==2&&draft.apps.contains(home)&&tag("mini-confirm").isEnabled(),"multiple selections");
        MiniWidget copy=MiniWidget.draft(draft.bundle());
        check(copy.scope==MiniWidget.SELECTED&&copy.apps.equals(draft.apps)&&copy.appPage,"filter survives permission screen");
        check(MiniWidget.read(c).scope==MiniWidget.ALL,"app selection stays in draft");
        copy.apps.clear();copy.apps.add(c.getPackageName());
        check(visibility.allows(copy)==granted,"active app requires permission and membership");
        copy.apps.clear();copy.apps.add("com.example.absent");
        check(!visibility.allows(copy),"unselected foreground app excluded");
        shot("apps");
        click(tag("mini-default"));check(draft.scope==MiniWidget.ALL&&draft.apps.isEmpty(),"reset filter");
        click(tag("mini-apps"));
    }
    private void formatChecks(){
        Map<String,Reading> frames=new LinkedHashMap<>();long t=SystemClock.elapsedRealtime();
        frames.put("rpm",new Reading("rpm",889,"rpm","DA11",t-8000,5000,false));
        frames.put("speed",new Reading("speed",0,"km/h","DA11",t,5000,false));
        frames.put("ecu_18DAF11D_rpm",new Reading("ecu_18DAF11D_rpm",900,"rpm","DA1D",t,5000,false));
        List<Calculated> calc=Arrays.asList(new Calculated("fuel_rate",1.2,"L/h","estimated","",t),
            new Calculated("trip_current_time",76.5,"min","recorded",""));
        Snapshot live=new Snapshot(Phase.LIVE,Problem.NONE,"","",frames,true,false,false);
        List<String> ids=Arrays.asList("rpm","speed","calc:consumption",MiniWidget.TIME);
        List<String> data=new MiniWidgetData(live,calc,false).values(ids);
        check(data.get(0).startsWith("900"),"fresh secondary ECU");
        check(data.get(1).startsWith("0 "),"zero speed is valid");
        check(data.get(2).endsWith(I18n.t(R.string.mini_rate)),"idle fuel rate");
        check(data.get(3).contains("16"),"elapsed hours and minutes");
        frames.remove("ecu_18DAF11D_rpm");
        live=new Snapshot(Phase.LIVE,Problem.NONE,"","",frames,true,false,false);
        check(new MiniWidgetData(live,calc,false).values(ids).get(0).startsWith("—"),"stale engine speed suppressed");
        Snapshot off=new Snapshot(Phase.RETRYING,Problem.NONE,"","",frames,true,false,false);
        check(new MiniWidgetData(off,calc,false).values(ids).get(1).startsWith("—"),"no stale speed on disconnect");
        check(new MiniWidgetData(off,calc,true).sample&&!new MiniWidgetData(off,calc,false).sample,"examples only in preview");
    }
    private void restore(SharedPreferences p,Map<String,?> values){
        SharedPreferences.Editor e=p.edit().clear();
        for(Map.Entry<String,?> entry:values.entrySet()){
            Object v=entry.getValue();String key=entry.getKey();
            if(v instanceof String)e.putString(key,(String)v);else if(v instanceof Boolean)e.putBoolean(key,(Boolean)v);
            else if(v instanceof Integer)e.putInt(key,(Integer)v);else if(v instanceof Float)e.putFloat(key,(Float)v);
        }
        e.commit();
    }
    @Override public void onStart(){
        Bundle result=new Bundle();int code=0;
        Context c=getTargetContext();
        String language=I18n.language(c),theme=ThemeSettings.mode(c);
        SharedPreferences p=MiniWidget.prefs(c);Map<String,?> saved=p.getAll();
        try{
            check(Build.HARDWARE.contains("ranchu")||Build.HARDWARE.contains("goldfish"),"emulator only");
            check(Settings.canDrawOverlays(c),"grant overlay access to the test app");
            p.edit().clear().commit();
            boolean night="1".equals(args.getString("night"));
            runOnMainSync(()->{
                I18n.language(c,args.getString("lang","en"));
                ThemeSettings.mode(c,night?ThemeSettings.NIGHT:ThemeSettings.DAY);
                VehicleDataAccess.get(c).setDemo(true);
            });
            formatChecks();
            check(!MiniWidget.enabled(c)&&!MiniWidget.positioned(c),"opt-in default");
            MiniWidget original=MiniWidget.read(c);
            check(original.x==0&&original.y==0&&!original.background,"transparent and upper left");
            activity=startActivitySync(new Intent(c,SettingsActivity.class).putExtra("settingsCategory",3).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            waitForIdleSync();Thread.sleep(400);
            systemAccessChecks(c);
            click(activity.getWindow().getDecorView().findViewWithTag("settings-open-mini-widget"));
            editor=(Dialog)field(activity,"detail");MiniWidget draft=(MiniWidget)field(activity,"widgetDraft");
            check(draft.fields.equals(original.fields),"default selection");
            appFilterChecks(c,draft);
            click(tag("mini-add-voltage"));check(draft.fields.get(3).equals("voltage"),"add field");
            shot("editor");
            drag(tag("mini-reading-voltage"),tag("mini-reading-"+MiniWidget.TIME),true);
            check(draft.fields.get(0).equals("voltage"),"drag-to-reorder");
            click(tag("mini-reading-voltage"));check(draft.fields.equals(original.fields),"remove from preview");
            click(tag("mini-tab-2"));click(tag("mini-add-calc:trip_a_distance"));
            click(tag("mini-tab-3"));click(tag("mini-add-calc:trip_b_distance"));
            check(draft.fields.contains("calc:trip_a_distance")&&draft.fields.contains("calc:trip_b_distance"),"independent trip keys");
            click(tag("mini-tab-4"));check(tag("mini-add-calc:tank_range")!=null,"calculations catalogue");
            click(tag("mini-tab-5"));click(tag("mini-add-intake"));check(draft.fields.contains("intake"),"sensor catalogue");
            check(!MiniWidget.enabled(c),"draft is not applied during selection");
            click(tag("mini-default"));check(draft.fields.equals(original.fields),"restore defaults");
            click(tag("mini-appearance"));click(tag("mini-solid"));click(tag("mini-edge"));
            check(tag("mini-size-2").isSelected()&&draft.textDp()==20,"medium remains default");
            click(tag("mini-size-1"));check(draft.size==MiniWidget.SMALL&&draft.textDp()==16,"original small size");
            click(tag("mini-size-0"));
            float density=c.getResources().getDisplayMetrics().density;
            TextView reading=(TextView)tag("mini-reading-speed");
            check(tag("mini-size-0").isSelected()&&draft.textDp()==12,"extra small selected");
            check(reading.getTextSize()==Math.round(12*density)&&reading.getHeight()>=Math.round(44*density),"compact preview retains touch area");
            check(MiniWidget.draft(draft.bundle()).size==MiniWidget.EXTRA_SMALL,"extra small survives draft recreation");
            shot("extra-small-editor");
            click(tag("mini-size-3"));click(tag("mini-ink-1"));
            check(draft.background&&draft.ink==1&&draft.size==MiniWidget.LARGE&&draft.textDp()==24,"appearance controls");
            check(MiniWidget.draft(draft.bundle()).statusArea,"status area travels with draft");
            shot("appearance");click(tag("mini-default"));click(tag("mini-appearance"));
            click(tag("mini-add-voltage"));
            draft.ink=1;
            runOnMainSync(()->{
                editor.dismiss();activity.moveTaskToBack(true);
                overlay=new MiniWidgetOverlay(c);overlay.refresh(draft.bundle());
            });
            Thread.sleep(1350);waitForIdleSync();
            View root=(View)field(overlay,"root");check(root!=null&&root.isAttachedToWindow(),"real overlay mounted");
            WindowManager.LayoutParams params=(WindowManager.LayoutParams)field(overlay,"params");
            check(params.x==0&&params.y==0,"default placement");
            check((params.flags&WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)==0,"draggable for placement");
            shot("placement");
            drag((View)field(overlay,"strip"),null,false);
            check(params.x>0&&params.y>0,"physical drag");
            click(root.findViewWithTag("mini-done"));Thread.sleep(450);
            MiniWidget positioned=MiniWidget.read(c);
            check(MiniWidget.enabled(c)&&positioned.x>0&&positioned.y>0,"saved position");
            check(positioned.fields.equals(draft.fields),"saved order");
            params=(WindowManager.LayoutParams)field(overlay,"params");
            check((params.flags&WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)!=0,"normal mode is touch-through");
            check(field(overlay,"controls")==null,"no editing controls after placement");
            shot("live");
            MiniWidget next=MiniWidget.read(c);next.background=true;next.statusArea=true;next.x=1;next.y=1;
            runOnMainSync(()->overlay.refresh(next.bundle()));Thread.sleep(480);
            root=(View)field(overlay,"root");
            params=(WindowManager.LayoutParams)field(overlay,"params");
            check((params.flags&WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)!=0,"optional status bar area");
            if(Build.VERSION.SDK_INT>=30)check((params.getFitInsetsTypes()&WindowInsets.Type.statusBars())==0,"status inset excluded");
            click(root.findViewWithTag("mini-cancel"));Thread.sleep(380);
            check(!MiniWidget.read(c).background&&MiniWidget.read(c).x==positioned.x,"cancel preserves original setup");
            next.x=.16f;next.y=0;next.background=false;next.save(c);
            runOnMainSync(()->overlay.refresh(null));Thread.sleep(560);
            params=(WindowManager.LayoutParams)field(overlay,"params");
            check(params.y==0&&params.x>0,"top placement persisted after recreation");
            shot("status");
            int mediumWidth=params.width;
            next.size=MiniWidget.EXTRA_SMALL;next.save(c);
            runOnMainSync(()->overlay.refresh(null));Thread.sleep(560);
            params=(WindowManager.LayoutParams)field(overlay,"params");
            check(MiniWidget.read(c).size==MiniWidget.EXTRA_SMALL,"extra small saved");
            check(params.height==Math.round(12*1.84f*density)&&params.width<mediumWidth,"extra small live dimensions");
            shot("extra-small");
            next.fields.add("intake");next.save(c);Set<String> inputs=new HashSet<>();
            MiniWidget.includeSensors(c,inputs);
            check(inputs.contains("intake")&&inputs.contains("speed")&&!inputs.contains(MiniWidget.TIME),"raw widget sensors requested");
            next.scope=MiniWidget.SELECTED;next.apps.add("com.example.absent");next.save(c);
            MiniWidget stored=MiniWidget.read(c);
            check(stored.scope==MiniWidget.SELECTED&&stored.apps.equals(next.apps),"saved app selection");
            runOnMainSync(()->overlay.refresh(null));Thread.sleep(550);
            check(field(overlay,"root")==null,"filtered window hidden");
            runOnMainSync(()->overlay.refresh(next.bundle()));Thread.sleep(550);
            check(field(overlay,"root")!=null,"placement is available outside selected apps");
            p.edit().putBoolean("enabled",false).apply();inputs.clear();MiniWidget.includeSensors(c,inputs);
            check(inputs.isEmpty(),"disabled widget adds no polling");
            runOnMainSync(()->overlay.refresh(null));check(field(overlay,"root")==null,"disabled window removed");
            result.putString("result","PASS "+checks+" widget checks");
        }catch(Throwable failure){
            code=1;result.putString("failure",android.util.Log.getStackTraceString(failure));
        }finally{
            if(Build.HARDWARE.contains("ranchu")||Build.HARDWARE.contains("goldfish")){
                runOnMainSync(()->{if(overlay!=null)overlay.close();if(activity!=null)activity.finish();
                    restore(p,saved);I18n.language(c,language);ThemeSettings.mode(c,theme);VehicleDataAccess.get(c).setDemo(false);
                    c.getSharedPreferences("language",0).edit().commit();c.getSharedPreferences("theme",0).edit().commit();});
            }
        }
        finish(code,result);
    }
}
