package com.crewbeat.hondabox;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import android.widget.LinearLayout.LayoutParams;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.text.*;
import java.util.*;
import java.util.function.Supplier;

/** Shared DUDU history surface. Keep navigation fixed and inflate just the visible records. */
abstract class HistoryPanel {
    final Activity activity;
    final VehicleDataClient client;
    final DuduSettingsUi ui;
    final boolean ru,demo;
    final Locale locale;
    final LinearLayout box,header,tools;
    final ListView list;
    private final ArrayList<Supplier<View>> rows=new ArrayList<>();
    private final String tag;
    int tab;

    HistoryPanel(DuduSettingsUi style,VehicleDataClient provider,String id) {
        ui=style; activity=style.activity; client=provider; tag=id;
        ru=I18n.russian(); locale=ru?new Locale("ru"):Locale.ENGLISH;
        demo=client.snapshot().demo;
        box=ui.column(); box.setTag(tag);
        header=ui.row(); tools=ui.column();
        box.addView(header);box.addView(tools);
        list=new ListView(activity);
        list.setTag(tag+"-list");
        list.setDivider(null);
        list.setVerticalScrollBarEnabled(false);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        box.addView(list,new LayoutParams(-1,0,1));
    }

    String tr(String r,String e){return ru?r:e;}
    String date(long at,String pattern){return new SimpleDateFormat(pattern,locale).format(new Date(at));}
    String date(long at){return date(at,"d MMM yyyy, HH:mm");}
    String number(double value,int decimals) {
        NumberFormat f=NumberFormat.getNumberInstance(locale);
        f.setGroupingUsed(false); f.setMaximumFractionDigits(decimals);
        return f.format(value);
    }
    String km(double value){return number(value,1)+tr(" км"," km");}
    String litres(double value){return number(value,2)+tr(" л"," L");}
    String duration(double seconds){
        if (!Double.isFinite(seconds)) return "—";
        long n=Math.round(seconds);
        if(n<60)return n+tr(" с"," s");
        if(n<3600)return n/60+tr(" мин"," min");
        return n/3600+tr(" ч "," h ")+String.format(locale,"%02d",n/60%60)+tr(" мин"," min");
    }
    String resource(String key,String fallback){
        int id=activity.getResources().getIdentifier("obd_"+key,"string",activity.getPackageName());
        return id==0?fallback:I18n.t(id);
    }
    LayoutParams weight(){return new LayoutParams(0,-2,1);}
    TextView line(String text,int size,int color) {
        TextView t=ui.text(text,size,color);
        t.setMaxLines(1);t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }
    abstract void render();

    void open() {
        box.setBackground(ui.shape(ui.dialog,28));
        box.setPadding(ui.dp(24),ui.dp(14),ui.dp(24),ui.dp(14));
        render();
        ui.showFixedPanel(box,()->{});
    }
    void begin(String title,Runnable back,Runnable refresh) {
        rows.clear();
        header.removeAllViews();tools.removeAllViews();
        if(back!=null)header.addView(ui.backAction(tag+"-back",back));
        if(!title.isEmpty())header.addView(line(title+(demo?tr(" · Демо"," · Demo"):""),26,ui.text),weight());
        if(refresh!=null) {
            View button=ui.headerIcon("restart",tr("Обновить","Refresh"),refresh);
            button.setTag(tag+"-refresh");header.addView(button);
        }
        header.setMinimumHeight(title.isEmpty()?0:ui.touchTarget());
    }
    void tabs(String... labels) {
        View segments=ui.segments(tag+"-tab",labels,tab,i->{if(i!=tab){tab=i;render();}});
        ui.add(tools,segments);
    }
    void add(Supplier<View> row){rows.add(row);}
    void note(String text) {
        add(()->{
            TextView t=ui.text(text,17,ui.muted);
            t.setPadding(ui.dp(6),ui.dp(8),ui.dp(6),ui.dp(16));
            return t;
        });
    }
    void finish() {
        List<Supplier<View>> shown=new ArrayList<>(rows);
        list.setAdapter(new BaseAdapter(){
            public int getCount(){return shown.size();}
            public Object getItem(int i){return shown.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View old,ViewGroup parent){return shown.get(i).get();}
        });
    }
    void stats(String... pairs) {
        add(()->{
            int count=pairs.length/2;
            int columns=activity.getResources().getConfiguration().screenWidthDp<660?2:Math.min(4,count);
            LinearLayout group=ui.column();
            for(int first=0;first<count;first+=columns) {
                LinearLayout row=ui.row();
                row.setPadding(0,ui.dp(4),0,ui.dp(10));
                for(int i=first;i<first+columns;i++){
                    LinearLayout card=ui.column();
                    LayoutParams p=weight();
                    if(i>first)p.leftMargin=ui.dp(12);
                    row.addView(card,p);
                    if(i>=count)continue;
                    card.setBackground(ui.shape(ui.field,14));
                    card.setPadding(ui.dp(16),ui.dp(12),ui.dp(14),ui.dp(12));
                    card.addView(line(pairs[2*i],16,ui.muted));
                    card.addView(line(pairs[2*i+1],24,i==0?ui.accent:ui.text));
                }
                group.addView(row);
            }
            return group;
        });
    }
    void row(String id,String icon,String title,String detail,String right,String sub,int color,Runnable select) {
        add(()->{
            LinearLayout wrap=ui.column(), surface=ui.row();
            wrap.setPadding(0,ui.dp(4),0,ui.dp(8));
            surface.setTag(id);
            surface.setBackground(select==null?ui.shape(ui.field,14):ui.ripple(ui.field,14));
            surface.setMinimumHeight(ui.touchTarget());
            surface.setPadding(ui.dp(18),ui.dp(13),ui.dp(14),ui.dp(13));
            surface.addView(ui.icon(icon,color,31));
            LinearLayout left=ui.column();
            left.setPadding(ui.dp(16),0,ui.dp(10),0);
            left.addView(line(title,21,ui.text));
            if(!detail.isEmpty())left.addView(ui.text(detail,17,ui.muted));
            surface.addView(left,weight());
            LinearLayout end=ui.column();
            end.setGravity(Gravity.END);
            if(!right.isEmpty())end.addView(line(right,21,color));
            if(!sub.isEmpty())end.addView(line(sub,16,ui.muted));
            surface.addView(end);
            if(select!=null) {
                LayoutParams arrow=new LayoutParams(ui.dp(16),ui.dp(16));
                arrow.leftMargin=ui.dp(12);arrow.gravity=Gravity.BOTTOM;
                surface.addView(ui.icon("corner",ui.muted,16),arrow);
                surface.setFocusable(true);
                surface.setOnClickListener(v->select.run());
            }
            wrap.addView(surface);
            return wrap;
        });
    }
}
