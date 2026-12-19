package com.crewbeat.hondabox;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.util.*;

/** One non-modal detail window for the live strip. All state belongs to this attachment. */
final class MiniWidgetPopover {
    private final Context context;
    private final WindowManager wm;
    private final MiniWidgetStrip strip;
    private final Runnable move;
    private final MiniWidget config;
    private final Map<String,History> history=new HashMap<>();
    private final Map<String,TextView> values=new HashMap<>();
    private MiniWidgetData data;
    private ThemeSettings.Palette colors;
    private View anchor;
    private String selected;
    private LinearLayout panel;
    private WindowManager.LayoutParams window;
    private Trend trend;
    private ProgressBar tankLevel;
    private TextView legend;

    MiniWidgetPopover(Context c,WindowManager wm,MiniWidgetStrip strip,MiniWidget config,Runnable move){
        context=c;this.wm=wm;this.strip=strip;this.config=config;this.move=move;
        for(int i=0;i<strip.getChildCount();i++){
            String id=i<config.fields.size()?config.fields.get(i):"";
            strip.getChildAt(i).setOnClickListener(v->open(v,id));
        }
        strip.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(panel!=null)position(false);});
    }
    private int dp(int n){return Math.round(n*context.getResources().getDisplayMetrics().density);}
    private String t(int id){return I18n.t(id);}
    private GradientDrawable shape(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(radius));d.setColor(color);return d;
    }
    void update(MiniWidgetData next,boolean dark){
        if(data!=null&&data.snapshot.demo!=next.snapshot.demo){dismiss();history.clear();}
        data=next;
        long now=SystemClock.elapsedRealtime();
        for(String id:config.fields){
            if(id.startsWith("calc:trip_")||id.equals("clock"))continue;
            history.computeIfAbsent(id,k->new History()).add(now,next.point(id));
        }
        if(panel!=null){
            if(colors.night!=dark){dismiss();return;}
            bind();
        }
    }
    private void bind(){
        for(Map.Entry<String,TextView> e:values.entrySet())e.getValue().setText(data.value(e.getKey()));
        if(tankLevel!=null){
            Double percent=data.point("calc:tank_percent").number;
            tankLevel.setVisibility(percent==null?View.INVISIBLE:View.VISIBLE);
            if(percent!=null)tankLevel.setProgress((int)Math.round(percent*10));
        }
        if(trend!=null){
            History h=history.get(selected);
            legend.setText(h.count==0?t(R.string.mini_waiting):t(R.string.mini_minute_history)+"    "+
                    MiniWidgetData.format(selected,h.low,h.unit)+(h.low==h.high?"":"  –  "+MiniWidgetData.format(selected,h.high,h.unit)));
            trend.invalidate();
        }else if(selected.equals("clock")){
            legend.setText(java.text.DateFormat.getDateInstance(java.text.DateFormat.FULL,
                    I18n.russian()?new Locale("ru"):Locale.ENGLISH).format(new Date()));
        }
    }
    private LinearLayout row(){
        LinearLayout r=new LinearLayout(context);r.setGravity(Gravity.CENTER_VERTICAL);return r;
    }
    private TextView text(String label,int size,int color){
        TextView v=new TextView(context);v.setTypeface(DuduSettingsUi.font(context));
        v.setText(label);v.setTextColor(color);v.setTextSize(size);v.setSingleLine();
        v.setEllipsize(TextUtils.TruncateAt.END);v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    private TextView action(String label,String tag,Runnable click){
        TextView v=text(label,16,colors.text);v.setGravity(Gravity.CENTER);
        v.setPadding(dp(12),0,dp(12),0);v.setMinHeight(dp(42));
        v.setBackground(shape(colors.button,14));v.setTag(tag);v.setOnClickListener(x->click.run());return v;
    }
    private void open(View v,String id){
        boolean same=v==anchor;
        dismiss();
        if(same||data==null||!v.isAttachedToWindow())return;
        anchor=v;selected=id;colors=ThemeSettings.resolve(context).palette;
        v.setBackground(shape((colors.accent&0xffffff)|0x40000000,10));
        panel=new LinearLayout(context);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14),dp(12),dp(14),dp(12));
        GradientDrawable bg=shape(colors.card,20);bg.setStroke(dp(1),colors.border);panel.setBackground(bg);
        panel.setOnTouchListener((view,event)->{
            if(event.getActionMasked()!=MotionEvent.ACTION_OUTSIDE)return false;
            Rect bounds=new Rect();int[] xy=new int[2];strip.getLocationOnScreen(xy);
            bounds.set(xy[0],xy[1],xy[0]+strip.getWidth(),xy[1]+strip.getHeight());
            if(!bounds.contains((int)event.getRawX(),(int)event.getRawY()))dismiss();
            return true;
        });
        if(id.isEmpty())menu();else details(id);
        bind();
        int flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                |WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        int type=Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE;
        window=new WindowManager.LayoutParams(1,1,type,flags,PixelFormat.TRANSLUCENT);
        window.gravity=Gravity.TOP|Gravity.LEFT;window.setTitle("Honda Box widget details");
        position(true);
    }
    private void launch(Intent intent){
        dismiss();
        try{context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}
        catch(ActivityNotFoundException|SecurityException e){
            Toast.makeText(context,t(R.string.mini_unavailable),Toast.LENGTH_SHORT).show();
        }
    }
    private void settings(String detail){
        launch(new Intent(context,SettingsActivity.class).putExtra("settingsCategory",3)
                .putExtra("settingsDetail",detail).addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
    }
    private void car(String action,String key){
        Intent intent=new Intent(context,CarInfoActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if(action.equals("refuel"))intent.putExtra("refuelAction",key);
        else intent.putExtra("widgetAction",action).putExtra("widgetKey",key);
        launch(intent);
    }
    private void menu(){
        panel.addView(action(t(R.string.mini_settings),"mini-settings",()->settings("mini-widget")));
        panel.addView(new View(context),-1,dp(7));
        panel.addView(action(t(R.string.mini_move),"mini-move",()->{dismiss();move.run();}));
    }
    private void details(String id){
        boolean trip=id.startsWith("calc:trip_");
        String prefix=trip?id.substring(0,id.indexOf('_',10)+1):"";
        String group=prefix.equals("calc:trip_a_")?"A":prefix.equals("calc:trip_b_")?"B":"";
        String title=group.isEmpty()?t(R.string.mini_current):"Trip "+group;
        LinearLayout head=row();panel.addView(head,-1,dp(42));
        TextView label=text(trip?title:MiniWidgetData.name(context,id),18,colors.text);
        label.setCompoundDrawables(new MiniWidgetIcon(id,dp(25)),null,null,null);
        label.setCompoundDrawablePadding(dp(9));head.addView(label,new LinearLayout.LayoutParams(0,-1,1));
        if(trip){
            head.addView(action(t(R.string.mini_history),"mini-history",()->car("history",group)));
            head.addView(new View(context),dp(6),1);
        }
        if(!group.isEmpty())head.addView(action(t(R.string.mini_trip_reset),"mini-reset",()->confirm(group,title)));
        LinearLayout hero=row();panel.addView(hero,-1,dp(46));
        TextView main=text("",28,colors.accent);values.put(id,main);
        if(trip){
            hero.addView(text(MiniWidgetData.name(context,id),15,colors.muted),new LinearLayout.LayoutParams(0,-1,1));
            main.setMaxWidth(dp(200));
        }
        hero.addView(main);
        if(id.startsWith("calc:tank_")){
            tank(id);
        }else if(trip){
            String[] keys={"distance","time","consumption","cost","average","fuel"};
            int count=0;LinearLayout pair=null;
            for(String key:keys){
                String field=prefix+key;
                if(field.equals(id)||key.equals("cost")&&data.point(field).number==null)continue;
                if(count%2==0){pair=row();panel.addView(pair,-1,dp(64));}
                LinearLayout tile=new LinearLayout(context);tile.setOrientation(LinearLayout.VERTICAL);
                tile.setBackground(shape(colors.button,12));tile.setPadding(dp(10),dp(5),dp(6),0);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
                lp.topMargin=dp(5);if(count%2==1)lp.leftMargin=dp(6);pair.addView(tile,lp);
                tile.addView(text(MiniWidgetData.name(context,field),13,colors.muted));
                TextView value=text("",19,colors.text);values.put(field,value);tile.addView(value);
                if(++count==4)break;
            }
        }else{
            if(!id.equals("clock")){trend=new Trend(context);panel.addView(trend,-1,dp(68));}
            legend=text("",14,colors.muted);panel.addView(legend,-1,dp(28));
            if(id.equals("sae_01_MIL")||id.equals("sae_01_DTC_CNT"))
                panel.addView(action(t(R.string.obd_faults),"mini-faults",()->car("faults",id)));
            else if(id.startsWith("calc:gps_"))
                panel.addView(action(t(R.string.gps_title),"mini-gps",()->settings("gps")));
            else if(id.equals("fuel")||id.equals("calc:consumption")||id.equals("calc:fuel_rate")||id.equals("calc:range"))
                panel.addView(action(t(R.string.obd_fuel_analysis),"mini-analysis",()->car("analysis",id)));
            else if(id.startsWith("calc:"))
                panel.addView(action(t(R.string.obd_calculation_profile),"mini-profile",()->settings("obd-calculation")));
            else if(!id.equals("clock"))
                panel.addView(action(t(R.string.mini_details),"mini-details",()->car("sensor",id)));
        }
    }
    private void tank(String id){
        tankLevel=new ProgressBar(context,null,android.R.attr.progressBarStyleHorizontal);
        tankLevel.setMax(1000);
        tankLevel.setProgressTintList(android.content.res.ColorStateList.valueOf(colors.accent));
        panel.addView(tankLevel,-1,dp(12));
        LinearLayout pair=row();panel.addView(pair,-1,dp(68));
        for(String key:new String[]{"calc:tank_remaining","calc:tank_percent","calc:tank_range"}){
            if(key.equals(id))continue;
            int label=key.endsWith("range")?R.string.mini_range:key.endsWith("percent")?R.string.obd_fuel:R.string.mini_remaining;
            LinearLayout tile=new LinearLayout(context);tile.setOrientation(LinearLayout.VERTICAL);
            tile.addView(text(t(label),14,colors.muted));
            TextView value=text("",20,colors.text);values.put(key,value);tile.addView(value);
            pair.addView(tile,new LinearLayout.LayoutParams(0,-2,1));
        }
        LinearLayout actions=row();panel.addView(actions);
        TextView refill=action(t(R.string.mini_refuel),"mini-refuel",()->car("refuel","add"));
        refill.setBackground(shape(colors.accent,14));refill.setTextColor(colors.accentText);
        actions.addView(refill,new LinearLayout.LayoutParams(0,-2,1));
        actions.addView(new View(context),dp(8),1);
        actions.addView(action(t(R.string.obd_tank_full),"mini-full",()->car("refuel","full")),
                new LinearLayout.LayoutParams(0,-2,1));
    }
    private void confirm(String group,String title){
        VehicleDataClient client=VehicleDataAccess.get(context);
        boolean demo=data.snapshot.demo;String device=client.selectedDeviceId();
        panel.removeAllViews();values.clear();
        panel.addView(text(String.format(t(R.string.mini_trip_confirm),title),20,colors.text),-1,dp(52));
        LinearLayout actions=row();panel.addView(actions);
        actions.addView(action(t(R.string.mini_cancel),"mini-cancel-reset",this::dismiss),new LinearLayout.LayoutParams(0,-2,1));
        actions.addView(new View(context),dp(8),1);
        TextView yes=action(t(R.string.mini_trip_reset),"mini-confirm-reset",()->{
            dismiss();
            if(demo==client.snapshot().demo&&Objects.equals(device,client.selectedDeviceId()))client.resetLocalTrip(group);
        });
        yes.setBackground(shape(colors.accent,14));yes.setTextColor(colors.accentText);
        actions.addView(yes,new LinearLayout.LayoutParams(0,-2,1));position(false);
    }
    private void position(boolean add){
        Rect frame=new Rect();strip.getWindowVisibleDisplayFrame(frame);
        if(frame.isEmpty()){dismiss();return;}
        int[] xy=new int[2];anchor.getLocationOnScreen(xy);
        int gap=dp(6),below=xy[1]+anchor.getHeight()+gap-frame.top,above=xy[1]-gap-frame.top;
        window.width=Math.min(dp(selected.isEmpty()?246:366),frame.width()-2*gap);
        panel.measure(View.MeasureSpec.makeMeasureSpec(window.width,View.MeasureSpec.EXACTLY),View.MeasureSpec.UNSPECIFIED);
        window.height=Math.min(frame.height(),panel.getMeasuredHeight());
        window.x=Math.max(gap,Math.min(frame.width()-window.width-gap,xy[0]-frame.left+(anchor.getWidth()-window.width)/2));
        if(below+window.height<=frame.height())window.y=below;
        else if(above>=window.height)window.y=above-window.height;
        else{
            int[] origin=new int[2];strip.getLocationOnScreen(origin);
            int left=origin[0]-frame.left,right=left+strip.getWidth();
            if(right+gap+window.width<=frame.width())window.x=right+gap;
            else if(left>=window.width+gap)window.x=left-window.width-gap;
            window.y=Math.max(0,Math.min(frame.height()-window.height,(above+below-window.height)/2));
        }
        try{
            if(add)wm.addView(panel,window);else wm.updateViewLayout(panel,window);
        }catch(WindowManager.BadTokenException|WindowManager.InvalidDisplayException|SecurityException|IllegalArgumentException e){dismiss();}
    }
    void dismiss(){
        if(anchor!=null)anchor.setBackground(null);
        if(panel!=null&&panel.getParent()!=null)try{wm.removeViewImmediate(panel);}catch(IllegalArgumentException ignored){}
        panel=null;window=null;anchor=null;selected=null;trend=null;tankLevel=null;legend=null;values.clear();
    }

    private static final class History {
        final Deque<Sample> samples=new ArrayDeque<>();
        String unit;
        double low,high;
        int count;
        void add(long now,MiniWidgetData.Point p){
            if(!p.unit.equals(unit))samples.clear();
            unit=p.unit;
            samples.addLast(new Sample(now,p.number));
            while(samples.size()>61||samples.getFirst().time<now-60000)samples.removeFirst();
            count=0;low=Double.POSITIVE_INFINITY;high=Double.NEGATIVE_INFINITY;
            for(Sample s:samples)if(s.value!=null){
                count++;low=Math.min(low,s.value);high=Math.max(high,s.value);
            }
        }
    }
    private static final class Sample {
        final long time;
        final Double value;
        Sample(long t,Double v){time=t;value=v;}
    }
    private final class Trend extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Trend(Context c){super(c);}
        @Override protected void onDraw(Canvas canvas){
            History h=history.get(selected);
            if(h==null)return;
            int pad=dp(5),width=getWidth()-2*pad,height=getHeight()-2*pad;
            paint.setShader(null);paint.setColor(colors.border);paint.setStrokeWidth(dp(1));
            for(int i=0;i<3;i++)canvas.drawLine(pad,pad+i*height/2f,pad+width,pad+i*height/2f,paint);
            if(h.count==0)return;
            long end=h.samples.getLast().time,last=0;
            float span=Math.max(1000,end-h.samples.getFirst().time);
            Path line=new Path(),area=new Path();
            float start=0,x=0,y=0;
            for(Sample s:h.samples){
                if(s.value==null||s.time-last>2500){
                    if(last!=0){area.lineTo(x,getHeight());area.lineTo(start,getHeight());area.close();}
                    last=0;
                }
                if(s.value==null)continue;
                x=pad+width*(1-(end-s.time)/span);
                y=pad+height*(h.high==h.low?.5f:(float)((h.high-s.value)/(h.high-h.low)));
                if(last==0){start=x;line.moveTo(x,y);area.moveTo(x,y);}
                else{line.lineTo(x,y);area.lineTo(x,y);}
                last=s.time;
            }
            if(last!=0){area.lineTo(x,getHeight());area.lineTo(start,getHeight());area.close();}
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0,0,0,getHeight(),(colors.accent&0xffffff)|0x55000000,
                    colors.accent&0xffffff,Shader.TileMode.CLAMP));
            canvas.drawPath(area,paint);
            paint.setShader(null);paint.setColor(colors.accent);paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));paint.setStrokeJoin(Paint.Join.ROUND);canvas.drawPath(line,paint);
            paint.setStyle(Paint.Style.FILL);if(last!=0)canvas.drawCircle(x,y,dp(4),paint);
        }
    }
}
