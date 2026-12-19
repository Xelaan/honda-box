package com.crewbeat.hondabox;

import android.content.*;
import android.os.Bundle;
import android.text.TextUtils;
import java.util.*;

/** Saved configuration and the separate draft used while moving the widget. */
final class MiniWidget {
    static final String STORE="status_widget", EDIT="miniWidgetPlacement";
    static final int MAX=8;
    // Keep the original three values stable in preferences and backups.
    static final int EXTRA_SMALL=-1, SMALL=0, MEDIUM=1, LARGE=2;
    static final String TIME="calc:trip_current_time", DISTANCE="calc:trip_current_distance";
    private static final List<String> DEFAULT_FIELDS=Collections.unmodifiableList(Arrays.asList(TIME,DISTANCE,"speed"));
    final ArrayList<String> fields=new ArrayList<>(DEFAULT_FIELDS);
    static final int ALL=0, HOME=1, SELECTED=2;
    final Set<String> apps=new LinkedHashSet<>();
    int scope=ALL;
    boolean background,statusArea,appPage,interactive;
    int size=MEDIUM,ink;
    float x,y;

    static SharedPreferences prefs(Context c){return c.getSharedPreferences(STORE,Context.MODE_PRIVATE);}
    static boolean enabled(Context c){return prefs(c).getBoolean("enabled",false);}
    static boolean positioned(Context c){return prefs(c).getBoolean("positioned",false);}
    static float fraction(float n){return Float.isFinite(n)?Math.max(0,Math.min(1,n)):0;}
    static List<String> selectedFields(Context c){
        String saved=prefs(c).getString("fields",null);
        if(saved==null)return DEFAULT_FIELDS;
        ArrayList<String> valid=new ArrayList<>();
        for(String id:saved.split("\\|")){
            if(!id.isEmpty()&&!valid.contains(id))valid.add(id);
            if(valid.size()==MAX)break;
        }
        return valid.isEmpty()?DEFAULT_FIELDS:valid;
    }
    // Adding from a card must not enable the overlay or mark first-time placement complete.
    static boolean addField(Context c,String id){
        List<String> fields=new ArrayList<>(selectedFields(c));
        if(fields.contains(id)||fields.size()>=MAX)return false;
        fields.add(id);
        prefs(c).edit().putString("fields",TextUtils.join("|",fields)).apply();
        if(enabled(c))VehicleDataAccess.get(c);
        return true;
    }
    static MiniWidget read(Context c){
        SharedPreferences p=prefs(c);MiniWidget w=new MiniWidget();
        w.fields.clear();w.fields.addAll(selectedFields(c));
        w.scope=p.getInt("scope",ALL);
        for(String pkg:p.getString("apps","").split("\\|"))if(!pkg.isEmpty())w.apps.add(pkg);
        w.background=p.getBoolean("background",false);
        w.interactive=p.getBoolean("interactive",false);
        w.statusArea=p.getBoolean("statusArea",false);
        w.size=validSize(p.getInt("size",MEDIUM));
        w.ink=Math.max(0,Math.min(2,p.getInt("ink",0)));
        w.x=fraction(p.getFloat("x",0));w.y=fraction(p.getFloat("y",0));
        return w;
    }
    void save(Context c){
        prefs(c).edit().putBoolean("enabled",true).putBoolean("positioned",true)
                .putInt("scope",scope).putString("apps",TextUtils.join("|",apps))
                .putString("fields",TextUtils.join("|",fields)).putBoolean("background",background)
                .putBoolean("interactive",interactive).putBoolean("statusArea",statusArea).putInt("size",size).putInt("ink",ink).putFloat("x",fraction(x)).putFloat("y",fraction(y)).apply();
        VehicleDataAccess.get(c);
    }
    Bundle bundle(){
        Bundle b=new Bundle();b.putStringArrayList("fields",new ArrayList<>(fields));
        b.putInt("scope",scope);b.putStringArrayList("apps",new ArrayList<>(apps));b.putBoolean("appPage",appPage);
        b.putBoolean("interactive",interactive);b.putBoolean("statusArea",statusArea);b.putBoolean("background",background);b.putInt("size",size);b.putInt("ink",ink);
        b.putFloat("x",x);b.putFloat("y",y);return b;
    }
    static MiniWidget draft(Bundle b){
        MiniWidget w=new MiniWidget();
        w.scope=b.getInt("scope",ALL);w.appPage=b.getBoolean("appPage");
        if(b.containsKey("apps"))w.apps.addAll(b.getStringArrayList("apps"));
        w.fields.clear();w.fields.addAll(b.getStringArrayList("fields"));
        w.interactive=b.getBoolean("interactive");w.statusArea=b.getBoolean("statusArea");w.background=b.getBoolean("background");w.size=validSize(b.getInt("size",MEDIUM));w.ink=b.getInt("ink");
        w.x=fraction(b.getFloat("x"));w.y=fraction(b.getFloat("y"));return w;
    }
    boolean lightText(boolean night){return ink==0?night:ink==1;}
    int textColor(boolean night){return lightText(night)?0xFFF6F7FA:0xFF323437;}
    int fill(boolean night){return !background?0:lightText(night)?0xFF13171D:0xFFFFFFFF;}
    private static int validSize(int size){return Math.max(EXTRA_SMALL,Math.min(LARGE,size));}
    float textDp(){return 16+4*size;}
    static void includeSensors(Context c,Set<String> requested){
        if(enabled(c))for(String id:selectedFields(c))
            if(!id.startsWith("calc:")&&!id.equals("clock"))requested.add(id);
    }
}
