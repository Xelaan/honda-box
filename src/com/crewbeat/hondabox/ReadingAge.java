package com.crewbeat.hondabox;

import android.graphics.Color;

/** Presentation age is independent of the shorter validity window used by calculations. */
final class ReadingAge {
    static int level(long updatedAt,long now){
        if(updatedAt<=0||updatedAt>now)return 2;
        long age=now-updatedAt;return age<10000?0:age<30000?1:2;
    }
    static int color(long updatedAt,long now,ThemeSettings.Palette p){
        return color(updatedAt,now,p.text,p.muted,p.card);
    }
    static int color(long updatedAt,long now,int text,int muted,int card){int level=level(updatedAt,now);if(level==0)return text;if(level==1)return muted;return Color.rgb((Color.red(muted)+Color.red(card))/2,(Color.green(muted)+Color.green(card))/2,(Color.blue(muted)+Color.blue(card))/2);}
    private ReadingAge(){}
}
