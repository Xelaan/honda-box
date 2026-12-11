package com.crewbeat.hondabox;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Drawable;
import android.os.AsyncTask;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.text.Collator;
import java.util.*;

/** Resolve launchable packages off the UI thread. FYT may expose several shortcuts per package. */
final class MiniWidgetApps {
    private static final String DUDU="com.dudu.autoui";
    private final Activity a;
    private final DuduSettingsUi ui;
    private final MiniWidget draft;
    private final Runnable selectionChanged;
    private final boolean narrow;
    private final int gap;
    private static String t(int id){return I18n.t(id);}

    MiniWidgetApps(Activity a,DuduSettingsUi ui,MiniWidget draft,Runnable changed){
        this.a=a;this.ui=ui;this.draft=draft;selectionChanged=changed;
        narrow=a.getResources().getConfiguration().screenWidthDp<660;
        gap=ui.dp(12);
    }
    void show(LinearLayout body,Runnable refresh,Runnable grant){
        LinearLayout modes=ui.row();
        String[] titles={t(R.string.mini_all_apps),t(R.string.mini_home),t(R.string.mini_selected_apps)};
        View choices=ui.segments("mini-scope",titles,draft.scope,i->{draft.scope=i;refresh.run();});
        for(int i=0;i<titles.length;i++){
            TextView button=(TextView)((LinearLayout)choices).getChildAt(i);
            button.setMinHeight(ui.touchTarget());button.setTextSize(Math.max(14,17*ui.scale));
            button.setPadding(ui.dp(4),ui.dp(4),ui.dp(4),ui.dp(4));
        }
        modes.addView(choices,new LinearLayout.LayoutParams(0,-2,1));
        body.addView(modes);
        if(draft.scope!=MiniWidget.ALL&&!MiniWidgetVisibility.hasAccess(a)){
            Button access=ui.button(t(R.string.mini_usage),true,grant);access.setTag("mini-usage");
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.leftMargin=gap;
            if(narrow)body.addView(access);else modes.addView(access,lp);
        }
        FrameLayout content=new FrameLayout(a);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,0,1);lp.topMargin=gap;
        body.addView(content,lp);
        boolean choosing=draft.scope==MiniWidget.SELECTED;
        Set<String> saved=new LinkedHashSet<>(draft.apps);
        // Only query the full launcher list when the user opens Selected apps.
        AsyncTask.THREAD_POOL_EXECUTOR.execute(()->{
            String home=MiniWidgetVisibility.defaultHome(a);
            List<App> apps=load(home,choosing,saved);
            a.runOnUiThread(()->{
                if(content.getParent()!=body||a.isDestroyed()||a.isFinishing())return;
                if(choosing)grid(content,apps);
                else summary(content,apps.isEmpty()?null:apps.get(0));
            });
        });
    }
    private List<App> load(String home,boolean choosing,Set<String> saved){
        PackageManager pm=a.getPackageManager();
        Set<String> names=new LinkedHashSet<>();
        if(home!=null)names.add(home);
        if(choosing){
            names.add(DUDU);
            names.addAll(saved);
            for(Intent intent:new Intent[]{MiniWidgetVisibility.homeIntent(),
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)}){
                try{
                    for(ResolveInfo item:pm.queryIntentActivities(intent,0))
                        if(item.activityInfo!=null)names.add(item.activityInfo.packageName);
                }catch(RuntimeException ignored){}
            }
        }
        List<App> result=new ArrayList<>();
        for(String pkg:names){
            try{
                ApplicationInfo info=pm.getApplicationInfo(pkg,0);
                result.add(new App(pkg,info.loadLabel(pm).toString(),info.loadIcon(pm)));
            }catch(PackageManager.NameNotFoundException|RuntimeException unavailable){
                if(saved.contains(pkg)||pkg.equals(home))result.add(new App(pkg,pkg,null));
            }
        }
        Collator collator=Collator.getInstance();
        result.sort(Comparator.comparingInt((App v)->v.pkg.equals(home)?0:v.pkg.equals(DUDU)?1:saved.contains(v.pkg)?2:3)
                .thenComparing(v->v.label,collator));
        return result;
    }
    private void summary(FrameLayout content,App home){
        LinearLayout row=ui.row();row.setPadding(ui.dp(22),ui.dp(14),ui.dp(22),ui.dp(14));
        row.setBackground(ui.shape(ui.field,15));
        if(home!=null)row.addView(icon(home));else row.addView(ui.icon("apps",ui.muted,40));
        LinearLayout info=ui.column();info.setPadding(ui.dp(20),0,0,0);
        info.addView(ui.text(t(R.string.mini_home),17,ui.muted));
        info.addView(ui.text(home==null?t(R.string.mini_home_unknown):home.label+"  ·  "+home.pkg,21,ui.text));
        row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        content.addView(row,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
    }
    private ImageView icon(App app){
        ImageView icon=new ImageView(a);icon.setImageDrawable(app.icon);
        if(app.icon==null)icon.setImageResource(android.R.drawable.sym_def_app_icon);
        icon.setLayoutParams(new LinearLayout.LayoutParams(ui.dp(42),ui.dp(42)));return icon;
    }
    private void grid(FrameLayout content,List<App> apps){
        GridView grid=new GridView(a);grid.setTag("mini-app-grid");grid.setVerticalScrollBarEnabled(false);
        grid.setNumColumns(narrow?1:a.getResources().getConfiguration().screenWidthDp<900?2:3);
        grid.setHorizontalSpacing(gap);grid.setVerticalSpacing(gap);grid.setSelector(android.R.color.transparent);
        grid.setAdapter(new BaseAdapter(){
            public int getCount(){return apps.size();}
            public App getItem(int i){return apps.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View unused,ViewGroup parent){
                App app=apps.get(i);LinearLayout item=ui.row();item.setTag("mini-app-"+app.pkg);
                item.setPadding(gap,ui.dp(8),gap,ui.dp(8));item.setMinimumHeight(Math.max(ui.touchTarget(),ui.dp(72)));
                item.setBackground(ui.ripple(ui.field,12));item.addView(icon(app));
                LinearLayout labels=ui.column();labels.setPadding(gap,0,gap,0);
                TextView name=ui.text(app.label,19,ui.text),pkg=ui.text(app.pkg,15,ui.muted);
                name.setTextSize(Math.max(15,19*ui.scale));
                for(TextView text:new TextView[]{name,pkg}){
                    text.setSingleLine();text.setEllipsize(TextUtils.TruncateAt.END);labels.addView(text);
                }
                item.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
                View tick=ui.icon("check",ui.accent,28);item.addView(tick);
                boolean checked=draft.apps.contains(app.pkg);
                tick.setVisibility(checked?View.VISIBLE:View.INVISIBLE);item.setActivated(checked);
                item.setContentDescription(app.label+" · "+app.pkg);return item;
            }
        });
        grid.setOnItemClickListener((parent,view,i,id)->{
            String pkg=apps.get(i).pkg;
            if(!draft.apps.remove(pkg))draft.apps.add(pkg);
            ((BaseAdapter)grid.getAdapter()).notifyDataSetChanged();selectionChanged.run();
        });
        content.addView(grid,new FrameLayout.LayoutParams(-1,-1));
    }
    private static final class App {
        final String pkg,label;
        final Drawable icon;
        App(String pkg,String label,Drawable icon){this.pkg=pkg;this.label=label;this.icon=icon;}
    }
}
