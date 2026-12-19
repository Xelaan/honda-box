package com.crewbeat.hondabox;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.util.*;

/** A single row shared by the live overlay and the interactive settings preview. */
final class MiniWidgetStrip extends LinearLayout {
    private final MiniWidget config;
    private final boolean preview;
    private final float density;
    private boolean night;
    private List<String> previous;
    private int previousWidth;
    MiniWidgetStrip(Context c,MiniWidget config,boolean night,boolean preview){
        super(c);this.config=config;this.night=night;this.preview=preview;
        density=getResources().getDisplayMetrics().density;setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        for(String id:config.fields){
            TextView v=new TextView(c);v.setTypeface(DuduSettingsUi.font(c));v.setSingleLine();
            v.setGravity(Gravity.CENTER);v.setIncludeFontPadding(false);v.setFontFeatureSettings("tnum");
            v.setTag("mini-reading-"+id);v.setMaxLines(1);
            addView(v,new LayoutParams(-2,-2));
        }
        if(config.interactive){
            TextView more=new TextView(c);
            more.setText("⋮");more.setGravity(Gravity.CENTER);more.setIncludeFontPadding(false);
            more.setTag("mini-more");more.setContentDescription(I18n.t(R.string.mini_settings));
            addView(more,new LayoutParams(-2,-2));
        }
    }
    private int px(float dp){return Math.round(dp*density);}
    boolean render(List<String> data,boolean dark,int width){
        if(previousWidth==width&&previous!=null&&previous.equals(data)&&dark==night)return false;
        previousWidth=width;previous=data;night=dark;
        GradientDrawable bg=new GradientDrawable();bg.setCornerRadius(px(12));bg.setColor(config.fill(dark));
        if(preview){
            // Show the real strip height while keeping a generous touch target for dragging.
            int inset=Math.max(0,px(44)-stripHeight(config.textDp()));
            LayerDrawable plate=new LayerDrawable(new Drawable[]{bg});
            plate.setLayerInset(0,0,inset/2,0,inset-inset/2);
            setBackground(plate);
        }else setBackground(bg);
        for(int i=0;i<data.size();i++){
            TextView v=(TextView)getChildAt(i);String id=config.fields.get(i);
            v.setText(data.get(i));v.setTextColor(config.textColor(dark));
            v.setContentDescription(MiniWidgetData.name(getContext(),id)+" "+data.get(i));
            if(!config.background)v.setShadowLayer(px(1.5f),0,0,config.lightText(dark)?0xB0000000:0xBFFFFFFF);
            else v.setShadowLayer(0,0,0,0);
        }
        layoutAt(1);
        if(!preview&&getMeasuredWidth()>width&&width>0){
            float ratio=(width-2f)/getMeasuredWidth();
            layoutAt(ratio);
            if(getMeasuredWidth()>width)layoutAt(ratio*(width-2f)/getMeasuredWidth()*.98f);
        }
        return true;
    }
    private int stripHeight(float font){return px(font*1.84f);}
    private void layoutAt(float scale){
        float font=config.textDp()*scale;
        int space=px(font*.35f),icon=px(font*1.12f),height=stripHeight(font);
        setPadding(px(font*.14f),0,px(font*.14f),0);
        for(int i=0;i<getChildCount();i++){
            TextView v=(TextView)getChildAt(i);
            v.setPadding(space,0,space,0);v.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(font));
            if(i==config.fields.size()){
                v.setTextColor(config.textColor(night));v.setMinWidth(height);
                v.setMinHeight(preview?Math.max(height,px(44)):height);
                v.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(font*1.25f));
                v.setShadowLayer(px(1.5f),0,0,config.lightText(night)?0xB0000000:0xBFFFFFFF);
                continue;
            }
            v.setCompoundDrawables(new MiniWidgetIcon(config.fields.get(i),icon),null,null,null);
            v.setCompoundDrawablePadding(px(font*.23f));v.setMinHeight(preview?Math.max(height,px(44)):height);
        }
        measure(MeasureSpec.UNSPECIFIED,MeasureSpec.UNSPECIFIED);
    }
}
