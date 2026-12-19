package com.crewbeat.hondabox;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.util.*;

/** Changes stay in a draft until Confirm or the checkmark in placement mode. */
final class MiniWidgetEditor {
    private static java.lang.ref.WeakReference<View> visiblePanel=new java.lang.ref.WeakReference<>(null);
    static boolean visible(){
        View panel=visiblePanel.get();
        return panel!=null&&panel.isShown()&&panel.getWindowVisibility()==View.VISIBLE;
    }
    private final Activity a;
    private final DuduSettingsUi ui;
    private final MiniWidget draft;
    private final VehicleDataClient client;
    private final boolean narrow;
    private MiniWidgetData data;
    private Dialog dialog;
    private final LinearLayout shell,body;
    private final HorizontalScrollView preview;
    private final TextView help;
    private final FrameLayout header;
    private View modeButton,appsButton;
    private boolean usageMissing;
    private MiniWidgetStrip strip;
    private Button confirm,position;
    private int tab;
    private String dragging;
    private Dialog appearanceDialog;
    private HorizontalScrollView appearancePreview;
    private final Runnable update=new Runnable(){
        @Override public void run(){
            if(!shell.isAttachedToWindow())return;
            if(dragging==null&&dialog.isShowing()&&(shell.hasWindowFocus()||appearanceDialog!=null)){
                data=new MiniWidgetData(client,true);
                if(strip!=null)strip.render(data.values(draft.fields),ui.night,0);
                hint();
            }
            shell.postDelayed(this,1200);
        }
    };

    MiniWidgetEditor(Activity activity,DuduSettingsUi ui,MiniWidget draft){
        this.a=activity;this.ui=ui;this.draft=draft;
        client=VehicleDataAccess.get(a);data=new MiniWidgetData(client,true);
        narrow=a.getResources().getConfiguration().screenWidthDp<660;
        shell=ui.column();shell.setTag("mini-editor");shell.setBackground(ui.shape(ui.dialog,28));
        int side=ui.dp(narrow?15:32);
        shell.setPadding(side,ui.dp(8),side,ui.dp(12));
        header=new FrameLayout(a);
        TextView title=ui.text(t(R.string.mini_title),25,ui.text);title.setGravity(Gravity.CENTER);
        title.setTextSize(Math.max(20,24*ui.scale));
        title.setPadding(ui.dp(45),0,ui.dp(45),0);
        header.addView(title,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
        int touch=ui.touchTarget();
        shell.addView(header,new LinearLayout.LayoutParams(-1,-2));
        help=ui.text("",16,ui.muted);help.setTextSize(Math.max(14,16*ui.scale));
        help.setGravity(Gravity.CENTER);hint();shell.addView(help);
        preview=new HorizontalScrollView(a);preview.setTag("mini-preview");preview.setHorizontalScrollBarEnabled(false);
        preview.setFillViewport(true);preview.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        shell.addView(preview,new LinearLayout.LayoutParams(-1,Math.max(touch+ui.dp(14),ui.dp(64))));
        body=ui.column();shell.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout actions=ui.row();actions.setGravity(Gravity.CENTER);
        Button reset=action(t(R.string.mini_default),"mini-default",false,this::defaults);
        actions.addView(reset,actionParams(false));
        boolean placed=MiniWidget.positioned(a);
        if(placed){
            position=action(t(R.string.mini_position),"mini-position",false,()->apply(true));
            actions.addView(position,actionParams(true));
        }
        confirm=action(t(!placed?R.string.mini_setup:MiniWidget.enabled(a)?R.string.mini_confirm:R.string.mini_enable),
                "mini-confirm",true,()->apply(!placed));
        actions.addView(confirm,actionParams(true));
        LinearLayout.LayoutParams footer=new LinearLayout.LayoutParams(-1,-2);footer.topMargin=ui.dp(8);
        shell.addView(actions,footer);
        rebuildPreview();rebuildBody();
    }
    private static String t(int res){return I18n.t(res);}
    private void hint(){
        String label=t(R.string.mini_help);
        if(draft.appPage)label=t(draft.scope==MiniWidget.ALL?R.string.mini_everywhere:
                usageMissing?R.string.mini_usage_help:draft.scope==MiniWidget.HOME?R.string.mini_home_help:R.string.mini_choose_apps);
        String text=(data.sample?t(R.string.mini_sample)+"  ·  ":"")+label;
        if(!text.contentEquals(help.getText()))help.setText(text);
    }
    private Button action(String title,String tag,boolean primary,Runnable run){
        Button b=ui.button(title,primary,run);b.setTag(tag);b.setMinimumWidth(0);b.setMinWidth(0);
        b.setPadding(ui.dp(8),0,ui.dp(8),0);b.setSingleLine();b.setTextSize(narrow?15:Math.max(16,19*ui.scale));
        return b;
    }
    private LinearLayout.LayoutParams actionParams(boolean gap){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
        if(gap)lp.leftMargin=ui.dp(14);return lp;
    }
    Dialog show(Runnable dismissed){
        dialog=ui.showFixedPanel(shell,()->{shell.removeCallbacks(update);if(appearanceDialog!=null)appearanceDialog.dismiss();dismissed.run();});
        visiblePanel=new java.lang.ref.WeakReference<>(shell);
        shell.postDelayed(update,1200);return dialog;
    }
    private void defaults(){
        draft.fields.clear();draft.fields.addAll(new MiniWidget().fields);
        draft.scope=MiniWidget.ALL;draft.apps.clear();
        draft.interactive=false;draft.background=false;draft.statusArea=false;draft.size=MiniWidget.MEDIUM;draft.ink=0;tab=0;
        rebuildPreview();rebuildBody();
    }
    private void apply(boolean move){
        if(draft.fields.isEmpty()||(draft.scope==MiniWidget.SELECTED&&draft.apps.isEmpty()))return;
        if(draft.scope==MiniWidget.HOME&&MiniWidgetVisibility.defaultHome(a)==null){
            draft.appPage=true;rebuildBody();Toast.makeText(a,t(R.string.mini_home_unknown),Toast.LENGTH_LONG).show();return;
        }
        if(draft.scope!=MiniWidget.ALL&&!MiniWidgetVisibility.hasAccess(a)){
            draft.appPage=true;rebuildBody();MiniWidgetVisibility.openUsageSettings(a);return;
        }
        if(!Settings.canDrawOverlays(a)){
            Toast.makeText(a,t(R.string.mini_need_permission),Toast.LENGTH_LONG).show();
            try{a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+a.getPackageName())));}
            catch(ActivityNotFoundException|SecurityException e){Toast.makeText(a,t(R.string.mini_unavailable),Toast.LENGTH_LONG).show();}
            return;
        }
        if(!move)draft.save(a);
        if(!MiniWidgetOverlay.request(a,move?draft:null))return;
        dialog.dismiss();
        if(move)a.moveTaskToBack(true);
    }
    private void toggle(String id){
        boolean adding=!draft.fields.remove(id);
        if(adding){
            if(draft.fields.size()>=MiniWidget.MAX){Toast.makeText(a,t(R.string.mini_limit),Toast.LENGTH_SHORT).show();return;}
            draft.fields.add(id);
        }
        rebuildPreview();refreshBadges();
        if(adding)preview.post(()->preview.fullScroll(View.FOCUS_RIGHT));
    }
    private void rebuildPreview(){
        HorizontalScrollView target=appearancePreview==null?preview:appearancePreview;
        target.removeAllViews();strip=null;
        boolean valid=!draft.fields.isEmpty();
        refreshActions();
        LinearLayout center=ui.row();center.setGravity(Gravity.CENTER);
        target.addView(center,new FrameLayout.LayoutParams(-2,-1));
        if(!valid){center.addView(ui.text(t(R.string.mini_empty),18,ui.muted));return;}
        strip=new MiniWidgetStrip(a,draft,ui.night,true);
        strip.render(data.values(draft.fields),ui.night,0);
        if(!draft.background&&draft.lightText(ui.night)!=ui.night)
            center.setBackground(ui.shape(ui.night?0xFFE1E7F0:0xFF484F58,12));
        center.addView(strip,new LinearLayout.LayoutParams(-2,-2));
        if(appearancePreview!=null)return;
        for(int i=0;i<draft.fields.size();i++){
            String id=draft.fields.get(i);View chip=strip.getChildAt(i);
            chip.setOnClickListener(v->toggle(id));chip.setOnLongClickListener(v->beginDrag(v,id));
        }
        strip.setOnDragListener((v,event)->dropOnPreview(event));
    }
    private boolean beginDrag(View v,String id){
        if(!draft.fields.contains(id))return false;
        dragging=id;View chip=strip.getChildAt(draft.fields.indexOf(id));
        boolean started=v.startDragAndDrop(ClipData.newPlainText("metric",id),new View.DragShadowBuilder(chip),this,0);
        if(!started)dragging=null;
        return started;
    }
    private boolean dropOnPreview(DragEvent e){
        if(e.getLocalState()!=this||dragging==null)return false;
        int target=0;
        for(int i=1;i<draft.fields.size();i++)if(e.getX()>=strip.getChildAt(i).getLeft())target=i;
        switch(e.getAction()){
            case DragEvent.ACTION_DRAG_LOCATION:
                for(int i=0;i<strip.getChildCount();i++)strip.getChildAt(i).setAlpha(i==target?.38f:1f);
                float x=e.getX()-preview.getScrollX();
                if(x<ui.dp(30)||x>preview.getWidth()-ui.dp(30))preview.scrollBy(x<ui.dp(30)?-ui.dp(12):ui.dp(12),0);
                break;
            case DragEvent.ACTION_DROP:
                draft.fields.remove(dragging);draft.fields.add(target,dragging);break;
            case DragEvent.ACTION_DRAG_ENDED:
                dragging=null;preview.post(this::rebuildPreview);break;
        }
        return true;
    }
    private final Map<String,ImageView> badges=new LinkedHashMap<>();
    private void refreshBadges(){
        for(Map.Entry<String,ImageView> entry:badges.entrySet()){
            ImageView b=entry.getValue();boolean selected=draft.fields.contains(entry.getKey());
            b.setImageDrawable(new MiniWidgetIcon(selected?"minus":"plus",ui.dp(24)));
            b.setBackground(ui.shape(selected?0xFFEC7281:ui.accent,20));
            View card=(View)b.getParent();
            card.setSelected(selected);
            card.setContentDescription((selected?t(R.string.mini_remove):t(R.string.mini_add))+" "+((TextView)((LinearLayout)card).getChildAt(1)).getText());
        }
    }
    private void refreshActions(){
        boolean allowed=!draft.fields.isEmpty()&&(draft.scope!=MiniWidget.SELECTED||!draft.apps.isEmpty());
        confirm.setEnabled(allowed);confirm.setAlpha(allowed?1:.45f);
        if(position!=null){position.setEnabled(allowed);position.setAlpha(allowed?1:.45f);}
    }
    private void appsHeader(){
        if(appsButton!=null)header.removeView(appsButton);
        String title=draft.appPage?t(R.string.mini_readings):draft.scope==MiniWidget.ALL?t(R.string.mini_all_apps):
                draft.scope==MiniWidget.HOME?t(R.string.mini_home):t(R.string.mini_apps)+" · "+draft.apps.size();
        LinearLayout button=ui.row();button.setTag("mini-apps");button.setFocusable(true);
        button.setMinimumWidth(ui.touchTarget());button.setGravity(Gravity.CENTER);
        button.setContentDescription(title);button.setBackground(ui.ripple(Color.TRANSPARENT,16));
        int color=draft.scope!=MiniWidget.ALL&&!draft.appPage?ui.accent:ui.text;
        button.addView(ui.icon(draft.appPage?"list":"apps",color,28));
        if(!narrow){
            TextView label=ui.text(title,17,color);label.setPadding(ui.dp(10),0,ui.dp(8),0);
            label.setSingleLine();label.setEllipsize(TextUtils.TruncateAt.END);
            label.setMaxWidth(ui.dp(178));button.addView(label);
        }
        button.setOnClickListener(v->{draft.appPage=!draft.appPage;rebuildBody();});
        appsButton=button;
        header.addView(button,new FrameLayout.LayoutParams(-2,ui.touchTarget(),Gravity.START|Gravity.CENTER_VERTICAL));
    }
    private void rebuildBody(){
        usageMissing=draft.scope!=MiniWidget.ALL&&!MiniWidgetVisibility.hasAccess(a);
        refreshActions();appsHeader();hint();badges.clear();body.removeAllViews();
        if(modeButton!=null)header.removeView(modeButton);
        modeButton=ui.headerIcon("gear",t(R.string.mini_appearance),this::appearance);
        modeButton.setTag("mini-appearance");
        header.addView(modeButton,new FrameLayout.LayoutParams(ui.touchTarget(),ui.touchTarget(),Gravity.END|Gravity.CENTER_VERTICAL));
        if(draft.appPage){
            new MiniWidgetApps(a,ui,draft,this::refreshActions).show(body,this::rebuildBody,()->MiniWidgetVisibility.openUsageSettings(a));
            return;
        }
        String[] labels={t(R.string.mini_popular),t(R.string.mini_current),"Trip A","Trip B",t(R.string.mini_calculated),t(R.string.mini_sensors)};
        View tabs=ui.segments("mini-tab",labels,tab,i->{tab=i;rebuildBody();});
        for(int i=0;i<labels.length;i++){
            TextView segment=(TextView)((LinearLayout)tabs).getChildAt(i);
            segment.setTextSize(Math.max(14,17*ui.scale));segment.setMinHeight(ui.touchTarget());
            segment.setPadding(ui.dp(3),ui.dp(5),ui.dp(3),ui.dp(5));
        }
        if(narrow){
            HorizontalScrollView sc=new HorizontalScrollView(a);sc.setHorizontalScrollBarEnabled(false);
            sc.addView(tabs,new FrameLayout.LayoutParams(ui.dp(820),-2));body.addView(sc);
            sc.post(()->sc.scrollTo(Math.max(0,ui.dp(137)*tab-sc.getWidth()/3),0));
        }else body.addView(tabs,new LinearLayout.LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(a);scroll.setTag("settings-dialog-scroll");scroll.setVerticalScrollBarEnabled(false);
        LinearLayout grid=ui.column();int gap=ui.dp(10);grid.setPadding(0,gap,0,0);scroll.addView(grid);
        body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        int columns=narrow?2:3;
        LinearLayout row=null;int index=0;
        for(Map.Entry<String,String> entry:data.options(a,tab).entrySet()){
            if(index%columns==0){
                row=ui.row();LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
                if(index>0)lp.topMargin=gap;grid.addView(row,lp);
            }
            LinearLayout.LayoutParams cell=new LinearLayout.LayoutParams(0,Math.max(ui.touchTarget()+ui.dp(4),ui.dp(narrow?78:60)),1);
            if(index%columns!=0)cell.leftMargin=gap;
            row.addView(card(entry.getKey(),entry.getValue()),cell);index++;
        }
        while(index%columns!=0){
            LinearLayout.LayoutParams spacer=new LinearLayout.LayoutParams(0,1,1);spacer.leftMargin=gap;
            row.addView(new View(a),spacer);index++;
        }
        refreshBadges();
    }
    private View card(String id,String name){
        LinearLayout cell=ui.row();cell.setTag("mini-add-"+id);cell.setFocusable(true);
        cell.setBackground(ui.ripple(ui.night?0xFF34383D:ui.card,12));cell.setPadding(ui.dp(14),0,ui.dp(13),0);
        int edge=Math.max(ui.dp(25),Math.round(20*a.getResources().getDisplayMetrics().density));
        ImageView symbol=new ImageView(a);symbol.setImageDrawable(new MiniWidgetIcon(id,edge));
        cell.addView(symbol,new LinearLayout.LayoutParams(edge,edge));
        TextView text=ui.text(name,narrow?16:18,ui.text);text.setTextSize(Math.max(15,(narrow?16:18)*ui.scale));text.setMaxLines(2);text.setEllipsize(TextUtils.TruncateAt.END);
        text.setPadding(ui.dp(10),0,ui.dp(6),0);cell.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        ImageView badge=new ImageView(a);
        cell.addView(badge,new LinearLayout.LayoutParams(edge,edge));badges.put(id,badge);
        cell.setOnClickListener(v->toggle(id));cell.setOnLongClickListener(v->beginDrag(v,id));return cell;
    }
    private void appearance(){
        if(appearanceDialog!=null)return;
        LinearLayout panel=ui.column();panel.setTag("mini-appearance-panel");
        panel.setPadding(ui.dp(26),ui.dp(16),ui.dp(26),ui.dp(16));
        panel.setBackground(ui.shape(ui.dialog,28));
        TextView heading=ui.text(t(R.string.mini_appearance),25,ui.text);
        heading.setGravity(Gravity.CENTER);panel.addView(heading);
        appearancePreview=new HorizontalScrollView(a);
        appearancePreview.setHorizontalScrollBarEnabled(false);appearancePreview.setFillViewport(true);
        panel.addView(appearancePreview,-1,Math.max(ui.dp(80),Math.round(54*a.getResources().getDisplayMetrics().density)));
        ScrollView sc=new ScrollView(a);panel.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout column=ui.column();sc.addView(column);
        appearanceControls(column);rebuildPreview();
        appearanceDialog=ui.showFixedPanel(panel,true,()->{
            appearanceDialog=null;appearancePreview=null;
            if(dialog.isShowing())rebuildPreview();
        });
    }
    private void appearanceControls(LinearLayout column){
        column.removeAllViews();
        ui.primaryRow(column,"mini-solid",t(R.string.mini_background),draft.background,null,on->{draft.background=on;rebuildPreview();});
        ui.primaryRow(column,"mini-edge",t(R.string.mini_status_area),draft.statusArea,null,on->draft.statusArea=on);
        ui.primaryRow(column,"mini-interactive",t(R.string.mini_interactive),draft.interactive,null,on->{draft.interactive=on;rebuildPreview();});
        choice(column,R.string.mini_size,ui.segments("mini-size",new String[]{t(R.string.mini_extra_small),t(R.string.mini_small),
                t(R.string.mini_normal),t(R.string.mini_large)},draft.size-MiniWidget.EXTRA_SMALL,
                i->{draft.size=MiniWidget.EXTRA_SMALL+i;rebuildPreview();appearanceControls(column);}));
        choice(column,R.string.mini_text,ui.segments("mini-ink",new String[]{t(R.string.mini_auto),t(R.string.mini_light),t(R.string.mini_dark)},
                draft.ink,i->{draft.ink=i;rebuildPreview();appearanceControls(column);}));
    }
    private void choice(LinearLayout column,int title,View control){
        LinearLayout group=narrow?ui.column():ui.row();
        group.setGravity(Gravity.CENTER_VERTICAL);
        group.addView(ui.text(t(title),18,ui.text),narrow?-1:ui.dp(128),-2);
        group.addView(control,new LinearLayout.LayoutParams(narrow?-1:0,-2,1));
        ui.add(column,group);
    }
}
