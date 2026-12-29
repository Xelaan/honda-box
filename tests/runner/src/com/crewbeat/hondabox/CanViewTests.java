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
            check(runs.get(runs.size()-1).readings.size()==41,"all demo fields");
            runOnMainSync(()->{
                check(!find("can-export").isEnabled(),"no demo export");
                check(((TextView)find("can-value-odometer")).getText().toString().contains("120864"),"odometer");
                find("obd-page-10").requestRectangleOnScreen(new android.graphics.Rect(0,0,50,70),true);
            });
            preview("can-ru");
            tap("can-tab-1");tap("can-tab-2");
            tap("can-refresh");
            runOnMainSync(()->check(((TextView)find("can-value-lights")).getText().toString().equals("Ближний"),"lights updated"));
            preview("can-body-ru");
            tap("can-card-lights");
            runOnMainSync(()->check(!style().dialogs.isEmpty(),"details"));
            preview("can-details-ru");
            runOnMainSync(()->style().close());
            waitForIdleSync();
            tap("can-tab-3");
            preview("can-fuel-ru");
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
            for(int i=0;i<8;i++)tap("can-refresh");
            check(client.canCaptures().size()==8,"bounded recent history");
            tap("can-interval");tap("can-interval-60");
            tap("obd-page-0");
            check(!client.requestCanCapture(),"only on CAN page");
            runOnMainSync(()->activity.finish());waitForIdleSync();
            open("en",ThemeSettings.DAY);
            runOnMainSync(()->check(!find("can-interval").isSelected(),"interval not persisted"));
            tap("can-tab-1");preview("can-drive-en");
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
