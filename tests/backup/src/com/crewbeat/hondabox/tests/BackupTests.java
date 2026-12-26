package com.crewbeat.hondabox.tests;
import android.app.*;import android.content.*;import android.os.Bundle;import java.lang.reflect.*;import java.util.*;import org.json.*;
public final class BackupTests extends Instrumentation {
 int checks;void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
 Object call(Object target,String method,Class<?>[] types,Object... args)throws Exception{Method m=target.getClass().getDeclaredMethod(method,types);m.setAccessible(true);try{return m.invoke(target,args);}catch(InvocationTargetException e){throw (Exception)e.getCause();}}
 Object construct(Class<?> type,Class<?>[] types,Object...args)throws Exception{Constructor<?> c=type.getDeclaredConstructor(types);c.setAccessible(true);return c.newInstance(args);}
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 @Override public void onStart(){Bundle result=new Bundle();try{Context c=new ContextWrapper(getTargetContext()){
 @Override public Context getApplicationContext(){return this;}
 @Override public android.content.pm.ApplicationInfo getApplicationInfo(){android.content.pm.ApplicationInfo info=new android.content.pm.ApplicationInfo(super.getApplicationInfo());info.dataDir=new java.io.File(getCacheDir(),"backup-tests").getPath();return info;}
 @Override public java.io.File getDatabasePath(String name){java.io.File file=new java.io.File(getApplicationInfo().dataDir+"/databases",name);file.getParentFile().mkdirs();return file;}
 @Override public SharedPreferences getSharedPreferences(String name,int mode){java.io.File marker=new java.io.File(getApplicationInfo().dataDir+"/shared_prefs",name+".xml");marker.getParentFile().mkdirs();try{marker.createNewFile();}catch(Exception e){throw new RuntimeException(e);}return super.getSharedPreferences("backup-test-"+name,mode);}
 };android.database.sqlite.SQLiteDatabase.deleteDatabase(c.getDatabasePath("trip-history.db"));ClassLoader loader=getTargetContext().getClassLoader();Class<?> storeType=loader.loadClass("com.crewbeat.obd.android.TripHistoryStore"),tripType=loader.loadClass("com.crewbeat.obd.CalculationEngine$Trip"),api=loader.loadClass("com.crewbeat.vehicle.api.VehicleDataClient");Object store=construct(storeType,new Class[]{Context.class},c);
 Class<?> pointType=loader.loadClass("com.crewbeat.vehicle.api.VehicleDataClient$TrackPoint");Object point=construct(pointType,new Class[]{long.class,double.class,double.class,boolean.class,String.class,String.class,Double[].class},1700000000000L,53.0,83.0,false,"GPS","L/100 km",new Double[]{100.,5.,60.,8.,4.8,1800.,82.,null,100.});call(store,"recordTrack",new Class[]{long.class,pointType},1000L,point);call(store,"recordTrack",new Class[]{long.class,pointType},6000L,point);check(((List<?>)call(store,"track",new Class[]{String.class,String.class},"CURRENT","")).size()==1,"track points within ten seconds are skipped");call(store,"recordTrack",new Class[]{long.class,pointType},11000L,point);
 for(int i=1;i<=6;i++){Object trip=tripType.newInstance();tripType.getMethod("restore",double[].class).invoke(trip,(Object)new double[]{i,60,50,10,.1,60,i,40});call(store,"add",new Class[]{String.class,tripType},"CURRENT",trip);}check(((List<?>)call(store,"list",new Class[]{String.class},"CURRENT")).size()==6,"SQLite retains more than three");Object fullRecord=((List<?>)call(store,"list",new Class[]{String.class},"CURRENT")).get(0);check(fullRecord.getClass().getField("seconds").getDouble(fullRecord)==60,"archive duration preserved");check(fullRecord.getClass().getField("maxSpeed").getDouble(fullRecord)==40,"archive max speed preserved");Object oldest=((List<?>)call(store,"list",new Class[]{String.class},"CURRENT")).get(5);String archivedId=(String)oldest.getClass().getField("id").get(oldest);List<?> archivedTrack=(List<?>)call(store,"track",new Class[]{String.class,String.class},"CURRENT",archivedId);check(archivedTrack.size()==2,"track linked to exact trip ID");check(((List<?>)call(store,"track",new Class[]{String.class,String.class},"CURRENT","")).isEmpty(),"archiving starts a new current track");check(((List<?>)call(store,"track",new Class[]{String.class,String.class},"A","")).size()==2,"Trip A retains its active points");check(pointType.getField("torque").get(archivedTrack.get(0))==null,"missing torque preserved as null");check(pointType.getField("coolant").get(archivedTrack.get(0)).equals(82.),"coolant preserved");String history=(String)call(store,"backup",new Class[]{});check((Integer)call(store,"validate",new Class[]{String.class},history)==6,"history validates");
 JSONObject orphan=new JSONObject(history);orphan.getJSONArray("trackPoints").getJSONObject(0).put("history","missing-record");try{call(store,"restore",new Class[]{String.class},orphan.toString());throw new AssertionError("orphan route accepted");}catch(IllegalArgumentException expected){checks++;}
 JSONObject bad=new JSONObject(history);bad.getJSONArray("records").getJSONObject(1).put("distance",-1);try{call(store,"restore",new Class[]{String.class},bad.toString());throw new AssertionError("invalid accepted");}catch(IllegalArgumentException expected){checks++;}check(((List<?>)call(store,"list",new Class[]{String.class},"CURRENT")).size()==6,"invalid restore preserves data");call(store,"clear",new Class[]{String.class},"CURRENT");call(store,"restore",new Class[]{String.class},history);check(((List<?>)call(store,"list",new Class[]{String.class},"CURRENT")).size()==6,"SQLite roundtrip");check(((List<?>)call(store,"track",new Class[]{String.class,String.class},"CURRENT",archivedId)).size()==2,"route and telemetry restore with trip");((android.database.sqlite.SQLiteOpenHelper)store).close();store=construct(storeType,new Class[]{Context.class},c);check(((List<?>)call(store,"list",new Class[]{String.class},"CURRENT")).size()==6,"SQLite reopen");check(((List<?>)call(store,"track",new Class[]{String.class,String.class},"CURRENT",archivedId)).size()==2,"route survives database reopen");final Object db=store;
 Object client=Proxy.newProxyInstance(loader,new Class[]{api},(proxy,method,args)->{switch(method.getName()){
 case "readTripArchive":return call(db,"readArchive",new Class[]{java.io.File.class,boolean.class},args);
 case "writeTripHistory":call(db,"writeHistory",new Class[]{java.io.Writer.class},args);return null;
 case "backupTripHistory":return call(db,"backup",new Class[]{});case "validateTripHistoryBackup":return call(db,"validate",new Class[]{String.class},args[0]);case "restoreTripHistory":call(db,"restore",new Class[]{String.class},args[0]);return null;default:throw new UnsupportedOperationException(method.getName());}});
 SharedPreferences prefs=c.getSharedPreferences("test_settings",0);prefs.edit().clear().putString("service","records").putInt("interval",10000).putLong("date",1234567890123L).putFloat("factor",1.125f).putBoolean("enabled",true).putStringSet("fields",new HashSet<>(Arrays.asList("one","two"))).commit();Class<?> backupType=loader.loadClass("com.crewbeat.hondabox.AppDataBackup");Object backup=construct(backupType,new Class[]{Context.class,api},c,client);String[] climateKeys={"climate","climateStrip","climateStripAlwaysAutoHide","climateStripExpandButton","climateStripButtonAutoHide","climateStripExtendNavigation","climateStripCollapsed"};SharedPreferences climate=c.getSharedPreferences("overlay",0);SharedPreferences.Editor climateEdit=climate.edit().clear();for(int i=0;i<climateKeys.length;i++)climateEdit.putBoolean(climateKeys[i],i%2==0);climateEdit.commit();String json=(String)call(backup,"exportData",new Class[]{});call(backup,"validate",new Class[]{String.class},json);prefs.edit().clear().putString("extra","remove").commit();climate.edit().clear().commit();call(backup,"restore",new Class[]{String.class},json);for(int i=0;i<climateKeys.length;i++)check(climate.contains(climateKeys[i])&&climate.getBoolean(climateKeys[i],i%2!=0)==(i%2==0),"climate setting restored: "+climateKeys[i]);check(prefs.getInt("interval",0)==10000,"int restored");check(prefs.getLong("date",0)==1234567890123L,"long restored");check(prefs.getFloat("factor",0)==1.125f,"float restored");check(prefs.getBoolean("enabled",false),"bool restored");check(prefs.getString("service","").equals("records"),"string restored");check(prefs.getStringSet("fields",Collections.emptySet()).size()==2,"set restored");check(!prefs.contains("extra"),"replacement removes obsolete setting");
 JSONObject newer=new JSONObject(json).put("version",99);try{call(backup,"restore",new Class[]{String.class},newer.toString());throw new AssertionError("new format accepted");}catch(IllegalArgumentException expected){checks++;}check(prefs.getInt("interval",0)==10000,"newer format leaves data unchanged");JSONObject malformed=new JSONObject(json);malformed.getJSONObject("preferences").getJSONObject("test_settings").getJSONObject("enabled").put("value","false");try{call(backup,"validate",new Class[]{String.class},malformed.toString());throw new AssertionError("wrong type accepted");}catch(IllegalArgumentException expected){checks++;}
 // Exercise the file path used by Settings, including rollback and imports above the old limit.
 java.io.File file=java.io.File.createTempFile("archive-test-",".json",c.getCacheDir());
 try{
  Class<?>[] arg={java.io.File.class};
  try(java.io.FileOutputStream stream=new java.io.FileOutputStream(file)){stream.write(json.getBytes("UTF-8"));}
  check(((Integer)call(backup,"inspect",arg,file))==6,"Beta 20 backup accepted");
  JSONObject broken=new JSONObject(json);
  broken.getJSONObject("tripHistory").getJSONArray("records").getJSONObject(1).put("distance",-1);
  try(java.io.FileOutputStream stream=new java.io.FileOutputStream(file)){stream.write(broken.toString().getBytes("UTF-8"));}
  prefs.edit().putInt("interval",555).commit();
  try{call(backup,"restoreFile",arg,file);throw new AssertionError("bad stream accepted");}catch(IllegalArgumentException expected){checks++;}
  check(prefs.getInt("interval",0)==555,"rollback settings");
  check(((List<?>)call(store,"list",new Class[]{String.class},"CURRENT")).size()==6,"rollback SQLite");
  SharedPreferences sessions=c.getSharedPreferences("obd-sessions-v1",0),scans=c.getSharedPreferences("fault-scans-v1",0);
  String session=new JSONObject().put("at",1710001000000L).put("link","Classic").toString();
  String scan=new JSONObject().put("at",1710001000000L).put("kind","before").put("km",185020).toString();
  sessions.edit().putString("synthetic",session).commit();
  scans.edit().putString("synthetic",scan).commit();
  SharedPreferences refills=c.getSharedPreferences("fuel-journal-v1",0);
  JSONObject receipt=new JSONObject().put("at",1730000000000L).put("litres",25.8).put("km",185000)
      .put("full",true).put("station","АЗС 5").put("price",62.4).put("currency","RUB");
  refills.edit().clear().putString("synthetic",receipt.toString()).commit();
  JSONObject invalid=new JSONObject((String)call(backup,"exportData",new Class[]{}));
  invalid.getJSONObject("preferences").getJSONObject("fuel-journal-v1").getJSONObject("synthetic")
      .put("value",new JSONObject(receipt.toString()).put("litres",-5).toString());
  try{call(backup,"validate",new Class[]{String.class},invalid.toString());throw new AssertionError("invalid refill accepted");}
  catch(IllegalArgumentException expected){checks++;}
  android.database.sqlite.SQLiteDatabase sql=((android.database.sqlite.SQLiteOpenHelper)store).getWritableDatabase();
  sql.execSQL("WITH RECURSIVE sequence(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM sequence WHERE n<115000) "+
      "INSERT INTO track_points(trip,history,at,lat,lon,segment,source,unit,altitude,accuracy,speed,instantFuel,fuelRate,rpm,coolant,torque,estimatedTorque) "+
      "SELECT 'A','',1710000000000+10000*n,53.123456,82.654321,0,'OBD 18DAF111 synthetic test sample','L/100 km',150.125,10,52,10.4567890123,6.12567890123,1212.25,86,NULL,NULL FROM sequence");
  call(backup,"saveVerified",arg,file);
  result.putLong("backupBytes",file.length());
  check(file.length()>32L*1024*1024,"fixture exceeds earlier size cap");
  sql.execSQL("DELETE FROM track_points");
  prefs.edit().putInt("interval",888).commit();
  refills.edit().clear().commit();
  sessions.edit().clear().commit();
  scans.edit().clear().commit();
  call(backup,"restoreFile",arg,file);
  check(prefs.getInt("interval",0)==555,"large preferences restore");
  check(receipt.toString().equals(refills.getString("synthetic","")),"refill, odometer, price and station restored");
  check(session.equals(sessions.getString("synthetic","")),"OBD history restored");
  check(scan.equals(scans.getString("synthetic","")),"pre-clear history restored");
  getTargetContext().deleteSharedPreferences("backup-test-obd-sessions-v1");
  getTargetContext().deleteSharedPreferences("backup-test-fault-scans-v1");
  getTargetContext().deleteSharedPreferences("backup-test-fuel-journal-v1");
  check(android.database.DatabaseUtils.longForQuery(sql,"SELECT COUNT(*) FROM track_points WHERE at>=1710000000000",null)==115000,"all large route points restored");
  Class<?>[] routeArgs={String.class,String.class};
  List<?> preview=(List<?>)call(store,"track",routeArgs,"A","");
  check(preview.size()<=4000&&preview.size()>1000,"large preview bounded");
  check(preview==call(store,"track",routeArgs,"A",""),"unchanged points reused");
  Object newerPoint=construct(pointType,new Class[]{long.class,double.class,double.class,boolean.class,String.class,String.class,Double[].class},1790000000000L,53.0,83.0,false,"GPS","L/h",new Double[]{100.,5.,0.,1.,1.,750.,82.,null,null});
  call(store,"recordTrack",new Class[]{long.class,pointType},50000L,newerPoint);
  List<?> appended=(List<?>)call(store,"track",routeArgs,"A","");
  check(appended.size()==preview.size()+1&&appended.get(0)==preview.get(0),"append reuses preview");
 }finally{file.delete();}
 ((android.database.sqlite.SQLiteOpenHelper)store).close();android.database.sqlite.SQLiteDatabase.deleteDatabase(c.getDatabasePath("trip-history.db"));android.database.sqlite.SQLiteDatabase legacy=android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(c.getDatabasePath("trip-history.db"),null);legacy.execSQL("CREATE TABLE trips (id TEXT PRIMARY KEY,trip TEXT NOT NULL,ended INTEGER NOT NULL,distance REAL NOT NULL,seconds REAL NOT NULL,moving REAL NOT NULL,idle REAL NOT NULL,fuel REAL NOT NULL,fuelSeconds REAL NOT NULL,fuelDistance REAL NOT NULL,maxSpeed REAL NOT NULL)");legacy.execSQL("INSERT INTO trips VALUES('old','A',1700000000000,1,60,60,0,0.1,60,1,60)");legacy.setVersion(1);legacy.close();Object upgraded=construct(storeType,new Class[]{Context.class},c);check(((android.database.sqlite.SQLiteOpenHelper)upgraded).getReadableDatabase().getVersion()==2,"track schema upgrade runs");check(((List<?>)call(upgraded,"list",new Class[]{String.class},"A")).size()==1,"schema upgrade preserves old trip statistics");check(((List<?>)call(upgraded,"track",new Class[]{String.class,String.class},"A","old")).isEmpty(),"old trips have no invented track");((android.database.sqlite.SQLiteOpenHelper)upgraded).close();Class<?> layout=loader.loadClass("com.crewbeat.hondabox.TripCardLayout");Method visible=layout.getDeclaredMethod("visible",Context.class);visible.setAccessible(true);SharedPreferences layoutPrefs=c.getSharedPreferences("trip-card-layout",0);layoutPrefs.edit().clear().commit();check(((List<?>)visible.invoke(null,c)).size()==12,"trip defaults contain only twelve trip metrics");layoutPrefs.edit().putString("order","fuel|speed|distance|fuel").putStringSet("hidden",new HashSet<>(Arrays.asList("distance"))).commit();List<?> fields=(List<?>)visible.invoke(null,c);check(fields.get(0).equals("fuel"),"trip order persisted");check(!fields.contains("distance")&&!fields.contains("speed"),"hidden and non-trip values excluded");layoutPrefs.edit().clear().commit();check(((List<?>)visible.invoke(null,c)).get(0).equals("distance"),"trip defaults restored");getTargetContext().deleteSharedPreferences("backup-test-trip-card-layout");getTargetContext().deleteSharedPreferences("backup-test-test_settings");getTargetContext().deleteSharedPreferences("backup-test-overlay");result.putString("result","PASS: "+checks+" SQLite and backup checks");finish(Activity.RESULT_OK,result);
 }catch(Throwable e){result.putString("error",android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}}
}
