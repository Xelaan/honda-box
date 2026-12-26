package com.crewbeat.hondabox;
import android.content.*;import com.crewbeat.vehicle.api.VehicleDataClient;import org.json.*;import java.io.*;import android.util.JsonReader;import android.util.JsonToken;import java.util.*;
/** Versioned logical backup; SharedPreferences retain their original value types. */
final class AppDataBackup {
 static final int FORMAT_VERSION=1,DATA_VERSION=DataUpgrades.VERSION;
 private final Context context;private final VehicleDataClient client;
 AppDataBackup(Context c,VehicleDataClient client){context=c.getApplicationContext();this.client=client;}
 private Set<String> names(){Set<String> names=new TreeSet<>();File dir=new File(context.getApplicationInfo().dataDir,"shared_prefs");File[] files=dir.listFiles();if(files!=null)for(File f:files)if(f.getName().endsWith(".xml"))names.add(f.getName().substring(0,f.getName().length()-4));names.remove("data_schema");return names;}
 String exportData()throws JSONException{JSONObject history=new JSONObject(client.backupTripHistory());return settings().put("tripHistory",history).toString();}
 private JSONObject settings()throws JSONException{JSONObject preferences=new JSONObject();for(String name:names()){JSONObject values=new JSONObject();for(Map.Entry<String,?> entry:context.getSharedPreferences(name,0).getAll().entrySet()){Object value=entry.getValue();String type=value instanceof String?"string":value instanceof Boolean?"boolean":value instanceof Integer?"int":value instanceof Long?"long":value instanceof Float?"float":value instanceof Set?"strings":null;if(type==null)continue;values.put(entry.getKey(),new JSONObject().put("type",type).put("value",value instanceof Set?new JSONArray((Set<?>)value):value));}preferences.put(name,values);}return new JSONObject().put("format","honda-box-backup").put("version",FORMAT_VERSION).put("dataVersion",DATA_VERSION).put("appVersion",BuildInfo.DISPLAY_VERSION).put("createdAt",System.currentTimeMillis()).put("preferences",preferences);}
 // Future formats must migrate here, one version at a time, before validation/application.
 JSONObject validate(String json)throws JSONException{JSONObject root=validateSettings(new JSONObject(json));client.validateTripHistoryBackup(root.getJSONObject("tripHistory").toString());return root;}
 private JSONObject validateSettings(JSONObject root)throws JSONException{if(!root.getString("format").equals("honda-box-backup")||root.getInt("version")!=FORMAT_VERSION||root.getInt("dataVersion")!=DATA_VERSION)throw new IllegalArgumentException("Unsupported backup version");JSONObject preferences=root.getJSONObject("preferences");if(preferences.length()>256)throw new IllegalArgumentException("Too many settings groups");for(Iterator<String> names=preferences.keys();names.hasNext();){String name=names.next();if(!name.matches("[A-Za-z0-9_.-]{1,160}")||name.equals(".")||name.equals("..")||name.equals("data_schema"))throw new IllegalArgumentException("Invalid settings group");JSONObject values=preferences.getJSONObject(name);for(Iterator<String> keys=values.keys();keys.hasNext();){String key=keys.next();if(key.length()>1024)throw new IllegalArgumentException("Invalid settings key");Object decoded=decode(values.getJSONObject(key));if(name.equals(FuelJournalStore.NAME))FuelJournalStore.decode(key,decoded);}}return root;}
 private Object decode(JSONObject entry)throws JSONException{String type=entry.getString("type");Object value=entry.get("value");switch(type){case "string":if(value instanceof String)return value;break;case "boolean":if(value instanceof Boolean)return value;break;case "int":case "long":if(value instanceof Number){double d=((Number)value).doubleValue();long n=((Number)value).longValue();if(!Double.isFinite(d)||d!=n)break;if(type.equals("long"))return Long.valueOf(n);if(n>=Integer.MIN_VALUE&&n<=Integer.MAX_VALUE)return Integer.valueOf((int)n);}break;case "float":if(value instanceof Number){float f=((Number)value).floatValue();if(Float.isFinite(f))return Float.valueOf(f);}break;case "strings":if(value instanceof JSONArray){Set<String> result=new HashSet<>();JSONArray a=(JSONArray)value;for(int i=0;i<a.length();i++){Object s=a.get(i);if(!(s instanceof String))throw new IllegalArgumentException("Invalid string set");result.add((String)s);}return result;}break;}throw new IllegalArgumentException("Invalid setting type or value");}
 @SuppressWarnings("unchecked") private void applyPreferences(JSONObject groups)throws JSONException{Set<String> all=names();for(Iterator<String> i=groups.keys();i.hasNext();)all.add(i.next());for(String name:all){SharedPreferences.Editor editor=context.getSharedPreferences(name,0).edit().clear();JSONObject values=groups.optJSONObject(name);if(values!=null)for(Iterator<String> keys=values.keys();keys.hasNext();){String key=keys.next();Object v=decode(values.getJSONObject(key));if(v instanceof String)editor.putString(key,(String)v);else if(v instanceof Boolean)editor.putBoolean(key,(Boolean)v);else if(v instanceof Integer)editor.putInt(key,(Integer)v);else if(v instanceof Long)editor.putLong(key,(Long)v);else if(v instanceof Float)editor.putFloat(key,(Float)v);else editor.putStringSet(key,(Set<String>)v);}if(!editor.commit())throw new IllegalStateException("Could not save settings");}}
 void restore(String json)throws Exception{JSONObject incoming=validate(json);String before=exportData();try{client.restoreTripHistory(incoming.getJSONObject("tripHistory").toString());applyPreferences(incoming.getJSONObject("preferences"));}catch(Exception failure){try{JSONObject prior=new JSONObject(before);client.restoreTripHistory(prior.getJSONObject("tripHistory").toString());applyPreferences(prior.getJSONObject("preferences"));}catch(Exception rollback){failure.addSuppressed(rollback);}throw failure;}}
 // Keep format 1 compatible, including previously exported files larger than 32 MiB.
 static final long MAX_BYTES=512L*1024*1024;
 private static final int SETTINGS_BUDGET=8*1024*1024;
 static void transfer(InputStream source,OutputStream dest)throws IOException{
  byte[] bytes=new byte[65536];long total=0;int count;
  while((count=source.read(bytes))!=-1){
   total+=count;
   if(total>MAX_BYTES)throw new IOException("Backup exceeds 512 MiB");
   dest.write(bytes,0,count);
  }
 }
 void saveVerified(File file)throws Exception{
  try(BufferedWriter out=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file),"UTF-8"),65536)){
   out.write("{\"tripHistory\":");
   client.writeTripHistory(out);
   out.write(',');
   out.write(settings().toString().substring(1));
  }
  inspect(file);
 }
 private static Object readSetting(JsonReader in,int depth,int[] budget)throws Exception{
  if(depth>6||(budget[0]-=16)<0)throw new IOException("Excessive settings");
  switch(in.peek()){
   case BEGIN_OBJECT:
    JSONObject group=new JSONObject();
    in.beginObject();
    while(in.hasNext()){
     String name=in.nextName();
     if(group.has(name))throw new IOException("Duplicate preference");
     budget[0]-=name.length();
     group.put(name,readSetting(in,depth+1,budget));
    }
    in.endObject();return group;
   case BEGIN_ARRAY:
    JSONArray list=new JSONArray();
    in.beginArray();while(in.hasNext())list.put(readSetting(in,depth+1,budget));in.endArray();return list;
   case STRING:
    String text=in.nextString();
    if((budget[0]-=text.length())<0)throw new IOException("Settings too large");
    return text;
   case BOOLEAN:return in.nextBoolean();
   case NUMBER:
    String number=in.nextString();
    try{return Long.valueOf(number);}catch(NumberFormatException decimal){return Double.valueOf(number);}
   default:throw new IOException("Invalid preference");
  }
 }
 private JSONObject metadata(File file)throws Exception{
  if(file.length()<=0||file.length()>MAX_BYTES)throw new IOException("Invalid file size or backup exceeds 512 MiB");
  JSONObject root=new JSONObject();
  int[] budget={SETTINGS_BUDGET};
  try(JsonReader in=new JsonReader(new BufferedReader(new InputStreamReader(new FileInputStream(file),"UTF-8"),65536))){
   in.beginObject();
   while(in.hasNext()){
    String name=in.nextName();
    if(name.equals("tripHistory")){in.skipValue();continue;}
    if(root.has(name))throw new IOException("Duplicate backup field");
    budget[0]-=name.length();root.put(name,readSetting(in,1,budget));
   }
   in.endObject();
   if(in.peek()!=JsonToken.END_DOCUMENT)throw new IOException("Trailing backup data");
  }
  return validateSettings(root);
 }
 int inspect(File file)throws Exception{
  metadata(file);
  return client.readTripArchive(file,false);
 }
 // The UI supplies a private, prevalidated staging file. SQLite rolls back all rows
 // on any import error. Keep only a settings snapshot in memory for rollback.
 void restoreFile(File file)throws Exception{
  JSONObject incoming=metadata(file).getJSONObject("preferences");
  JSONObject previous=settings().getJSONObject("preferences");
  try{
   applyPreferences(incoming);
   client.readTripArchive(file,true);
  }catch(Exception e){
   try{applyPreferences(previous);}catch(Exception rollback){e.addSuppressed(rollback);}
   throw e;
  }
 }
}
