package com.crewbeat.hondabox;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.util.List;

/** One narrow service window. Touches are opt-in outside placement mode. */
final class MiniWidgetOverlay {
    // One service-owned window. The placement preview is never counted as the live widget.
    private static boolean showing;
    private static Runnable visibilityListener;
    static boolean isShowing(){return showing;}
    static void setVisibilityListener(Runnable listener){visibilityListener=listener;}
    private static void windowChanged(boolean attached){
        showing=attached;
        if(visibilityListener!=null)visibilityListener.run();
    }
    private final Context context;
    private final WindowManager wm;
    private final Handler main=new Handler(Looper.getMainLooper());
    private HandlerThread reader;
    private FrameLayout root;
    private MiniWidgetStrip strip;
    private MiniWidgetPopover popup;
    private LinearLayout controls;
    private WindowManager.LayoutParams params;
    private MiniWidget config;
    private boolean editing,dragging;
    private java.util.function.Consumer<Boolean> placementResult;
    private int screenW,screenH,stripW,stripH,left,top;
    private float startX,startY;
    private int originX,originY;

    MiniWidgetOverlay(Context c){
        context=c;wm=(WindowManager)c.getSystemService(Context.WINDOW_SERVICE);
    }
    private int dp(float n){return Math.round(n*context.getResources().getDisplayMetrics().density);}

    static boolean request(Activity a,MiniWidget draft){
        Intent i=new Intent(a,ProbeService.class);
        if(draft!=null)i.putExtra(MiniWidget.EDIT,draft.bundle());
        boolean running=ProbeState.INSTANCE.overlaySnapshot().running;
        if(running)i.setAction(ProbeService.OVERLAY);
        else BackgroundRecovery.notePower(a,true); // the user is interacting with the head unit
        try{
            if(Build.VERSION.SDK_INT>=26&&!running)a.startForegroundService(i);else a.startService(i);
            return true;
        }catch(RuntimeException failure){
            Toast.makeText(a,I18n.t(R.string.mini_unavailable),Toast.LENGTH_LONG).show();
            return false;
        }
    }

    void place(Bundle placement,java.util.function.Consumer<Boolean> onFinish){
        show(placement,onFinish);
    }
    void refresh(Bundle placement){show(placement,null);}
    private void finishPlacement(boolean accepted){
        java.util.function.Consumer<Boolean> callback=placementResult;
        if(accepted)config.save(context);
        close();
        if(callback!=null)callback.accept(accepted);else refresh(null);
    }
    private void show(Bundle placement,java.util.function.Consumer<Boolean> callback){
        close();
        editing=placement!=null;
        placementResult=callback;
        if(!editing&&!MiniWidget.enabled(context))return;
        if(!Settings.canDrawOverlays(context)){if(editing){unavailable();finishPlacement(false);}return;}
        config=editing?MiniWidget.draft(placement):MiniWidget.read(context);
        final MiniWidget active=config;
        // Placement stays visible even if the launcher is outside the saved list.
        final MiniWidgetVisibility filter=editing||active.scope==MiniWidget.ALL?null:new MiniWidgetVisibility(context);
        final VehicleDataClient client=VehicleDataAccess.get(context);
        // Avoid holding up either the main thread or FYT's IPC callback loop.
        reader=new HandlerThread("HondaStatusWidget",android.os.Process.THREAD_PRIORITY_BACKGROUND);
        reader.start();
        Handler worker=new Handler(reader.getLooper());
        worker.post(new Runnable(){
            @Override public void run(){
                boolean awake=BackgroundRecovery.awake(context);
                if(!awake)main.post(()->{if(config==active){if(editing)finishPlacement(false);else detach();}});
                else if(filter!=null&&!filter.allows(active)){
                    main.post(()->{if(config==active)detach();});
                }else{
                    MiniWidgetData readings=new MiniWidgetData(client,false);
                    List<String> data=readings.values(active.fields);
                    boolean dark=ThemeSettings.resolve(context).palette.night;
                    main.post(()->{if(config==active&&!dragging)render(data,dark,readings);});
                }
                worker.postDelayed(this,awake?1000:3000);
            }
        });
    }
    void configurationChanged(){detach();}
    private void render(List<String> data,boolean dark,MiniWidgetData readings){
        if(!editing&&MiniWidgetEditor.visible()){detach();return;}
        if(!Settings.canDrawOverlays(context)){if(editing)finishPlacement(false);else close();return;}
        try{
            boolean added=root==null;
            if(added)create(dark);
            int priorW=screenW,priorH=screenH;
            bounds();
            boolean changed=strip.render(data,dark,screenW);
            if(popup!=null)popup.update(readings,dark);
            if(!changed&&!added&&screenW==priorW&&screenH==priorH)return;
            stripW=Math.min(screenW,strip.getMeasuredWidth());stripH=strip.getMeasuredHeight();
            place(Math.round(config.x*(screenW-stripW)),Math.round(config.y*(screenH-stripH)),added);
        }catch(WindowManager.BadTokenException|WindowManager.InvalidDisplayException|IllegalArgumentException|SecurityException failure){
            unavailable();if(editing)finishPlacement(false);else close();
        }
    }
    private void bounds(){
        if(Build.VERSION.SDK_INT>=30){
            WindowMetrics metrics=wm.getCurrentWindowMetrics();
            int types=WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout();
            if(config.statusArea)types&=~WindowInsets.Type.statusBars();
            Insets insets=metrics.getWindowInsets().getInsets(types);
            screenW=metrics.getBounds().width()-insets.left-insets.right;
            screenH=metrics.getBounds().height()-insets.top-insets.bottom;
        }else{
            Point size=new Point();wm.getDefaultDisplay().getSize(size);
            screenW=size.x;screenH=size.y;
            if(root.isAttachedToWindow()){
                Rect frame=new Rect();root.getWindowVisibleDisplayFrame(frame);
                if(!frame.isEmpty()){screenW=Math.min(screenW,frame.width());screenH=Math.min(screenH,config.statusArea?frame.bottom:frame.height());}
            }
        }
        screenW=Math.max(1,screenW);screenH=Math.max(1,screenH);
    }
    private void create(boolean dark){
        root=new FrameLayout(context);root.setTag("mini-overlay");root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        strip=new MiniWidgetStrip(context,config,dark,false);root.addView(strip);
        int type=Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE;
        int flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        if(!editing&&!config.interactive)flags|=WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        params=new WindowManager.LayoutParams(1,1,type,flags,PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.TOP|Gravity.LEFT;params.windowAnimations=0;
        // Some launchers expose their top strip as an inset. This only changes
        // the allowed position. Android keeps system windows above the widget.
        if(config.statusArea){
            params.flags|=WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
            if(Build.VERSION.SDK_INT>=30)params.setFitInsetsTypes(params.getFitInsetsTypes()&~WindowInsets.Type.statusBars());
            else params.flags|=WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        }
        params.setTitle(editing?"Honda Box widget placement":"Honda Box status widget");
        // Keep touches available to the app underneath on Android 12 and newer.
        if(!editing&&!config.interactive&&Build.VERSION.SDK_INT>=31)params.alpha=.8f;
        if(!editing){
            if(config.interactive)popup=new MiniWidgetPopover(context,wm,strip,config,()->refresh(config.bundle()));
            root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                @Override public void onViewAttachedToWindow(View v){windowChanged(true);}
                @Override public void onViewDetachedFromWindow(View v){windowChanged(false);}
            });
            return;
        }
        GradientDrawable frame=new GradientDrawable();frame.setColor(Color.TRANSPARENT);
        frame.setCornerRadius(dp(12));frame.setStroke(dp(1.5f),0xFF5998F5);
        strip.setForeground(frame);strip.setOnTouchListener(this::drag);
        controls=new LinearLayout(context);controls.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg=new GradientDrawable();bg.setColor(0xF82B3038);bg.setCornerRadius(dp(26));controls.setBackground(bg);
        controls.setPadding(dp(13),dp(3),dp(4),dp(3));controls.setOnTouchListener(this::drag);
        TextView prompt=new TextView(context);prompt.setTypeface(DuduSettingsUi.font(context));
        prompt.setTextColor(Color.WHITE);prompt.setTextSize(15);prompt.setSingleLine(true);
        prompt.setText(I18n.t(R.string.mini_drag));prompt.setCompoundDrawablePadding(dp(8));
        prompt.setCompoundDrawables(new MiniWidgetIcon("move",dp(22)),null,null,null);
        controls.addView(prompt);action("cancel",R.string.mini_cancel,false);action("done",R.string.mini_confirm,true);
        root.addView(controls);controls.measure(View.MeasureSpec.UNSPECIFIED,View.MeasureSpec.UNSPECIFIED);
    }
    private void action(String icon,int name,boolean accept){
        ImageButton button=new ImageButton(context);button.setTag("mini-"+icon);
        button.setContentDescription(I18n.t(name));button.setImageDrawable(new MiniWidgetIcon(icon,dp(23)));
        GradientDrawable fill=new GradientDrawable();fill.setShape(GradientDrawable.OVAL);
        fill.setColor(accept?0xFF518EE8:Color.TRANSPARENT);button.setBackground(fill);
        button.setOnClickListener(v->finishPlacement(accept));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(44),dp(44));
        if(!accept)lp.leftMargin=dp(6);controls.addView(button,lp);
    }
    private void place(int x,int y,boolean add){
        int rangeX=Math.max(0,screenW-stripW),rangeY=Math.max(0,screenH-stripH);
        left=Math.max(0,Math.min(rangeX,x));top=Math.max(0,Math.min(rangeY,y));
        int cw=controls==null?0:Math.min(screenW,controls.getMeasuredWidth());
        int ch=controls==null?0:controls.getMeasuredHeight()+dp(6);
        boolean above=top+stripH+ch>screenH;
        params.width=Math.max(stripW,cw);params.height=stripH+ch;
        params.x=Math.min(left,screenW-params.width);params.y=above?Math.max(0,top-ch):top;
        FrameLayout.LayoutParams sp=new FrameLayout.LayoutParams(stripW,stripH,Gravity.TOP|Gravity.LEFT);
        sp.leftMargin=left-params.x;sp.topMargin=top-params.y;strip.setLayoutParams(sp);
        if(controls!=null){
            FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(cw,controls.getMeasuredHeight(),Gravity.TOP|Gravity.LEFT);
            cp.topMargin=above?0:stripH+dp(6);controls.setLayoutParams(cp);
        }
        if(add)wm.addView(root,params);else wm.updateViewLayout(root,params);
    }
    private boolean drag(View view,MotionEvent event){
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                dragging=true;startX=event.getRawX();startY=event.getRawY();originX=left;originY=top;break;
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_UP:
                place(originX+Math.round(event.getRawX()-startX),originY+Math.round(event.getRawY()-startY),false);
                if(event.getActionMasked()==MotionEvent.ACTION_UP){
                    config.x=left/(float)Math.max(1,screenW-stripW);config.y=top/(float)Math.max(1,screenH-stripH);
                    dragging=false;
                }
                break;
            case MotionEvent.ACTION_CANCEL:dragging=false;place(originX,originY,false);break;
        }
        return true;
    }
    private void unavailable(){Toast.makeText(context,I18n.t(R.string.mini_unavailable),Toast.LENGTH_LONG).show();}
    private void detach(){
        if(popup!=null){popup.dismiss();popup=null;}
        if(root!=null&&root.isAttachedToWindow())try{wm.removeViewImmediate(root);}catch(IllegalArgumentException ignored){}
        root=null;controls=null;strip=null;params=null;dragging=false;
    }
    void close(){
        config=null;placementResult=null;
        if(reader!=null){reader.quitSafely();reader=null;}
        detach();
    }
}
