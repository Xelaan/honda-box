package com.crewbeat.hondabox;

import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** DUDU settings surfaces; all icons and panel illustrations are resolution-independent. */
final class DuduSettingsUi {
    static final int CARD_INSET=28, GRID_GAP=24, ROW_GAP=18, DIALOG_INSET=36, ROW_INSET=20, HELP_SIZE=24;
    private static Typeface typeface;
    static Typeface font(android.content.Context context){if(typeface==null)typeface=Typeface.createFromAsset(context.getAssets(),"fonts/MiSansLatin-Regular.ttf");return typeface;}
    final Activity activity;
    final java.util.ArrayList<Dialog> dialogs=new java.util.ArrayList<>();
    void close(){for(Dialog d:new java.util.ArrayList<>(dialogs))d.dismiss();dialogs.clear();}
    final int bg, card, field, selection, text, muted, control, accent, accentText, dialog;
    final boolean night;
    final float scale, layoutScale;
    static float componentScale(int widthDp,int heightDp){float base=heightDp<=540?.8f:1f;return base*(heightDp>0&&widthDp>=600&&widthDp/(float)heightDp>=2.25f?.82f:1f);}
    DuduSettingsUi(Activity a) {
        activity=a;int widthDp=a.getResources().getConfiguration().screenWidthDp,heightDp=a.getResources().getConfiguration().screenHeightDp;layoutScale=heightDp<=540?.8f:1f;scale=componentScale(widthDp,heightDp); night=ThemeSettings.resolve(a).palette.night;
        accent=ThemeSettings.accent(a)==AccentColors.DEFAULT?0xFF518EE8:ThemeSettings.resolve(a).palette.accent;
        accentText=ThemeSettings.accent(a)==AccentColors.DEFAULT?Color.WHITE:AccentColors.foreground(accent);
        bg=night?0xFF101112:0xFFF0F3F4; card=night?0xFF24272A:Color.WHITE;
        field=night?0xFF373B40:Color.WHITE;selection=night?0xFF5D6675:Color.WHITE;
        text=night?0xFFF5F5F5:0xFF363636; muted=night?0xFFA6A8AA:0xFF777B7D;
        control=night?0xFF373B40:0xFFE3E6E7; dialog=night?0xFF24272A:0xFFEDEFF0;
    }
    private int windowHeight(){int measured=activity.getWindow().getDecorView().getHeight();return measured>0?measured:activity.getResources().getDisplayMetrics().heightPixels;}
    private int windowWidth(){int width=activity.getResources().getDisplayMetrics().widthPixels;return Math.min(width-layoutDp(32),activity.getResources().getConfiguration().screenWidthDp>=900?Math.max(layoutDp(540),Math.round(width*.46f*layoutScale)):layoutDp(600));}
    int dp(float n){return Math.round(n*scale*activity.getResources().getDisplayMetrics().density);}
    int layoutDp(float n){return Math.round(n*layoutScale*activity.getResources().getDisplayMetrics().density);}
    int touchTarget(){return Math.round(44*activity.getResources().getDisplayMetrics().density);}
    private int touch(){return Math.round(48*activity.getResources().getDisplayMetrics().density);}
    private float sp(float n){return Math.max(12,n*scale);}
    LinearLayout column(){LinearLayout v=new LinearLayout(activity);v.setOrientation(1);return v;}
    LinearLayout row(){LinearLayout v=new LinearLayout(activity);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    TextView text(String s,int size,int color){TextView t=new TextView(activity);t.setText(s);t.setTextSize(sp(size));t.setTextColor(color);t.setTypeface(font(activity),Typeface.NORMAL);t.setLetterSpacing(0f);t.setGravity(Gravity.CENTER_VERTICAL);return t;}
    GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    Drawable ripple(int color,int radius){return new RippleDrawable(ColorStateList.valueOf(night?0x22FFFFFF:0x15000000),shape(color,radius),shape(Color.WHITE,radius));}
    void add(LinearLayout parent,View child){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(ROW_GAP);parent.addView(child,lp);}
    Button button(String title,boolean primary,Runnable action){Button b=new Button(activity);b.setText(title);b.setAllCaps(false);b.setTextSize(sp(20));b.setTypeface(font(activity),Typeface.NORMAL);b.setLetterSpacing(0f);b.setTextColor(primary?accentText:text);b.setBackground(ripple(primary?accent:control,28));b.setStateListAnimator(null);b.setMinHeight(touch());b.setMinimumHeight(touch());b.setPadding(dp(22),dp(6),dp(22),dp(6));b.setOnClickListener(v->action.run());return b;}
    ImageButton iconButton(String kind,String label,Runnable action){
        ImageButton b=new ImageButton(activity);StateListDrawable icons=new StateListDrawable();icons.addState(new int[]{-android.R.attr.state_enabled},new Symbol(kind,muted));icons.addState(new int[]{android.R.attr.state_selected},new Symbol(kind,accent));icons.addState(new int[]{},new Symbol(kind,text));b.setImageDrawable(icons);b.setScaleType(ImageView.ScaleType.FIT_CENTER);b.setBackground(ripple(control,28));int inset=Math.round(10*activity.getResources().getDisplayMetrics().density);b.setPadding(inset,inset,inset,inset);b.setMinimumWidth(touchTarget());b.setMinimumHeight(touchTarget());b.setContentDescription(label);if(android.os.Build.VERSION.SDK_INT>=26)b.setTooltipText(label);b.setOnClickListener(view->action.run());return b;
    }
    EditText input(String value,String hint){
        EditText input=new EditText(activity);input.setSingleLine(true);input.setTextSize(sp(20));input.setTypeface(font(activity),Typeface.NORMAL);input.setLetterSpacing(0f);
        input.setTextColor(text);input.setHintTextColor(muted);input.setHint(hint);input.setText(value);input.setBackgroundTintList(null);
        input.setPadding(dp(20),dp(14),dp(20),dp(14));input.setMinHeight(Math.max(touch(),dp(64)));input.setBackground(shape(field,12));
        input.setOnFocusChangeListener((v,focused)->{GradientDrawable surface=shape(field,12);if(focused)surface.setStroke(Math.max(1,dp(1)),accent);input.setBackground(surface);});return input;
    }
    View headerIcon(String kind,String label,Runnable action){FrameLayout button=new FrameLayout(activity);button.setContentDescription(label);button.setFocusable(true);button.setBackground(ripple(Color.TRANSPARENT,20));button.addView(icon(kind,text,28),new FrameLayout.LayoutParams(dp(28),dp(28),Gravity.CENTER));button.setLayoutParams(new LinearLayout.LayoutParams(touchTarget(),touchTarget()));button.setOnClickListener(v->action.run());if(android.os.Build.VERSION.SDK_INT>=26)button.setTooltipText(label);return button;}
    View icon(String kind,int color,int size){View v=new View(activity);v.setBackground(new Symbol(kind,color));v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);v.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));return v;}
    View restartAction(Runnable action){
        ImageButton b=new ImageButton(activity);b.setTag("settings-restart-service");b.setContentDescription(I18n.t(R.string.settings_restart_service));
        b.setImageDrawable(new Symbol("restart",muted));b.setScaleType(ImageView.ScaleType.FIT_CENTER);b.setBackground(ripple(Color.TRANSPARENT,20));b.setPadding(dp(8),dp(8),dp(8),dp(8));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(40),dp(40)));b.setOnClickListener(v->action.run());return b;
    }
    View backAction(String tag,Runnable action){
        ImageButton b=new ImageButton(activity);b.setTag(tag);b.setContentDescription(I18n.t(R.string.ui_back));
        b.setImageDrawable(new Symbol("back",text));b.setScaleType(ImageView.ScaleType.FIT_CENTER);b.setBackground(ripple(Color.TRANSPARENT,20));b.setPadding(dp(10),dp(10),dp(10),dp(10));
        b.setLayoutParams(new LinearLayout.LayoutParams(touchTarget(),touchTarget()));b.setOnClickListener(v->action.run());return b;
    }
    View helpAction(String label,Runnable action){
        FrameLayout target=new FrameLayout(activity);target.setTag("settings-help-"+label);target.setFocusable(true);target.setContentDescription(label+" — "+I18n.t(R.string.settings_help));target.setBackground(ripple(Color.TRANSPARENT,24));target.setLayoutParams(new LinearLayout.LayoutParams(touch(),touch()));
        View glyph=icon("help",text,HELP_SIZE);FrameLayout.LayoutParams gp=new FrameLayout.LayoutParams(dp(HELP_SIZE),dp(HELP_SIZE),Gravity.CENTER);target.addView(glyph,gp);target.setOnClickListener(v->action.run());return target;
    }

    View help(String label,String explanation){return helpAction(label,()->{LinearLayout body=column();TextView t=text(explanation,20,text);t.setTag("settings-help-text");t.setTextIsSelectable(true);t.setLineSpacing(dp(4),1);add(body,t);show(label,body,null,true);});}
    static void styleDialog(Activity activity,AlertDialog d){
        if(!(activity instanceof SettingsActivity))return;
        DuduSettingsUi ui=new DuduSettingsUi(activity);ui.styleExisting(d.getWindow().getDecorView());
        int title=activity.getResources().getIdentifier("alertTitle","id","android");TextView heading=d.findViewById(title);if(heading!=null){heading.setTextSize(ui.sp(24));heading.setGravity(Gravity.CENTER);ViewGroup.LayoutParams titleSize=heading.getLayoutParams();titleSize.width=ViewGroup.LayoutParams.MATCH_PARENT;heading.setLayoutParams(titleSize);}
        for(int id:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){Button b=d.getButton(id);if(b!=null){boolean primary=id==AlertDialog.BUTTON_POSITIVE;b.setBackground(ui.ripple(primary?ui.accent:ui.control,24));b.setTextColor(primary?ui.accentText:ui.text);}}
        ViewGroup content=d.findViewById(android.R.id.content);View panel=content.findViewWithTag("settings-window-panel");
        if(panel==null){panel=content.getChildAt(0);content.removeView(panel);panel.setTag("settings-window-panel");panel.setBackground(ui.shape(ui.dialog,28));content.addView(ui.backdrop(d,panel,ui.windowWidth(),Math.min(ui.dp(620),ui.windowHeight()-ui.dp(48))),new ViewGroup.LayoutParams(-1,-1));}
        ui.fullWindow(d);
        ((SettingsActivity)activity).trackDialog(d);
    }

    LinearLayout heading(String label,String explanation){return heading(label,label,explanation);}
    LinearLayout heading(String label,String helpLabel,String explanation){return heading(label,helpLabel,explanation,null);}
    LinearLayout heading(String label,String helpLabel,String explanation,Runnable onHelp){
        LinearLayout r=row(),group=row();TextView t=text(label,20,text);
        group.addView(t,new LinearLayout.LayoutParams(-2,-2,1));if(explanation!=null||onHelp!=null)group.addView(onHelp==null?help(helpLabel,explanation):helpAction(helpLabel,onHelp));
        r.addView(group,new LinearLayout.LayoutParams(-2,-2));return r;
    }
    Button stateButton(String tag,String label,boolean checked,Toggle change){return stateButton(tag,label,checked,change,false);}
    private Button stateButton(String tag,String label,boolean checked,Toggle change,boolean compact){
        Button b=new Button(activity){@Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(info);info.setCheckable(true);info.setChecked(isSelected());}};
        b.setTag(tag);b.setAllCaps(false);b.setTypeface(font(activity),Typeface.NORMAL);b.setTextSize(sp(18));b.setLetterSpacing(0f);b.setStateListAnimator(null);
        b.setMinWidth(dp(116));b.setMinimumWidth(dp(116));b.setMinHeight(compact?0:touchTarget());b.setMinimumHeight(compact?0:touchTarget());b.setPadding(dp(12),compact?dp(3):0,dp(12),compact?dp(3):0);
        updateStateButton(b,label,checked,compact);b.setOnClickListener(v->{boolean next=!b.isSelected();updateStateButton(b,label,next,compact);change.set(next);});return b;
    }
    private void updateStateButton(Button b,String label,boolean enabled,boolean compact){
        String value=I18n.t(enabled?R.string.settings_on:R.string.settings_off);b.setText(value);b.setSelected(enabled);b.setContentDescription(label+", "+value);
        b.setTextColor(enabled?accent:(night?0xFFD6D9DD:Color.WHITE));
        int background=enabled?((accent&0x00FFFFFF)|0x18000000):(night?0xFF454A51:0xFFD9DEE1);
        Paint.FontMetricsInt metrics=b.getPaint().getFontMetricsInt();int inset=compact?0:Math.max(0,(touchTarget()-(metrics.bottom-metrics.top+dp(6)))/2);
        b.setBackground(new InsetDrawable(ripple(background,5),0,inset,0,inset));
    }
    void primaryRow(LinearLayout body,String tag,String label,boolean enabled,String explanation,Toggle change){primaryRow(body,tag,label,enabled,explanation,change,null);}
    void primaryRow(LinearLayout body,String tag,String label,boolean enabled,String explanation,Toggle change,Runnable onHelp){
        LinearLayout r=row();r.addView(heading(label,label,explanation,onHelp),new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);bp.leftMargin=dp(8);r.addView(stateButton(tag,label,enabled,change),bp);add(body,r);
    }
    private int toggleHeight(){return dp(80);}
    interface Toggle {void set(boolean on);}
    CheckBox toggle(String tag,String title,boolean checked,String explanation,Toggle change){
        CheckBox b=new CheckBox(activity);b.setTag(tag);b.setTypeface(font(activity),Typeface.NORMAL);b.setLetterSpacing(0f);b.setText(title);b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{muted,text}));b.setTextSize(sp(20));b.setGravity(Gravity.CENTER_VERTICAL);b.setMinHeight(toggleHeight());b.setMinimumHeight(toggleHeight());b.setPadding(dp(20),dp(8),dp(20),dp(8));b.setButtonDrawable(new ToggleDrawable());b.setCompoundDrawablePadding(dp(22));b.setBackground(ripple(field,12));b.setChecked(checked);b.setOnCheckedChangeListener((v,on)->{change.set(on);});return b;
    }
    void toggleRow(LinearLayout box,String tag,String title,boolean checked,String explanation,Toggle change){toggleRow(box,tag,title,checked,explanation,change,true);}
    void toggleRow(LinearLayout box,String tag,String title,boolean checked,String explanation,Toggle change,boolean surface){
        LinearLayout r=row();r.setPadding(surface?dp(ROW_INSET):0,0,surface?dp(8):0,0);if(surface)r.setBackground(shape(field,12));CheckBox b=toggle(tag,title,checked,explanation,change);if(!surface)b.setBackground(ripple(Color.TRANSPARENT,12));r.addView(b,new LinearLayout.LayoutParams(0,-2,1));if(explanation!=null)r.addView(help(title,explanation));String art=!surface||"vehicle-menu-enabled".equals(tag)||"background-autostart".equals(tag)||"background-recovery".equals(tag)||"players-enabled".equals(tag)||"hide-player-aux".equals(tag)||"track-enabled".equals(tag)||"android-metadata-enabled".equals(tag)||"volume-enabled".equals(tag)||"aux-pause-android".equals(tag)?null:SettingsIllustration.forSetting(tag);if(art!=null&&activity.getResources().getConfiguration().screenWidthDp>=700){View picture=new SettingsIllustration(activity,art,night,accent);r.addView(picture,new LinearLayout.LayoutParams(dp(128),toggleHeight()));}add(box,r);
    }
    View choiceRow(String tag,String label,boolean selected,Integer swatch,Runnable action){
        LinearLayout row=row();row.setTag(tag);row.setFocusable(true);row.setSelected(selected);row.setContentDescription(label);row.setMinimumHeight(dp(80));row.setPadding(dp(24),dp(14),dp(24),dp(14));
        GradientDrawable surface=shape(field,12);if(selected)surface.setStroke(Math.max(1,dp(1)),(accent&0x00FFFFFF)|0x99000000);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(night?0x22FFFFFF:0x15000000),surface,shape(Color.WHITE,12)));
        if(swatch!=null){View dot=new View(activity);dot.setBackground(shape(swatch,10));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(20),dp(20));lp.rightMargin=dp(18);row.addView(dot,lp);}
        row.addView(text(label,20,text),new LinearLayout.LayoutParams(0,-2,1));if(selected)row.addView(icon("check",accent,28));
        row.setOnClickListener(v->action.run());return row;
    }
    interface Choice {void set(int index);}
    View segments(String tag,String[] labels,int selected,Choice action){LinearLayout r=row();r.setBackground(shape(control,12));for(int i=0;i<labels.length;i++){final int index=i;TextView b=text(labels[i],18,i==selected?text:muted);b.setTag(tag+"-"+i);b.setFocusable(true);b.setGravity(Gravity.CENTER);b.setPadding(dp(10),dp(10),dp(10),dp(10));b.setMinHeight(dp(52));b.setBackground(ripple(i==selected?selection:control,12));b.setSelected(i==selected);b.setContentDescription(labels[i]);b.setOnClickListener(v->action.set(index));r.addView(b,new LinearLayout.LayoutParams(0,-2,1));}return r;}
    View tile(String tag,String title,String value,String art,Runnable action){return tile(tag,title,value,art,action,null,null,null);}
    View tile(String tag,String title,String value,String art,Runnable action,Runnable help){return tile(tag,title,value,art,action,null,null,help);}
    View toggleTile(String tag,String title,boolean enabled,String art,Runnable action,Toggle change,Runnable help){return tile(tag,title,"",art,action,enabled,change,help);}
    private View tile(String tag,String title,String value,String art,Runnable action,Boolean enabled,Toggle change,Runnable help){
        FrameLayout tile=new FrameLayout(activity);tile.setTag(tag);tile.setBackground(action==null?shape(card,13):ripple(card,13));tile.setMinimumHeight(dp(120));
        if(action!=null){tile.setClickable(true);tile.setFocusable(true);tile.setContentDescription(title+(value.isEmpty()?"":", "+value));tile.setOnClickListener(v->action.run());}
        LinearLayout labels=column();labels.setPadding(dp(CARD_INSET),dp(20),dp(CARD_INSET),dp(20));TextView name=text(title,22,text);
        if(help==null){labels.addView(name);}else{LinearLayout titleRow=row();titleRow.addView(name,new LinearLayout.LayoutParams(-2,-2,1));View info=helpAction(title,help);info.setTag(tag.replace("settings-open-","settings-card-help-"));titleRow.addView(info,new LinearLayout.LayoutParams(dp(36),Math.max(name.getLineHeight(),dp(HELP_SIZE))));labels.addView(titleRow,new LinearLayout.LayoutParams(-2,-2));}
        if(enabled!=null){Button state=stateButton(tag.replace("settings-open-","settings-toggle-"),title,enabled,change,true);LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);bp.topMargin=dp(12);labels.addView(state,bp);}
        else if("settings-open-accent".equals(tag)){View swatch=new View(activity);swatch.setTag("settings-accent-preview");swatch.setContentDescription(I18n.t(R.string.accent_title));GradientDrawable color=shape(AccentColors.tone(ThemeSettings.accent(activity),night),16);color.setStroke(Math.max(1,dp(1)),night?0x44FFFFFF:0x16000000);swatch.setBackground(color);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(30),dp(30));cp.topMargin=dp(10);labels.addView(swatch,cp);}
        else if(!value.isEmpty()){TextView summary=text(value,20,muted);summary.setPadding(0,dp(7),0,0);labels.addView(summary);}
        String illustration=SettingsIllustration.forSetting(tag);boolean illustrated=(illustration!=null||art!=null)&&(!SettingsSectionArt.fits(activity.getResources().getConfiguration().screenWidthDp,activity.getResources().getConfiguration().screenHeightDp)||"settings-open-theme".equals(tag)||"settings-open-accent".equals(tag)||"settings-open-climate-large".equals(tag)||"settings-open-climate-strip".equals(tag)||"settings-open-vehicle-menu".equals(tag)||"settings-open-players".equals(tag)||"settings-open-track".equals(tag)||"settings-open-volume".equals(tag)||"settings-open-source".equals(tag)||"settings-open-aux-playback".equals(tag)||"settings-open-obd".equals(tag)||"settings-open-mini-widget".equals(tag));
        boolean compactWidget="settings-open-mini-widget".equals(tag)&&activity.getResources().getConfiguration().screenWidthDp<1050;
        int artWidth=compactWidget?112:160;
        FrameLayout.LayoutParams ll=new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER_VERTICAL);ll.rightMargin=dp(illustrated?artWidth+6:15);tile.addView(labels,ll);
        if(illustrated){View preview=illustration==null?new Preview(art):new SettingsIllustration(activity,illustration,night,accent);FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(dp(artWidth),dp(100),Gravity.RIGHT|Gravity.CENTER_VERTICAL);pp.rightMargin=dp(8);tile.addView(preview,pp);}
        if(action!=null){View corner=icon("corner",control,17);FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(dp(17),dp(17),Gravity.RIGHT|Gravity.BOTTOM);cp.setMargins(0,0,dp(8),dp(8));tile.addView(corner,cp);}return tile;
    }
    Dialog showInformation(String title,View body,Runnable dismissed){return show(title,body,dismissed,true);}
    Dialog showInformation(String title,View body,Runnable dismissed,Button footerAction){return show(title,body,dismissed,true,footerAction);}
    Dialog showWideInformationWithHeaderAction(String title,View body,Runnable dismissed,View action){return show(title,body,dismissed,false,null,action,true);}
    Dialog showWithHeaderAction(String title,View body,Runnable dismissed,View action){return show(title,body,dismissed,false,null,action);}
    Dialog showInformationWithHeaderAction(String title,View body,Runnable dismissed,View action){return show(title,body,dismissed,true,null,action);}
    Dialog showInformationWithHeaderAction(String title,View body,Runnable dismissed,View action,Button footerAction){return show(title,body,dismissed,true,footerAction,action);}
    Dialog show(String title,View body,Runnable dismissed){return show(title,body,dismissed,false);}
    private Dialog show(String title,View body,Runnable dismissed,boolean closeButton){return show(title,body,dismissed,closeButton,null);}
    private Dialog show(String title,View body,Runnable dismissed,boolean closeButton,Button footerAction){return show(title,body,dismissed,closeButton,footerAction,null);}
    private Dialog show(String title,View body,Runnable dismissed,boolean closeButton,Button footerAction,View headerAction){return show(title,body,dismissed,closeButton,footerAction,headerAction,false);}
    private Dialog show(String title,View body,Runnable dismissed,boolean closeButton,Button footerAction,View headerAction,boolean wide){
        Dialog d=new Dialog(activity);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout shell=column();shell.setPadding(dp(DIALOG_INSET),dp(24),dp(DIALOG_INSET),dp(24));shell.setBackground(shape(dialog,28));
        TextView heading=text(title,25,text);heading.setGravity(Gravity.CENTER);heading.setPadding(0,0,0,dp(14));View headingBlock=heading;
        if(headerAction!=null){FrameLayout header=new FrameLayout(activity);int actionWidth=headerAction.getLayoutParams()!=null&&headerAction.getLayoutParams().width>0?headerAction.getLayoutParams().width:touch();heading.setPadding(actionWidth>touch()?0:touch(),0,actionWidth,dp(14));header.addView(heading,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));header.addView(headerAction,new FrameLayout.LayoutParams(actionWidth,touch(),Gravity.RIGHT|Gravity.TOP));header.setMinimumHeight(touch()+dp(8));headingBlock=header;}
        shell.addView(headingBlock,new LinearLayout.LayoutParams(-1,-2));
        ScrollView scroll=new ScrollView(activity);scroll.setVerticalScrollBarEnabled(false);scroll.setHorizontalScrollBarEnabled(false);scroll.setTag("settings-dialog-scroll");scroll.setFillViewport(false);scroll.setClipToPadding(false);scroll.addView(body);shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        boolean showFooter=closeButton&&footerAction!=null;
        if(showFooter){
            LinearLayout actions=row();actions.setTag("settings-help-actions");actions.setGravity(Gravity.CENTER);
            Button close=button(I18n.t(R.string.player_title_help_close),true,()->d.dismiss());close.setTag("settings-help-close");
            actions.addView(footerAction,new LinearLayout.LayoutParams(0,touch(),1));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,touch(),1);cp.leftMargin=dp(12);actions.addView(close,cp);
            LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,touch());fp.topMargin=dp(12);shell.addView(actions,fp);
        }
        int width=activity.getResources().getDisplayMetrics().widthPixels,height=windowHeight();
        int dialogWidth=wide?Math.min(width-layoutDp(48),Math.round(width*.64f)):windowWidth();int measureWidth=View.MeasureSpec.makeMeasureSpec(dialogWidth-dp(DIALOG_INSET*2),View.MeasureSpec.EXACTLY);
        body.measure(measureWidth,View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));headingBlock.measure(measureWidth,View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        int desiredHeight=body.getMeasuredHeight()+headingBlock.getMeasuredHeight()+dp(48)+(showFooter?dp(12)+touch():0);
        int dialogHeight=Math.min(Math.max(dp(170),desiredHeight),Math.min(dp(620),height-dp(48)));
        d.setContentView(backdrop(d,shell,dialogWidth,dialogHeight));fullWindow(d);
        dialogs.add(d);if(activity instanceof SettingsActivity)((SettingsActivity)activity).trackDialog(d);d.setOnDismissListener(v->{dialogs.remove(d);if(dismissed!=null)dismissed.run();});d.show();fullWindow(d);return d;
    }
    /** Keep the widget preview and actions fixed while its catalogue scrolls. */
    Dialog showFixedPanel(View panel,Runnable dismissed){return showFixedPanel(panel,false,dismissed);}
    Dialog showFixedPanel(View panel,boolean compact,Runnable dismissed){
        Dialog d=new Dialog(activity);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        int width=activity.getResources().getDisplayMetrics().widthPixels;
        int w=activity.getResources().getConfiguration().screenWidthDp<660?width-dp(20):Math.min(Math.round(width*.85f),layoutDp(1250));
        if(compact)w=Math.min(w,Math.min(width-layoutDp(24),layoutDp(700)));
        int h=Math.min(dp(compact?540:736),windowHeight()-dp(36));
        d.setContentView(backdrop(d,panel,w,h));fullWindow(d);dialogs.add(d);
        d.setOnDismissListener(v->{dialogs.remove(d);dismissed.run();});
        d.show();fullWindow(d);return d;
    }
    private android.content.Context pickerContext() {
        ContextThemeWrapper context = new ContextThemeWrapper(activity,
                night ? android.R.style.Theme_Material : android.R.style.Theme_Material_Light);
        android.content.res.Configuration config = new android.content.res.Configuration();
        config.setLocale(I18n.russian() ? new java.util.Locale("ru") : java.util.Locale.ENGLISH);
        context.applyOverrideConfiguration(config);
        return context;
    }

    void pickPastDate(java.util.Calendar value, Runnable selected) {
        CalendarView calendar = new CalendarView(pickerContext());
        calendar.setTag("settings-calendar");
        calendar.setMaxDate(System.currentTimeMillis());
        calendar.setDate(Math.min(value.getTimeInMillis(),calendar.getMaxDate()), false, true);
        java.util.Calendar day = java.util.Calendar.getInstance();
        day.setTimeInMillis(calendar.getDate());
        calendar.setOnDateChangeListener((v,y,m,d) -> day.set(y,m,d));
        showPicker(calendar, () -> {
            value.set(day.get(java.util.Calendar.YEAR), day.get(java.util.Calendar.MONTH),
                    day.get(java.util.Calendar.DAY_OF_MONTH));
            selected.run();
        });
    }

    void pickTime(java.util.Calendar value, Runnable selected) {
        TimePicker clock = new TimePicker(pickerContext());
        clock.setTag("settings-clock");
        clock.setIs24HourView(true);
        clock.setHour(value.get(java.util.Calendar.HOUR_OF_DAY));
        clock.setMinute(value.get(java.util.Calendar.MINUTE));
        showPicker(clock, () -> {
            clock.clearFocus();
            value.set(java.util.Calendar.HOUR_OF_DAY,clock.getHour());
            value.set(java.util.Calendar.MINUTE,clock.getMinute());
            value.set(java.util.Calendar.SECOND,0);
            value.set(java.util.Calendar.MILLISECOND,0);
            selected.run();
        });
    }

    private void showPicker(View picker, Runnable accepted) {
        boolean ru = I18n.russian();
        Dialog d = new Dialog(activity);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout shell = column();
        shell.setPadding(dp(16), dp(8), dp(16), dp(12));
        shell.setBackground(shape(dialog,20));
        // Android's picker has a native minimum size independent of the head unit's UI scale.
        int available = activity.getResources().getDisplayMetrics().widthPixels - dp(64);
        picker.measure(View.MeasureSpec.makeMeasureSpec(available,View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        // CalendarView reports zero height when measured before attachment on some Android versions.
        boolean calendar = picker instanceof CalendarView;
        float density = activity.getResources().getDisplayMetrics().density;
        int width = Math.min(available,calendar ? Math.round(336*density) : picker.getMeasuredWidth());
        int height = calendar ? Math.round(336*density) : picker.getMeasuredHeight();
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(picker,new FrameLayout.LayoutParams(-1,height,Gravity.CENTER_HORIZONTAL));
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout actions = row();
        Button cancel = button(ru?"Отмена":"Cancel",false,d::dismiss);
        Button save = button(ru?"Выбрать":"Select",true,() -> { accepted.run(); d.dismiss(); });
        save.setTag("settings-picker-select");
        actions.addView(cancel,new LinearLayout.LayoutParams(0,touchTarget(),1));
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0,touchTarget(),1);
        right.leftMargin = dp(10);
        actions.addView(save,right);
        shell.addView(actions);
        d.setContentView(backdrop(d,shell,width+dp(32),height+touchTarget()+dp(32)));
        fullWindow(d);
        dialogs.add(d);
        d.setOnDismissListener(v -> dialogs.remove(d));
        d.show();
        fullWindow(d);
    }

    private FrameLayout backdrop(Dialog d,View panel,int width,int height){
        FrameLayout overlay=new FrameLayout(activity);overlay.setTag("settings-window-overlay");
        View scrim=new View(activity);scrim.setTag("settings-backdrop");scrim.setBackgroundColor(0x73000000);scrim.setContentDescription(I18n.t(R.string.player_title_help_close));scrim.setOnClickListener(v->d.dismiss());overlay.addView(scrim,new FrameLayout.LayoutParams(-1,-1));
        panel.setClickable(true);overlay.addView(panel,new FrameLayout.LayoutParams(width,height,Gravity.CENTER));overlay.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{int available=b-t-dp(48);if(available>0){FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)panel.getLayoutParams();int fitted=Math.min(height,available);if(lp.height!=fitted){lp.height=fitted;panel.setLayoutParams(lp);}}});return overlay;
    }
    private void fullWindow(Dialog d){Window w=d.getWindow();w.setBackgroundDrawableResource(android.R.color.transparent);w.getDecorView().setPadding(0,0,0,0);w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(0);w.setLayout(-1,-1);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);w.getDecorView().setSystemUiVisibility(activity.getWindow().getDecorView().getSystemUiVisibility());}
    /** Reuses vendor integration controls without replacing their listeners or permission handling. */
    void styleExisting(View view){
        view.setVerticalScrollBarEnabled(false);view.setHorizontalScrollBarEnabled(false);
        if(view instanceof TextView){TextView t=(TextView)view;t.setTypeface(font(activity),Typeface.NORMAL);t.setLetterSpacing(0f);if(view instanceof Button)t.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{muted,text}));else t.setTextColor(text);t.setTextSize(sp(view instanceof Button||"settings-guide-heading".equals(view.getTag())?20:18));}
        if(view instanceof CheckBox){CheckBox b=(CheckBox)view;b.setButtonDrawable(new ToggleDrawable());b.setMinHeight(dp(60));b.setPadding(dp(14),dp(8),dp(14),dp(8));b.setBackground(ripple(field,12));}
        else if(view instanceof Button){Button b=(Button)view;b.setAllCaps(false);b.setBackground(ripple(b.isSelected()?selection:control,24));b.setStateListAnimator(null);b.setMinHeight(touch());b.setPadding(dp(18),dp(8),dp(18),dp(8));}
        if(view instanceof ViewGroup){ViewGroup g=(ViewGroup)view;for(int i=0;i<g.getChildCount();i++)styleExisting(g.getChildAt(i));if(g instanceof LinearLayout&&((LinearLayout)g).getOrientation()==LinearLayout.HORIZONTAL&&g.getChildCount()==2&&g.getChildAt(0) instanceof Button&&g.getChildAt(1) instanceof Button){for(int i=0;i<2;i++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)lp.leftMargin=dp(8);g.getChildAt(i).setLayoutParams(lp);}}}
    }
    private final class ToggleDrawable extends Drawable {
        final Paint p=new Paint(3);
        @Override public boolean isStateful(){return true;}
        @Override protected boolean onStateChange(int[] states){invalidateSelf();return true;}
        @Override public int getIntrinsicWidth(){return dp(74);}
        @Override public int getIntrinsicHeight(){return dp(36);}
        @Override public void draw(Canvas c){boolean on=false,enabled=false;for(int s:getState()){if(s==android.R.attr.state_checked)on=true;if(s==android.R.attr.state_enabled)enabled=true;}Rect b=getBounds();float x=b.left+dp(2),y=b.exactCenterY()-dp(13);p.setColor(on?accent:(night?0xFF4C5055:0xFFD0D4D6));p.setAlpha(enabled?255:90);c.drawRoundRect(x,y,x+dp(58),y+dp(26),dp(13),dp(13),p);p.setColor(Color.WHITE);p.setAlpha(enabled?255:100);c.drawCircle(x+dp(on?44:14),y+dp(13),dp(10),p);}
        @Override public void setAlpha(int a){}@Override public void setColorFilter(ColorFilter f){}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    private final class Symbol extends Drawable {
        final String kind;final Paint p=new Paint(3);final int color;
        Symbol(String k,int c){kind=k;color=c;}
        @Override public int getIntrinsicWidth(){return 32;}
        @Override public int getIntrinsicHeight(){return 32;}
        void drawSized(Canvas c,int x,int y,int size){setBounds(x,y,x+size,y+size);draw(c);}
        @Override public void draw(Canvas c){c.save();Rect b=getBounds();c.translate(b.left,b.top);c.scale(b.width()/32f,b.height()/32f);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.7f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);Path path=new Path();
            switch(kind){
                case "widget":
                    c.drawRoundRect(2,6,30,26,4,4,p);c.drawLine(2,14,30,14,p);
                    c.drawLine(7,10,13,10,p);c.drawLine(17,10,20,10,p);
                    break;
                case "apps":
                    for(int y=5;y<=18;y+=13)for(int x=5;x<=18;x+=13)c.drawRoundRect(x,y,x+9,y+9,2,2,p);
                    break;
                case "gear":c.drawCircle(16,16,9,p);c.drawCircle(16,16,3,p);for(int i=0;i<8;i++){double angle=i*Math.PI/4;c.drawLine(16+(float)Math.cos(angle)*9,16+(float)Math.sin(angle)*9,16+(float)Math.cos(angle)*13,16+(float)Math.sin(angle)*13,p);}break;
                case "adjust":for(int y=7;y<=25;y+=9){c.drawLine(3,y,29,y,p);float x=y==16?22:10;p.setStyle(Paint.Style.FILL);c.drawCircle(x,y,3,p);p.setStyle(Paint.Style.STROKE);}break;
                case "sort":c.drawLine(9,5,9,27,p);c.drawLine(4,10,9,5,p);c.drawLine(14,10,9,5,p);c.drawLine(23,5,23,27,p);c.drawLine(18,22,23,27,p);c.drawLine(28,22,23,27,p);break;
                case "search":c.drawCircle(13,13,8,p);c.drawLine(19,19,28,28,p);break;
                case "bluetooth":path.moveTo(9,8);path.lineTo(24,23);path.lineTo(16,30);path.lineTo(16,2);path.lineTo(24,9);path.lineTo(9,24);c.drawPath(path,p);break;
                case "power":c.drawArc(5,5,27,27,-50,280,false,p);c.drawLine(16,2,16,16,p);break;
                case "demo":c.drawLine(12,3,20,3,p);path.moveTo(13,3);path.lineTo(13,12);path.lineTo(5,25);path.quadTo(3,29,8,29);path.lineTo(24,29);path.quadTo(29,29,27,25);path.lineTo(19,12);path.lineTo(19,3);c.drawPath(path,p);c.drawLine(9,20,23,20,p);break;
                case "display":c.drawCircle(16,16,6,p);for(int i=0;i<8;i++){double a=i*Math.PI/4;c.drawLine(16+(float)Math.cos(a)*11,16+(float)Math.sin(a)*11,16+(float)Math.cos(a)*14,16+(float)Math.sin(a)*14,p);}break;
                case "climate":for(int i=0;i<4;i++){c.save();c.rotate(i*90,16,16);path.reset();path.moveTo(16,16);path.cubicTo(3,17,4,3,13,3);path.cubicTo(18,3,16,10,16,16);p.setStyle(Paint.Style.FILL);c.drawPath(path,p);c.restore();}break;
                case "sound":path.moveTo(3,12);path.lineTo(9,12);path.lineTo(16,6);path.lineTo(16,26);path.lineTo(9,20);path.lineTo(3,20);path.close();c.drawPath(path,p);c.drawArc(14,8,26,24,-55,110,false,p);c.drawArc(17,3,30,29,-55,110,false,p);break;
                case "vehicle":path.moveTo(3,15);path.lineTo(8,7);path.lineTo(24,7);path.lineTo(29,15);path.lineTo(29,26);path.lineTo(23,26);path.lineTo(21,22);path.lineTo(11,22);path.lineTo(9,26);path.lineTo(3,26);path.close();c.drawPath(path,p);c.drawLine(4,15,11,18,p);c.drawLine(11,18,21,18,p);c.drawLine(21,18,28,15,p);break;
                case "system":c.drawRoundRect(3,5,29,25,3,3,p);c.drawLine(11,30,21,30,p);c.drawLine(16,25,16,30,p);c.drawLine(10,11,22,11,p);c.drawLine(10,18,22,18,p);break;
                case "about":c.drawRoundRect(2,8,30,24,8,8,p);p.setStyle(Paint.Style.FILL);for(int x=9;x<=23;x+=7)c.drawCircle(x,16,1.6f,p);break;
                case "engine":path.moveTo(7,10);path.lineTo(12,10);path.lineTo(15,7);path.lineTo(24,7);path.lineTo(24,12);path.lineTo(29,12);path.lineTo(29,24);path.lineTo(11,24);path.lineTo(7,20);path.close();c.drawPath(path,p);c.drawLine(3,12,3,22,p);c.drawLine(3,17,7,17,p);c.drawLine(15,3,23,3,p);c.drawLine(19,3,19,7,p);break;
                case "faults":path.moveTo(16,3);path.lineTo(30,27);path.lineTo(2,27);path.close();c.drawPath(path,p);c.drawLine(16,11,16,18,p);c.drawPoint(16,23,p);break;
                case "list":for(int y=7;y<=25;y+=9){c.drawCircle(5,y,1.2f,p);c.drawLine(11,y,28,y,p);}break;
                case "fuel":c.drawRoundRect(4,4,21,28,2,2,p);c.drawRect(7,7,18,14,p);c.drawLine(2,29,23,29,p);path.moveTo(21,16);path.lineTo(25,16);path.lineTo(25,25);path.quadTo(30,29,30,23);path.lineTo(30,10);path.lineTo(25,5);c.drawPath(path,p);break;
                case "calculate":c.drawRoundRect(6,2,26,30,3,3,p);c.drawLine(10,10,22,10,p);for(int y=16;y<=25;y+=9)for(int x=11;x<=21;x+=10)c.drawCircle(x,y,1.2f,p);break;
                case "check":p.setStrokeWidth(2.2f);path.moveTo(5,17);path.lineTo(12,24);path.lineTo(28,7);c.drawPath(path,p);break;
                case "delete":c.drawLine(5,8,27,8,p);c.drawRoundRect(10,3,22,8,2,2,p);path.moveTo(8,8);path.lineTo(9,29);path.lineTo(23,29);path.lineTo(24,8);c.drawPath(path,p);c.drawLine(13,13,13,24,p);c.drawLine(19,13,19,24,p);break;
                case "can":
                    c.drawRoundRect(2,5,30,27,4,4,p);
                    path.moveTo(6,17);path.lineTo(11,17);path.lineTo(14,10);
                    path.lineTo(18,22);path.lineTo(21,15);path.lineTo(26,15);
                    c.drawPath(path,p);break;
                case "can-timer":
                    c.drawCircle(16,18,11,p);c.drawLine(13,3,19,3,p);c.drawLine(16,3,16,7,p);
                    c.drawLine(16,18,21,13,p);c.drawLine(24,10,27,7,p);break;
                case "can-save":
                    c.drawLine(16,3,16,20,p);path.moveTo(9,13);path.lineTo(16,20);path.lineTo(23,13);
                    c.drawPath(path,p);path.reset();path.moveTo(4,20);path.lineTo(4,26);
                    path.quadTo(4,28,7,28);path.lineTo(25,28);path.quadTo(28,28,28,26);
                    path.lineTo(28,20);c.drawPath(path,p);break;
                case "monthly":
                    c.drawRoundRect(4,5,28,28,4,4,p);
                    c.drawLine(4,11,28,11,p);
                    c.drawLine(10,3,10,7,p);c.drawLine(22,3,22,7,p);
                    c.drawLine(11,20,11,23,p);c.drawLine(16,15,16,23,p);c.drawLine(21,18,21,23,p);
                    break;
                case "history":c.drawArc(5,5,27,27,35,300,false,p);path.moveTo(4,5);path.lineTo(4,12);path.lineTo(11,12);c.drawPath(path,p);c.drawLine(16,10,16,17,p);c.drawLine(16,17,21,20,p);break;
                case "restart":c.drawArc(5,5,27,27,40,285,false,p);path.moveTo(27,3);path.lineTo(27,11);path.lineTo(19,11);c.drawPath(path,p);break;
                case "back":path.moveTo(21,5);path.lineTo(10,16);path.lineTo(21,27);c.drawPath(path,p);break;
                case "help":p.setStrokeWidth(1.4f);c.drawCircle(16,16,12.5f,p);p.setStyle(Paint.Style.FILL);p.setTypeface(font(activity));p.setTextSize(19);p.setFakeBoldText(false);Rect ink=new Rect();p.getTextBounds("?",0,1,ink);c.drawText("?",16-(ink.left+ink.right)/2f,16-(ink.top+ink.bottom)/2f,p);break;
                case "corner":p.setStyle(Paint.Style.FILL);path.moveTo(2,30);path.lineTo(30,2);path.lineTo(30,30);path.close();c.drawPath(path,p);break;
            }c.restore();}
        @Override public void setAlpha(int a){}@Override public void setColorFilter(ColorFilter f){}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    private final class Preview extends View {
        final String kind;final Paint p=new Paint(3);
        Preview(String k){super(activity);kind=k;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void rect(Canvas c,float l,float t,float r,float b,int color){p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRoundRect(l,t,r,b,4,4,p);}
        @Override protected void onDraw(Canvas c){c.save();c.scale(getWidth()/120f,getHeight()/82f);int soft=night?0xFF3A3E43:0xFFE5EAF0;rect(c,4,9,116,73,soft);rect(c,9,14,111,68,night?0xFF292D31:0xFFF8FAFC);p.setColor(muted);p.setStyle(Paint.Style.FILL);p.setTextSize(13);p.setTypeface(font(activity));
            if(kind.equals("display")){rect(c,9,14,60,68,0xFFE5EDF5);rect(c,60,14,111,68,0xFF353B44);p.setColor(0xFFE3BD63);c.drawCircle(32,36,9,p);p.setColor(0xFFC6D1E0);c.drawCircle(87,44,12,p);p.setColor(0xFF353B44);c.drawCircle(93,39,11,p);}
            else if(kind.equals("climate")){p.setColor(text);c.drawText("22°",18,45,p);c.drawText("24°",77,45,p);new Symbol("climate",accent).drawSized(c,49,28,21);for(int i=0;i<5;i++)rect(c,33+i*12,55,40+i*12,58,i<3?accent:soft);}
            else if(kind.equals("sound")){for(int i=0;i<9;i++){float h=8+(float)Math.sin(i*.85)*13+16;rect(c,18+i*10,41-h/2,23+i*10,41+h/2,i%3==0?accent:soft);}}
            else if(kind.equals("vehicle")){new Symbol("vehicle",muted).drawSized(c,38,20,46);}
            else{rect(c,17,23,65,28,soft);rect(c,17,35,103,40,soft);rect(c,17,49,78,54,soft);rect(c,86,49,103,59,accent);}c.restore();}
    }
}
