package com.crewbeat.hondabox;

import android.content.Context;
import android.graphics.*;
import android.util.LruCache;
import android.view.View;

/** Section artwork: a fixed side illustration on ultrawide screens, a small header illustration otherwise. */
final class SettingsSectionArt extends View {
    private static final int[] ART={R.drawable.settings_section_display,R.drawable.settings_section_climate,
        R.drawable.settings_section_sound,R.drawable.settings_section_vehicle,
        R.drawable.settings_section_system,R.drawable.settings_section_about};
    private static final LruCache<Integer,Artwork> CACHE=new LruCache<>(3);
    private final Bitmap bitmap;
    private final boolean header;
    private final Rect source;
    private static final class Artwork {
        final Bitmap bitmap;final Rect content;
        Artwork(Bitmap bitmap){this.bitmap=bitmap;content=contentBounds(bitmap);}
    }
    private static Rect contentBounds(Bitmap bitmap){
        int w=bitmap.getWidth(),h=bitmap.getHeight();int[] pixels=new int[w*h],rows=new int[h],columns=new int[w];bitmap.getPixels(pixels,0,w,0,0,w,h);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)if((pixels[y*w+x]>>>24)>=96){rows[y]++;columns[x]++;}
        int left=w,top=h,right=-1,bottom=-1;
        for(int x=0;x<w;x++)if(columns[x]>=Math.max(2,h/100)){left=Math.min(left,x);right=x;}
        for(int y=0;y<h;y++)if(rows[y]>=Math.max(2,w/100)){top=Math.min(top,y);bottom=y;}
        if(right<left||bottom<top)return new Rect(0,0,w,h);
        int pad=Math.max(2,Math.min(w,h)/50);return new Rect(Math.max(0,left-pad),Math.max(0,top-pad),Math.min(w,right+pad+1),Math.min(h,bottom+pad+1));
    }
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);

    static boolean fits(int widthDp,int heightDp){return widthDp>=1100&&heightDp>0&&widthDp/(float)heightDp>=2.25f;}
    static int widthDp(int widthDp,int heightDp){return Math.round(Math.min(widthDp*.19f,heightDp*.6f));}

    SettingsSectionArt(Context context,int section,boolean night){this(context,section,night,false);}
    SettingsSectionArt(Context context,int section,boolean night,boolean header){
        super(context);this.header=header;setTag(header?"settings-header-art":"settings-section-art");setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        int resource=ART[Math.max(0,Math.min(section,ART.length-1))];Artwork cached=CACHE.get(resource);
        if(cached==null){BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
            BitmapFactory.decodeResource(getResources(),resource,options);options.inSampleSize=1;
            while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>640)options.inSampleSize*=2;
            options.inJustDecodeBounds=false;cached=new Artwork(BitmapFactory.decodeResource(getResources(),resource,options));CACHE.put(resource,cached);}
        bitmap=cached.bitmap;source=header?cached.content:new Rect(0,0,bitmap.getWidth(),bitmap.getHeight());
        if(night)paint.setColorFilter(new ColorMatrixColorFilter(new ColorMatrix(new float[]{
            .72f,0,0,0,0, 0,.76f,0,0,0, 0,0,.82f,0,0, 0,0,0,.92f,0})));
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);if(bitmap==null)return;
        float margin=(header?4:12)*getResources().getDisplayMetrics().density;
        float availableWidth=getWidth()-margin*2,availableHeight=header?getHeight()-margin*2:getHeight()*.64f;
        float ratio=Math.min(availableWidth/source.width(),availableHeight/source.height());
        float w=source.width()*ratio,h=source.height()*ratio;
        float x=(getWidth()-w)/2,y=(getHeight()-h)/2;
        canvas.drawBitmap(bitmap,source,new RectF(x,y,x+w,y+h),paint);
    }
}
