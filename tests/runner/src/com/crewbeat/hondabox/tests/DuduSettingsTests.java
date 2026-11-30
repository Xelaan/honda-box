package com.crewbeat.hondabox.tests;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.crewbeat.hondabox.*;
import java.util.*;

/** Real settings navigation, persistent preferences, dependencies and help; emulator only. */
public final class DuduSettingsTests extends Instrumentation {
    private SettingsActivity activity;private int checks;private boolean headerArtwork;
    @Override public void onCreate(Bundle b){super.onCreate(b);headerArtwork=b!=null&&"true".equals(b.getString("headerArtwork"));start();}
    private void check(boolean value,String text){checks++;if(!value)throw new AssertionError(text);}
    private void main(Runnable action){Throwable[] error={null};runOnMainSync(()->{try{action.run();}catch(Throwable e){error[0]=e;}});if(error[0]!=null)throw new AssertionError(error[0]);waitForIdleSync();}
    private void weights(View view){if(view instanceof TextView){TextView text=(TextView)view;check(!text.getPaint().isFakeBoldText()&&(text.getTypeface()==null||!text.getTypeface().isBold()),"regular font weight: "+text.getText());}if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)weights(group.getChildAt(i));}}
    private void cardHeights(View view){if(view.getTag() instanceof String&&((String)view.getTag()).startsWith("settings-open-"))check(view.getHeight()>=48*getTargetContext().getResources().getDisplayMetrics().density,"overview card has full height: "+view.getTag());if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)cardHeights(group.getChildAt(i));}}
    private void noScrollbars(View view){if(view instanceof ScrollView||view instanceof HorizontalScrollView)check(!view.isVerticalScrollBarEnabled()&&!view.isHorizontalScrollBarEnabled(),"settings scrollbars are hidden");if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)noScrollbars(group.getChildAt(i));}}
    private String textIn(View view){StringBuilder text=new StringBuilder();if(view instanceof TextView)text.append(((TextView)view).getText()).append('\n');if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)text.append(textIn(group.getChildAt(i)));}return text.toString();}
    private View root(){return activity.findViewById(android.R.id.content);}
    private Dialog dialog(){try{java.lang.reflect.Field f=SettingsActivity.class.getDeclaredField("detail");f.setAccessible(true);return (Dialog)f.get(activity);}catch(Exception e){throw new AssertionError(e);}}
    private Dialog topDialog(){try{java.lang.reflect.Field f=SettingsActivity.class.getDeclaredField("ui");f.setAccessible(true);Object ui=f.get(activity);f=ui.getClass().getDeclaredField("dialogs");f.setAccessible(true);java.util.List<?> dialogs=(java.util.List<?>)f.get(ui);return (Dialog)dialogs.get(dialogs.size()-1);}catch(Exception e){throw new AssertionError(e);}}
    private View dialogRoot(){return dialog().getWindow().getDecorView();}
    private void tap(View root,String tag){View v=root.findViewWithTag(tag);check(v!=null,"Control exists: "+tag);main(()->v.performClick());}
    private void open(String category,String key){if(dialog()!=null)main(()->dialog().dismiss());tap(root(),"settings-category-"+category);tap(root(),root().findViewWithTag("settings-open-"+key).isClickable()?"settings-open-"+key:"settings-card-help-"+key);check(dialog()!=null&&dialog().isShowing(),"dialog opens: "+key);check(dialogRoot().findViewWithTag("settings-backdrop")!=null,"explicit full-page backdrop: "+key);main(()->{weights(dialogRoot());noScrollbars(dialogRoot());});long focusedBy=SystemClock.uptimeMillis()+2000;while(!dialogRoot().hasWindowFocus()&&SystemClock.uptimeMillis()<focusedBy){android.view.accessibility.AccessibilityNodeInfo window=getUiAutomation().getRootInActiveWindow();if(window!=null&&window.getPackageName()!=null&&"com.android.systemui".contentEquals(window.getPackageName()))for(android.view.accessibility.AccessibilityNodeInfo button:window.findAccessibilityNodeInfosByText("Got it"))button.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);SystemClock.sleep(16);}check(dialogRoot().hasWindowFocus(),"dialog receives input focus: "+key);}
    private void image(String name)throws Exception{SystemClock.sleep(500);Bitmap image=getUiAutomation().takeScreenshot();try(java.io.OutputStream out=new java.io.FileOutputStream(new java.io.File(getTargetContext().getExternalFilesDir(null),name+".png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}image.recycle();}
    private void restore(SharedPreferences p,Map<String,?> values){SharedPreferences.Editor e=p.edit().clear();for(Map.Entry<String,?> item:values.entrySet()){Object v=item.getValue();String k=item.getKey();if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);else if(v instanceof String)e.putString(k,(String)v);else if(v instanceof Long)e.putLong(k,(Long)v);else if(v instanceof Integer)e.putInt(k,(Integer)v);}e.commit();}
    private void previewFooter(Dialog window,String extra){
        main(()->{View root=window.getWindow().getDecorView();Button preview=root.findViewWithTag("settings-preview-"+extra),close=root.findViewWithTag("settings-help-close");
            check(preview!=null&&close!=null,"preview and Close are present: "+extra);
            check(preview.getParent()==close.getParent()&&"settings-help-actions".equals(((View)preview.getParent()).getTag()),"preview and Close share the fixed footer: "+extra);
            check(preview.getText().toString().equals(I18n.t(R.string.settings_preview_overlay)),"short localized preview label: "+extra);
            ScrollView scroll=root.findViewWithTag("settings-dialog-scroll");check(scroll.findViewWithTag("settings-preview-"+extra)==null,"preview stays outside scrolling help text: "+extra);
            View footer=(View)preview.getParent();check(footer.getTop()>=scroll.getBottom()&&preview.getTop()==close.getTop(),"actions stay aligned below help: "+extra);
            check(footer.getHeight()>=48*getTargetContext().getResources().getDisplayMetrics().density,"footer actions keep full touch height: "+extra);
        });
    }
    private void newCardHelp(Context c,String language,String theme)throws Exception{
        String[][] routes={{"sound","players","players-enabled"},{"sound","aux-playback","aux-pause-android"},{"sound","track","track-enabled"},{"climate","climate-strip","climate-strip-enabled"},{"sound","source","source-enabled"}};
        for(String[] route:routes){if(dialog()!=null)main(()->dialog().dismiss());tap(root(),"settings-category-"+route[0]);tap(root(),"settings-card-help-"+route[1]);
            check(dialog()!=null&&dialog().isShowing(),"card question mark opens help: "+route[1]);check(dialogRoot().findViewWithTag("settings-help-text") instanceof TextView,"card help has its explanation: "+route[1]);check(dialogRoot().findViewWithTag(route[2])==null,"card help is separate from settings controls: "+route[1]);
            if(route[1].equals("track"))previewFooter(dialog(),"trackDemo");if(route[1].equals("climate-strip"))previewFooter(dialog(),"climateStripDemo");tap(dialogRoot(),"settings-help-close");
            open(route[0],route[1]);check(dialogRoot().findViewWithTag(route[2])!=null,"card body still opens settings: "+route[1]);main(()->dialog().dismiss());
        }
        open("sound","aux-playback");check(dialogRoot().findViewWithTag("aux-pause-android") instanceof CheckBox,"AUX pause uses a regular switch");main(()->dialog().dismiss());
        open("system","background");check(dialogRoot().findViewWithTag("background-autostart") instanceof CheckBox,"Start after boot uses a regular switch");boolean boot=BackgroundSettings.autoStart(c);tap(dialogRoot(),"background-autostart");check(BackgroundSettings.autoStart(c)!=boot,"boot switch persists");tap(dialogRoot(),"background-autostart");main(()->dialog().dismiss());
        open("system","stock");View controls=dialogRoot().findViewWithTag("stock-controls");check(controls!=null&&controls.getPaddingTop()==0&&controls.getPaddingLeft()==0,"stock controls use shared dialog spacing");
        CheckBox hide=dialogRoot().findViewWithTag("stock-hide");check(hide!=null&&hide.getHeight()>0,"stock hide switch has a visible card");check(dialogRoot().findViewWithTag("stock-connect") instanceof Button&&dialogRoot().findViewWithTag("stock-restore") instanceof Button,"stock access actions retained");
        image("settings-stock-new-"+language+"-"+theme);Dialog stock=dialog();tap(dialogRoot(),"settings-help-"+I18n.t(R.string.stock_setup));Dialog setup=topDialog();View setupRoot=setup.getWindow().getDecorView();
        View open=setupRoot.findViewWithTag("stock-open-shizuku"),close=setupRoot.findViewWithTag("settings-help-close");check(open!=null&&close!=null&&open.getParent()==close.getParent(),"Shizuku setup uses shared footer actions");image("settings-stock-help-new-"+language+"-"+theme);main(setup::dismiss);check(dialog()==stock&&stock.isShowing(),"Shizuku help returns to stock settings");main(()->dialog().dismiss());
        open("about","about");String about=textIn(dialogRoot());check(about.contains(I18n.t(R.string.settings_about_help)),"About description is directly in the window");check(dialogRoot().findViewWithTag("settings-help-Honda Box")==null,"About has no extra question-mark window");
        check(about.contains("© "+BuildInfo.DATE.substring(0,4)+" Alex Naymushin"),"About includes copyright year and author");check(((TextView)dialogRoot().findViewWithTag("settings-app-version")).getText().toString().contains(c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName),"About shows installed version");check(((TextView)dialogRoot().findViewWithTag("settings-build-date")).getText().toString().contains(BuildInfo.DATE),"About shows generated build date");image("settings-about-new-"+language+"-"+theme);main(()->dialog().dismiss());
    }
    private boolean singleValue(Context c,String key){switch(key){case "climate-large":return ClimateOverlay.enabled(c);case "volume":return VolumeOverlay.enabled(c);case "vehicle-menu":return CarMenuOverlay.enabled(c);default:return AccordCompatibility.enabled(c);}}
    private void directCards(Context c){
        String[][] cards={{"climate","climate-large","climateDemo"},{"sound","volume","demo"},{"vehicle","vehicle-menu","carMenuDemo"},{"vehicle","compatibility",""}};
        for(String[] route:cards){String category=route[0],key=route[1];tap(root(),"settings-category-"+category);
            View card=root().findViewWithTag("settings-open-"+key);check(!card.isClickable(),"single-setting card has no settings window: "+key);
            Button state=root().findViewWithTag("settings-toggle-"+key);boolean before=singleValue(c,key);check(state.isSelected()==before,"card button shows stored state: "+key);
            tap(root(),"settings-toggle-"+key);check(singleValue(c,key)!=before&&dialog()==null,"direct button persists without opening a window: "+key);
            state=root().findViewWithTag("settings-toggle-"+key);check(state.isSelected()!=before,"rebuilt button reflects changed state: "+key);
            tap(root(),"settings-toggle-"+key);check(singleValue(c,key)==before,"direct button can restore state: "+key);
            open(category,key);check(dialogRoot().findViewWithTag("settings-help-text") instanceof TextView,"question mark opens explanation: "+key);
            check(dialogRoot().findViewWithTag("settings-toggle-"+key)==null,"help window contains no duplicate toggle: "+key);
            if(!route[2].isEmpty())previewFooter(dialog(),route[2]);
            check(singleValue(c,key)==before,"opening help does not change state: "+key);tap(dialogRoot(),"settings-help-close");check(dialog()==null,"help returns to card: "+key);
        }
        tap(root(),"settings-category-climate");boolean compact=ClimateStripOverlay.enabled(c);tap(root(),"settings-toggle-climate-strip");check(ClimateStripOverlay.enabled(c)!=compact&&dialog()==null,"multi-setting card button toggles directly");
        open("climate","climate-strip");Button main=dialogRoot().findViewWithTag("climate-strip-enabled");check(main.isSelected()==!compact,"window master matches card button");
        tap(dialogRoot(),"climate-strip-enabled");check(ClimateStripOverlay.enabled(c)==compact,"window master persists");main(()->dialog().dismiss());
        check(((Button)root().findViewWithTag("settings-toggle-climate-strip")).isSelected()==compact,"card stays synchronized after window change");
    }
    @Override public void onStart(){Bundle result=new Bundle();int outcome=Activity.RESULT_OK;Context c=getTargetContext();Map<String,Map<String,?>> saved=new HashMap<>();
        if(!Build.HARDWARE.contains("ranchu")&&!Build.HARDWARE.contains("goldfish")){result.putString("failure","Emulator only");finish(1,result);return;}
        for(String p:new String[]{"overlay","theme","language","background"})saved.put(p,new HashMap<>(c.getSharedPreferences(p,0).getAll()));
        try{
            BackgroundSettings.stop(c);SystemClock.sleep(200);ProbeState.INSTANCE.newSession();ProbeState.INSTANCE.running(false);
            for(String theme:new String[]{ThemeSettings.DAY,ThemeSettings.NIGHT})for(String language:new String[]{"en","ru"}){
                main(()->{ThemeSettings.mode(c,theme);I18n.language(c,language);});activity=(SettingsActivity)startActivitySync(new Intent(c,SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();directCards(c);newCardHelp(c,language,theme);
                for(String cat:new String[]{"display","climate","sound","vehicle","system","about"}){tap(root(),"settings-category-"+cat);check(root().findViewWithTag("settings-back")==null,"section header contains no back button");main(()->{weights(root());noScrollbars(root());});image("settings-"+cat+"-"+language+"-"+theme);main(()->{cardHeights(root());View art=root().findViewWithTag("settings-section-art"),header=root().findViewWithTag("settings-header-art");if(headerArtwork){check(art==null&&header!=null&&header.getWidth()>0,"regular screen uses header artwork: "+cat);check(header.getRight()<=((View)header.getParent()).getWidth(),"header artwork stays inside header");}else{check(art!=null&&art.getWidth()>=160&&header==null,"ultrawide section illustration: "+cat);View center=root().findViewWithTag("settings-content");check(center.getRight()<=art.getLeft(),"artwork does not overlap settings cards");}});}
                open("climate","climate-strip");
                check(dialogRoot().findViewWithTag("settings-preview-climateStripDemo")==null,"compact preview is absent from the settings window");
                Dialog parent=dialog();tap(dialogRoot(),"settings-help-"+I18n.t(R.string.settings_compact_climate));Dialog help=topDialog();previewFooter(help,"climateStripDemo");check(help!=parent&&help.isShowing(),"question mark opens separate help");check(help.getWindow().getDecorView().findViewWithTag("settings-help-text")!=null,"help contains detailed explanation");check(help.getWindow().getDecorView().findViewWithTag("settings-help-close")!=null,"long help retains an explicit Close action");image("settings-help-"+language+"-"+theme);main(()->help.dismiss());check(dialog()==parent&&parent.isShowing(),"help closes back to the unchanged setting");
                image("settings-strip-"+language+"-"+theme);
                Button enabled=dialogRoot().findViewWithTag("climate-strip-enabled");if(!enabled.isSelected())tap(dialogRoot(),"climate-strip-enabled");
                tap(dialogRoot(),"climate-strip-enabled");check(!ClimateStripOverlay.enabled(c),"master persists off");
                CheckBox child=dialogRoot().findViewWithTag("climate-strip-expand");check(!child.isEnabled(),"dependent control disabled");tap(dialogRoot(),"climate-strip-enabled");check(ClimateStripOverlay.enabled(c),"master persists on");
                CheckBox expand=dialogRoot().findViewWithTag("climate-strip-expand");if(!expand.isChecked())tap(dialogRoot(),"climate-strip-expand");check(dialogRoot().findViewWithTag("climate-strip-button-hide").isEnabled(),"button hiding depends on expansion button");
                open("sound","aux-playback");boolean pause=AuxPlaybackSettings.pauseOnLeave(c);tap(dialogRoot(),"aux-pause-android");check(AuxPlaybackSettings.pauseOnLeave(c)!=pause,"AUX pause saved");tap(dialogRoot(),"aux-return-2");check(AuxPlaybackSettings.onReturn(c)==AuxPlaybackPolicy.ReturnAction.NOTHING,"AUX return saved");image("settings-aux-"+language+"-"+theme);
                open("sound","track");check(dialogRoot().findViewWithTag("android-metadata-access")!=null,"notification access action available");
                check(dialogRoot().findViewWithTag("settings-preview-trackDemo")==null,"track preview is absent from settings window");Dialog tracks=dialog();tap(dialogRoot(),"settings-help-"+I18n.t(R.string.track_popup));Dialog trackHelp=topDialog();previewFooter(trackHelp,"trackDemo");image("settings-track-help-"+language+"-"+theme);main(trackHelp::dismiss);check(dialog()==tracks&&tracks.isShowing(),"closing track help preserves settings window");
                open("about","hardware");String hardware=textIn(dialogRoot().findViewWithTag("supported-hardware-content"));for(String profile:new String[]{"6291908","15729093","15794629","9175479","3604932","6357444","12321220"})check(hardware.contains(profile),"documented hardware profile present: "+profile);check(dialogRoot().findViewWithTag("settings-help-close")!=null,"long hardware information has Close");image("settings-hardware-"+language+"-"+theme);
                main(()->dialog().dismiss());tap(root(),"settings-category-vehicle");boolean before=AccordCompatibility.enabled(c);tap(root(),"settings-toggle-compatibility");check(AccordCompatibility.enabled(c)!=before&&dialog()==null,"compatibility changes directly on its card");
                if(language.equals("en")){
                    String[][] details={{"display","theme"},{"display","accent"},{"climate","climate-large"},{"sound","volume"},{"sound","track"},{"sound","source"},{"sound","players"},{"system","permission"},{"system","background"},{"system","stock"},{"system","guides"},{"about","about"}};
                    for(String[] route:details){open(route[0],route[1]);image("settings-detail-"+route[1]+"-"+theme);check(dialogRoot().findViewWithTag("settings-dialog-done")==null,"ordinary settings need no Done action: "+route[1]);if(route[1].equals("volume"))check(dialogRoot().findViewWithTag("volume-pinned")==null,"retired keep-visible setting is absent");}
                }
                check(!ProbeState.INSTANCE.overlaySnapshot().running&&!ProbeState.INSTANCE.overlaySnapshot().commandBusy,"settings do not start service or send vehicle commands");
                main(()->{if(dialog()!=null)dialog().dismiss();});check(dialog()==null,"dialog dismissal returns to category");main(()->activity.finish());activity=null;
            }
            main(()->{I18n.language(c,"en");ThemeSettings.mode(c,ThemeSettings.DAY);});activity=(SettingsActivity)startActivitySync(new Intent(c,SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitForIdleSync();open("display","theme");tap(dialogRoot(),"settings-theme-1");check(ThemeSettings.NIGHT.equals(ThemeSettings.mode(c)),"night selection saved and dialog retained");check(dialog().isShowing(),"theme dialog remains open");tap(dialogRoot(),"settings-theme-0");
            open("display","language");tap(dialogRoot(),"settings-language-1");check("ru".equals(I18n.language(c)),"language saved");check(dialogRoot().findViewWithTag("settings-language-1").isSelected(),"language list selection highlighted");check(dialog().isShowing(),"language dialog remains open");tap(dialogRoot(),"settings-language-2");
            image("settings-language-list");open("display","accent");check(root().findViewWithTag("settings-accent-preview")!=null,"accent overview uses a swatch");tap(dialogRoot(),"settings-accent-2");check(ThemeSettings.accent(c)==AccentColors.PRESETS[2],"accent list saves chosen color");check(dialogRoot().findViewWithTag("settings-accent-2").isSelected(),"accent list checkmark tracks selection");image("settings-accent-list");tap(dialogRoot(),"settings-accent-0");
            open("sound","aux");tap(dialogRoot(),"aux-name-1");check(SourceSettings.auxName(c).equals("Android"),"source display name saved");
            int[] backdropOrigin=new int[2];main(()->dialogRoot().findViewWithTag("settings-backdrop").getLocationOnScreen(backdropOrigin));float tapX=backdropOrigin[0]+8,tapY=backdropOrigin[1]+8;
            long now=SystemClock.uptimeMillis();MotionEvent down=MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,tapX,tapY,0),up=MotionEvent.obtain(now,now+30,MotionEvent.ACTION_UP,tapX,tapY,0);getUiAutomation().injectInputEvent(down,true);getUiAutomation().injectInputEvent(up,true);down.recycle();up.recycle();waitForIdleSync();SystemClock.sleep(150);check(dialog()==null&&!activity.isFinishing(),"backdrop tap closes only the top window");open("sound","aux");sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);waitForIdleSync();long closedBy=SystemClock.uptimeMillis()+1500;while(dialog()!=null&&SystemClock.uptimeMillis()<closedBy)SystemClock.sleep(16);check(dialog()==null&&!activity.isFinishing(),"hardware back closes dialog first");sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);waitForIdleSync();check(activity.isFinishing(),"hardware back finishes settings");activity=null;
            result.putString("result","PASS: "+checks+" DUDU settings checks in EN/RU and light/dark; real preferences, dependent controls, navigation, no vehicle commands");
        }catch(Throwable e){outcome=1;result.putString("failure",android.util.Log.getStackTraceString(e));}
        finally{if(activity!=null)main(()->activity.finish());for(Map.Entry<String,Map<String,?>> entry:saved.entrySet())restore(c.getSharedPreferences(entry.getKey(),0),entry.getValue());ThemeSettings.languageChanged();I18n.init(c);ProbeState.INSTANCE.newSession();ProbeState.INSTANCE.running(false);}
        finish(outcome,result);
    }
}
