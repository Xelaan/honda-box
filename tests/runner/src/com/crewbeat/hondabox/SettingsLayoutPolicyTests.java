package com.crewbeat.hondabox;
import android.app.Instrumentation;import android.os.Bundle;
public final class SettingsLayoutPolicyTests extends Instrumentation {
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 @Override public void onStart(){Bundle out=new Bundle();int code=0;try{
  if(!SettingsSectionArt.fits(1280,480)||!SettingsSectionArt.fits(2400,896))throw new AssertionError("ultrawide artwork missing");
  if(SettingsSectionArt.fits(1280,800)||SettingsSectionArt.fits(960,360)||SettingsSectionArt.fits(480,1280)||SettingsSectionArt.fits(1280,0))throw new AssertionError("ordinary or narrow screens reserve artwork space");
  int width=SettingsSectionArt.widthDp(1280,480);if(width<200||width>260)throw new AssertionError("illustration rail width");out.putString("result","PASS: 7 ultrawide layout policy checks");
 }catch(Throwable e){code=1;out.putString("failure",e.toString());}finish(code,out);}
}
