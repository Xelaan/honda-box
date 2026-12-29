package com.crewbeat.hondabox;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.os.*;
import android.view.*;
import android.widget.TextView;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.io.*;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

/** Manual refresh only. Exercise the real Android provider with synthetic CAN frames. */
public final class CanViewTests extends Instrumentation {
    private CarInfoActivity activity;
    private VehicleDataClient client;
    private int checks;
    private boolean previews;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);previews=b!=null&&"true".equals(b.getString("previews"));start();
    }
    private void check(boolean ok,String message){
        if(!ok)throw new AssertionError(message);
        checks++;
    }
    private DuduSettingsUi style(){
        try{
            Field f=CarInfoActivity.class.getDeclaredField("style");f.setAccessible(true);
            return (DuduSettingsUi)f.get(activity);
        }catch(Exception e){throw new AssertionError(e);}
    }
    private CanView panel(){
        try{
            Field f=CarInfoActivity.class.getDeclaredField("can");f.setAccessible(true);
            return (CanView)f.get(activity);
        }catch(Exception e){throw new AssertionError(e);}
    }
    private View find(String tag){
        List<Dialog> dialogs=style().dialogs;
        Window root=dialogs.isEmpty()?activity.getWindow():dialogs.get(dialogs.size()-1).getWindow();
        View v=root.getDecorView().findViewWithTag(tag);
        check(v!=null,"missing "+tag);return v;
    }
    private void checkControls(String mode,String turn,String parkingBrake,String ac,String main){
        runOnMainSync(()->{
            check(mode.contentEquals(((TextView)find("can-value-wipers")).getText()),"wiper mode "+mode);
            for(String id:new String[]{"wipers","turns","handbrake","ac","cruise_main"})
                check(find("can-card-"+id).getContentDescription().toString().contains("Проверено"),"verified "+id);
            check(find("can-card-cruise_button").getContentDescription().toString().contains("Вероятно"),"cruise buttons unverified");
            check(ac.contentEquals(((TextView)find("can-value-ac")).getText()),"compressor "+ac);
            check(main.contentEquals(((TextView)find("can-value-cruise_main")).getText()),"cruise main "+main);
            check(parkingBrake.contentEquals(((TextView)find("can-value-handbrake")).getText()),"parking brake "+parkingBrake);
            check(turn.contentEquals(((TextView)find("can-value-turns")).getText()),"turn signal "+turn);
        });
    }
    private void checkFrontFog(String value){
        runOnMainSync(()->{
            check(value.contentEquals(((TextView)find("can-value-front_fog")).getText()),"front fog "+value);
            check(find("can-card-front_fog").getContentDescription().toString().contains("Вероятно · 0x374"),
                    "front fog confidence and source");
        });
    }
    private void checkConfidence(){
        runOnMainSync(()->{
            android.widget.ListView list=panel().list;
            for(int i=0;i<list.getCount();i++){
                ViewGroup row=(ViewGroup)list.getAdapter().getView(i,null,list);
                for(int j=0;j<row.getChildCount();j++){
                    View card=row.getChildAt(j);
                    if(card.getTag()==null)continue;
                    String id=card.getTag().toString().substring("can-card-".length());
                    boolean likely=Arrays.asList("cruise_button","wheels_moving","dash_fine","rolling_distance","hazards","front_fog").contains(id);
                    boolean candidate=Arrays.asList("vtec","pressure_raw","washer_low",
                            "steering_rate","eps_raw","cruise_active",
                            "trunk","instant","instant_raw").contains(id);
                    String expected=likely?"Вероятно":candidate?"Проверить":"Проверено";
                    check(card.getContentDescription().toString().contains(expected+" · "),id+" "+expected);
                    if(id.equals("alert_raw"))
                        check(card.getContentDescription().toString().contains("Двери закрыты"),"closed doors in cluster");
                    if(id.equals("illumination_raw"))
                        check(card.getContentDescription().toString().contains("21 / 150"),"cluster brightness scale");
                }
            }
        });
    }
    private void checkComparisonExport(VehicleDataClient.CanCapture demo)throws Exception{
        VehicleDataClient.FuelResult monitor=new VehicleDataClient.FuelResult(
                VehicleDataClient.FuelTest.PASSIVE_CAN_11,VehicleDataClient.FuelOutcome.CAPTURED,
                "","fixture","raw","","",0,false,java.util.Collections.emptyList());
        VehicleDataClient.CanCapture first=new VehicleDataClient.CanCapture(100,monitor,2,1,
                java.util.Collections.emptyMap(),null,Arrays.asList(new VehicleDataClient.CanByte(0x405,5,1,255)),"doors");
        VehicleDataClient.CanCapture second=new VehicleDataClient.CanCapture(200,monitor,2,1,
                java.util.Collections.emptyMap(),null,Arrays.asList(new VehicleDataClient.CanByte(0x405,5,32,254)),"doors");
        org.json.JSONArray out=ObdDiagnostics.canSnapshots(Arrays.asList(first,demo,second));
        check(out.length()==2&&!out.getJSONObject(0).has("stableChanges"),"skip demo and no first comparison");
        org.json.JSONObject item=out.getJSONObject(1);
        check(item.getString("comparisonTest").equals("doors")&&item.getLong("comparedToMs")==100
                &&item.getString("raw").equals("raw"),"comparison metadata and raw preserved");
        org.json.JSONObject change=item.getJSONArray("stableChanges").getJSONObject(0);
        check(change.getString("id").equals("405")&&change.getInt("byte")==5&&change.getInt("changedMask")==32
                &&change.getInt("from")==1&&change.getInt("to")==32,"export only stable changed bits");
    }
    private void tap(String tag){
        runOnMainSync(()->{View v=find(tag);check(v.isEnabled()&&v.performClick(),"tap "+tag);});
        waitForIdleSync();
    }
    private void preview(String file)throws Exception{
        if(!previews)return;
        SystemClock.sleep(380);
        Bitmap image=getUiAutomation().takeScreenshot();
        try(FileOutputStream out=new FileOutputStream(new File(getTargetContext().getExternalFilesDir(null),file+".png"))){
            image.compress(Bitmap.CompressFormat.PNG,100,out);
        }finally{image.recycle();}
    }
    private void open(String lang,String mode){
        Context c=getTargetContext();
        runOnMainSync(()->{I18n.language(c,lang);ThemeSettings.mode(c,mode);});
        activity=(CarInfoActivity)startActivitySync(new Intent(c,CarInfoActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        waitForIdleSync();
        tap("obd-page-10");
    }
    @Override public void onStart(){
        Context c=getTargetContext(); Bundle result=new Bundle();
        String lang=I18n.language(c),mode=ThemeSettings.mode(c);
        boolean demo=false;int code=Activity.RESULT_CANCELED;
        try{
            check(Build.HARDWARE.contains("ranchu")||Build.HARDWARE.contains("goldfish"),"emulator only");
            check("1 / 150".equals(CanView.brightnessLevel(1))&&"150 / 150".equals(CanView.brightnessLevel(150)),
                    "inclusive cluster brightness limits");
            check(CanView.brightnessLevel(0)==null&&CanView.brightnessLevel(151)==null&&CanView.brightnessLevel(255)==null,
                    "unverified brightness codes stay raw");
            client=VehicleDataAccess.get(c);
            demo=client.snapshot().demo;
            client.setDemo(true);
            check(!client.requestCanCapture(),"hidden page");
            open("ru",ThemeSettings.NIGHT);
            int size=client.canCaptures().size();
            SystemClock.sleep(700);
            check(size==client.canCaptures().size(),"no automatic capture");
            tap("can-refresh");
            List<VehicleDataClient.CanCapture> runs=client.canCaptures();
            check(runs.size()==Math.min(8,size+1),"single capture");
            check(runs.get(runs.size()-1).readings.size()==60,"all demo fields");
            runOnMainSync(()->{
                check(!find("can-export").isEnabled(),"no demo export");
                check(((TextView)find("can-value-odometer")).getText().toString().contains("120864"),"odometer");
                find("obd-page-10").requestRectangleOnScreen(new android.graphics.Rect(0,0,50,70),true);
            });
            preview("can-ru");
            checkConfidence();
            tap("can-tab-1");checkConfidence();
            preview("can-steering-ru");
            tap("can-tab-2");checkConfidence();
            checkFrontFog("Выкл.");
            checkControls("AUTO","Выкл.","Выкл.","Выкл.","Вкл.");
            tap("can-refresh");
            runOnMainSync(()->check(((TextView)find("can-value-lights")).getText().toString().equals("Ближний"),"lights updated"));
            checkFrontFog("Вкл.");
            checkControls("LO","Левый","Вкл.","Вкл.","Вкл.");
            preview("can-body-ru");
            tap("can-card-front_fog");preview("can-front-fog-ru");
            runOnMainSync(()->style().close());waitForIdleSync();
            tap("can-card-lights");
            runOnMainSync(()->check(!style().dialogs.isEmpty(),"details"));
            preview("can-details-ru");
            runOnMainSync(()->style().close());
            waitForIdleSync();
            runOnMainSync(()->panel().list.setSelection(panel().list.getCount()-1));
            waitForIdleSync();
            runOnMainSync(()->{
                check("Открыта".contentEquals(((TextView)find("can-value-door_fl")).getText()),"front left door open");
                for(String id:new String[]{"door_fr","door_rl","door_rr"})
                    check("Закрыта".contentEquals(((TextView)find("can-value-"+id)).getText()),id+" still closed");
            });
            preview("can-body-doors-ru");
            tap("can-tab-0");
            runOnMainSync(()->panel().list.setSelection(panel().list.getCount()-1));
            waitForIdleSync();
            runOnMainSync(()->{
                check("Открыта дверь".contentEquals(((TextView)find("can-value-alert_raw")).getText()),"any door open");
                check(find("can-card-alert_raw").getContentDescription().toString().contains("Проверено"),"door alert verified");
                for(int other:new int[]{1,0x25,0x87,0xA3,0xFF})
                    check(panel().clusterDoorStatus(other)==null,"unmapped cluster alert "+other);
            });
            preview("can-doors-ru");
            tap("can-tab-3");
            checkConfidence();preview("can-fuel-ru");
            org.json.JSONObject report=ObdDiagnostics.export(c);
            check(report.getJSONArray("canSnapshots").length()==0,"synthetic snapshots excluded");
            check(report.getBoolean("usbHostDeclared")==c.getPackageManager().hasSystemFeature(
                    android.content.pm.PackageManager.FEATURE_USB_HOST),"USB host capability");
            tap("can-interval");preview("can-interval-ru");tap("can-interval-30");
            SystemClock.sleep(600);
            runOnMainSync(()->{
                check(find("can-interval").isSelected(),"timer enabled");
                long now=SystemClock.elapsedRealtime();
                panel().update(client.snapshot(),now+25000);
                check(client.canCaptures().size()==2,"not due");
                panel().update(client.snapshot(),now+31000);
                check(client.canCaptures().size()==3,"one capture on deadline");
                panel().update(client.snapshot(),now+31500);
                check(client.canCaptures().size()==3,"no duplicate");
            });
            tap("can-interval");tap("can-interval-0");
            runOnMainSync(()->{
                panel().update(client.snapshot(),SystemClock.elapsedRealtime()+120000);
                check(client.canCaptures().size()==3&&!find("can-interval").isSelected(),"manual again");
            });
            tap("can-tab-2");
            checkFrontFog("Выкл.");
            checkControls("HI","Правый","Выкл.","Вкл.","Выкл.");
            tap("can-card-wipers");preview("can-wipers-ru");
            runOnMainSync(()->style().close());waitForIdleSync();
            tap("can-tab-4");preview("can-compare-ru");
            runOnMainSync(()->{
                String doors=find("can-card-doors").getContentDescription().toString();
                check(doors.contains("0x374 · 0x405"),"door comparison includes cluster alert and body flags");
                check("Изменено байтов · 5".contentEquals(((TextView)find("can-value-doors")).getText()),
                        "cluster code, front fog and three changed body bytes");
                check(find("can-card-front_fog").getContentDescription().toString().contains("0x374"),
                        "front fog comparison includes candidate frame");
            });
            tap("can-card-doors");preview("can-compare-details-ru");
            tap("can-labeled-capture");
            runs=client.canCaptures();
            checkComparisonExport(runs.get(3));
            check(runs.size()==4&&"doors".equals(runs.get(3).label),"tagged capture");
            check(runs.get(3).canCompare(runs.get(2),0x405),"same cluster signal available");
            check(!runs.get(3).changesSince(runs.get(2)).isEmpty(),"stable changes available");
            runOnMainSync(()->check(style().dialogs.isEmpty(),"capture closes details"));
            tap("can-refresh");
            check("".equals(client.canCaptures().get(4).label),"manual capture resets label");
            for(int i=0;i<8;i++)tap("can-refresh");
            check(client.canCaptures().size()==8,"bounded recent history");
            tap("can-interval");tap("can-interval-60");
            tap("obd-page-0");
            check(!client.requestCanCapture(),"only on CAN page");
            runOnMainSync(()->activity.finish());waitForIdleSync();
            open("en",ThemeSettings.DAY);
            runOnMainSync(()->check(!find("can-interval").isSelected(),"interval not persisted"));
            tap("can-tab-1");preview("can-drive-en");
            runOnMainSync(()->panel().list.setSelection(panel().list.getCount()-1));
            waitForIdleSync();
            runOnMainSync(()->check(find("can-card-reverse").getContentDescription().toString().contains("Verified"),
                    "reverse signal verified independently of selector"));
            tap("can-tab-2");
            runOnMainSync(()->check(find("can-card-front_fog").getContentDescription().toString()
                    .contains("Front fog lights, Off, Likely · 0x374"),"English front fog card"));
            check(client.canCaptures().size()==8,"last snapshot retained");
            result.putString("passed",checks+" CAN checks");code=Activity.RESULT_OK;
        }catch(Throwable error){
            result.putString("error",android.util.Log.getStackTraceString(error));
        }finally{
            if(activity!=null)runOnMainSync(()->{style().close();activity.finish();});
            if(client!=null&&!demo)client.setDemo(false);
            runOnMainSync(()->{I18n.language(c,lang);ThemeSettings.mode(c,mode);});
            finish(code,result);
        }
    }
}
