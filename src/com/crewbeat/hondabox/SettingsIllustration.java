package com.crewbeat.hondabox;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Flat, theme-aware miniatures of the affected panels; no decorative dashboard shell. */
final class SettingsIllustration extends View {
    private final String kind;
    private final boolean night;
    private final int accent;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    SettingsIllustration(Context c,String kind,boolean night,int accent){
        super(c);this.kind=kind;this.night=night;this.accent=accent;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

    }
    static String forSetting(String tag){
        if(tag.startsWith("settings-open-"))tag=tag.substring(14);
        switch(tag){
            case "climate-large":case "climate-large-enabled":return "large";
            case "climate-strip":case "climate-strip-enabled":return "strip";
            case "climate-strip-autohide":return "fold";
            case "climate-strip-expand":return "buttons";
            case "climate-strip-button-hide":return "button-hide";
            case "volume":case "volume-enabled":return "volume";
            case "volume-pinned":return "pin";
            case "track":case "track-enabled":return "track";
            case "source":case "source-enabled":return "source";
            case "source-keep-off":return "off";
            case "players":case "players-enabled":return "player";
            case "hide-player-aux":return "hide-player";
            case "android-media":case "android-metadata-enabled":return "android";
            case "aux-playback":case "aux-pause-android":return "pause";
            case "vehicle-menu":case "vehicle-menu-enabled":return "menu";
            case "compatibility":case "process-as-honda-accord":return "compatibility";
            case "obd":return "obd";
            case "mini-widget":return "mini-widget";
            case "background":case "background-autostart":return "boot";
            case "background-recovery":return "recovery";
            default:return null;
        }
    }
    private void rect(Canvas c,float l,float t,float r,float b,float radius,int color){paint.setStyle(Paint.Style.FILL);paint.setColor(color);c.drawRoundRect(l,t,r,b,radius,radius,paint);}
    private void line(Canvas c,float x,float y,float xx,float yy,int color,float width){paint.setStyle(Paint.Style.STROKE);paint.setColor(color);paint.setStrokeWidth(width);paint.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,xx,yy,paint);paint.setStyle(Paint.Style.FILL);}
    private void text(Canvas c,String s,float x,float y,float size,int color){paint.setStyle(Paint.Style.FILL);paint.setColor(color);paint.setTypeface(DuduSettingsUi.font(getContext()));paint.setTextSize(size);c.drawText(s,x,y,paint);}
    private void triangle(Canvas c,float x,float y,int color){paint.setColor(color);Path p=new Path();p.moveTo(x,y);p.lineTo(x,y+12);p.lineTo(x+10,y+6);p.close();c.drawPath(p,paint);}
    @Override protected void onDraw(Canvas c){
        c.save();float scale=Math.min(getWidth()/240f,getHeight()/108f);c.translate((getWidth()-240*scale)/2,(getHeight()-108*scale)/2);c.scale(scale,scale);
        int frame=night?0xFF454B54:0xFFDCE3EA;
        rect(c,3,5,237,103,10,frame);rect(c,5,7,235,101,8,night?0xFF292E35:0xFFF7F9FB);
        c.save();c.translate(12,15);c.scale(216f/128f,78f/55f);c.translate(-56,-25);
        int screen=night?0xFF292D32:0xFFEAF0F4,surface=night?0xFF444B55:Color.WHITE,muted=night?0xFF848D99:0xFFBBC9D4,ink=night?0xFFE4E9F0:0xFF657380;
        rect(c,56,25,184,80,3,screen);
        // A faint home layout supplies context; blue identifies the part controlled by this setting.
        rect(c,61,30,96,72,2,night?0xFF31363C:0xFFDCE5ED);line(c,103,40,172,40,muted,1);line(c,103,51,161,51,muted,1);line(c,103,62,177,62,muted,1);
        switch(kind){
            case "mini-widget":
                rect(c,59,26,181,38,3,surface);
                String[] glyphs={MiniWidget.TIME,MiniWidget.DISTANCE,"speed"};
                String[] readings={"18 min","12 km","48 km/h"};
                for(int i=0;i<3;i++){
                    int x=62+i*38;MiniWidgetIcon icon=new MiniWidgetIcon(glyphs[i],9);
                    icon.setBounds(x,27,x+9,36);icon.draw(c);text(c,readings[i],x+10,34,6,ink);
                }
                break;
            case "large":
                rect(c,59,34,181,77,3,surface);rect(c,111,36,129,37.5f,1,muted);
                text(c,"22°",65,65,15,ink);text(c,"24°",153,65,15,ink);
                text(c,"A/C",66,45,5,accent);text(c,"AUTO",153,45,5,accent);
                for(int i=0;i<5;i++)rect(c,100+i*8,41,104+i*8,43,1,i==2?accent:muted);
                fan(c,104,62,accent,5);for(int i=0;i<7;i++)rect(c,115+i*4,61,117+i*4,63,1,i<4?accent:muted);break;
            case "strip":case "buttons":case "button-hide":
                rect(c,69,65,171,77,3,surface);line(c,71,76,169,76,accent,2);text(c,"22°",78,74,8,ink);text(c,"24°",147,74,8,ink);fan(c,123,71,accent,4);
                if(!kind.equals("strip")){rect(c,56,65,67,77,3,kind.equals("buttons")?accent:muted);rect(c,173,65,184,77,3,kind.equals("buttons")?accent:muted);line(c,59,71,63,68,surface,1);line(c,63,68,65,71,surface,1);line(c,176,70,179,73,surface,1);line(c,179,73,181,70,surface,1);}
                break;
            case "fold":
                rect(c,69,55,171,66,3,muted);rect(c,105,74,135,78,2,accent);line(c,120,62,120,71,accent,2);line(c,116,68,120,72,accent,2);line(c,120,72,124,68,accent,2);break;
            case "volume":case "pin":
                rect(c,61,27,179,40,3,surface);rect(c,81,32,167,35,2,muted);rect(c,81,32,141,35,2,accent);line(c,68,31,72,35,accent,2);line(c,72,31,68,35,accent,2);
                if(kind.equals("pin")){line(c,121,43,121,56,accent,2);line(c,116,43,126,43,accent,2);line(c,117,48,125,48,accent,2);}break;
            case "track":
                rect(c,63,27,177,49,3,surface);rect(c,68,31,82,45,2,accent);text(c,"♪",70,42,12,Color.WHITE);line(c,88,35,165,35,ink,2);line(c,88,41,146,41,muted,2);break;
            case "source":case "off":
                rect(c,83,42,157,63,4,surface);text(c,kind.equals("off")?"AUDIO OFF":"AUX",kind.equals("off")?92:105,56,kind.equals("off")?9:12,accent);break;
            case "player":case "android":case "pause":case "hide-player":
                rect(c,60,28,180,77,3,surface);rect(c,67,34,97,64,3,kind.equals("hide-player")?muted:accent);text(c,"♪",72,57,25,Color.WHITE);line(c,106,36,170,36,ink,2);line(c,106,43,153,43,muted,2);
                if(kind.equals("pause")){rect(c,122,53,126,65,1,accent);rect(c,131,53,135,65,1,accent);}else triangle(c,124,53,accent);
                if(kind.equals("hide-player")){line(c,100,73,140,73,accent,2);line(c,136,69,140,73,accent,2);line(c,136,77,140,73,accent,2);}
                if(kind.equals("android")){rect(c,165,41,181,78,3,ink);rect(c,167,45,179,72,2,surface);text(c,"♪",168,65,14,accent);line(c,157,59,165,59,accent,2);}break;
            case "menu":
                rect(c,77,30,165,75,3,surface);rect(c,81,44,161,57,2,accent);for(int i=0;i<3;i++)line(c,87,38+i*13,148,38+i*13,i==1?Color.WHITE:muted,2);break;
            case "obd":
                rect(c,72,30,167,76,4,surface);rect(c,81,38,111,68,4,ink);rect(c,85,34,107,41,2,muted);for(int x=87;x<107;x+=5)rect(c,x,35,x+2,39,0,screen);
                line(c,91,46,102,59,accent,1.8f);line(c,102,59,96,64,accent,1.8f);line(c,96,64,96,44,accent,1.8f);line(c,96,44,102,49,accent,1.8f);line(c,102,49,91,60,accent,1.8f);
                rect(c,120,41,158,46,2,muted);rect(c,120,53,148,57,2,accent);rect(c,120,63,153,66,1,muted);break;
            case "compatibility":
                rect(c,95,36,145,65,5,surface);line(c,101,43,139,43,accent,2);line(c,101,58,139,58,accent,2);for(int i=0;i<4;i++){line(c,90,40+i*7,96,40+i*7,muted,2);line(c,144,40+i*7,150,40+i*7,muted,2);}text(c,"CAN",107,55,11,ink);break;
            case "boot":case "recovery":
                rect(c,89,29,151,75,4,surface);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3);paint.setColor(accent);c.drawArc(106,37,134,65,kind.equals("boot")?-60:-90,kind.equals("boot")?300:285,false,paint);paint.setStyle(Paint.Style.FILL);
                if(kind.equals("boot"))line(c,120,34,120,49,accent,3);else{line(c,106,47,105,55,accent,2);line(c,105,55,112,53,accent,2);}break;
        }
        c.restore();c.restore();
    }
    private void fan(Canvas c,float x,float y,int color,float r){paint.setColor(color);for(int i=0;i<4;i++){c.save();c.rotate(i*90,x,y);Path p=new Path();p.moveTo(x,y);p.cubicTo(x-r,y+r,x-r,y-r,x,y-r);p.cubicTo(x+r/2,y-r,x,y-r/2,x,y);c.drawPath(p,paint);c.restore();}}
}
