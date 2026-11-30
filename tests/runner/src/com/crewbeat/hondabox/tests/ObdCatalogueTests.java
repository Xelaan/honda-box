package com.crewbeat.hondabox.tests;
import android.app.*;import android.content.*;import android.os.*;import java.lang.reflect.*;import java.util.*;
/** Validates the packaged optional data through reflection; public test APK has no provider imports. */
public final class ObdCatalogueTests extends Instrumentation {
 @Override public void onCreate(Bundle b){super.onCreate(b);start();}
 @Override public void onStart(){Bundle result=new Bundle();int code=0;try{Class<?> data=Class.forName("com.crewbeat.obd.android.StandardData");Method load=data.getDeclaredMethod("load",Context.class);load.setAccessible(true);List<?> requests=(List<?>)load.invoke(null,getTargetContext());if(requests.size()!=205)throw new AssertionError("Expected full 205 PID catalogue, got "+requests.size());int fields=0;Set<String> ids=new HashSet<>();for(Object request:requests){List<?> signals=(List<?>)request.getClass().getField("signals").get(request);for(Object signal:signals){String id=(String)signal.getClass().getField("id").get(signal);if(!ids.add(id))throw new AssertionError("Duplicate signal id "+id);fields++;}}result.putString("result","PASS: packaged catalogue loaded: "+requests.size()+" standard requests, "+fields+" fields");}catch(Throwable e){code=1;result.putString("error",android.util.Log.getStackTraceString(e));}finish(code,result);}
}
