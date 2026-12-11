package com.crewbeat.hondabox;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.util.Locale;

/** Original, flat 24-unit automotive symbols. The same vectors are used at all densities. */
final class MiniWidgetIcon extends Drawable {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private final String shape,trip;
    private final int edge;
    private int alpha=255;
    private static final int BLUE=0xFF779EE9, GREEN=0xFF4DB88F, TEAL=0xFF45BCA6,
            AMBER=0xFFF0AA65, CORAL=0xFFEA7482, INDIGO=0xFF858FD9, SKY=0xFF59A9DA;

    MiniWidgetIcon(String id,int size){
        edge=size;shape=kind(id.toLowerCase(Locale.ROOT));
        trip=id.startsWith("calc:trip_a_")?"A":id.startsWith("calc:trip_b_")?"B":"";
        setBounds(0,0,size,size);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
    }
    static String kind(String id){
        if(id.equals("move")||id.equals("cancel")||id.equals("done")||id.equals("plus")||id.equals("minus"))return id;
        if(id.contains("mil")&&!id.contains("mile")||id.contains("check_engine")||id.contains("dtc"))return "engine";
        if(id.contains("gps_compass")||id.contains("latitude")||id.contains("longitude"))return "navigation";
        if(id.contains("altitude"))return "mountain";
        if(id.equals("calc:gps_speed"))return "gps";
        if(id.equals("rpm")||id.contains("rpm"))return "rpm";
        if(id.endsWith("_distance")&&!id.contains("co2"))return "flag";
        if(id.contains("odometer"))return "odometer";
        if(id.contains("distance")&&!id.contains("co2"))return "road";
        if(id.endsWith("_average"))return "average";
        if(id.endsWith("_max"))return "max";
        if(id.contains("speed"))return "speed";
        if(id.equals("clock")||id.endsWith("time")||id.contains("runtime"))return "clock";
        if(id.endsWith("_idle"))return "idle";
        if(id.endsWith("_moving"))return "moving";
        if(id.contains("voltage")||id.contains("battery"))return "bolt";
        if(id.contains("coolant")||id.equals("atf")||id.contains("temp")||id.equals("intake"))return "temp";
        if(id.contains("range"))return "road";
        if(id.contains("trip_")&&id.endsWith("consumption"))return "average-fuel";
        if(id.contains("cost"))return "cost";
        if(id.contains("consumption")||id.contains("rate")||id.contains("economy"))return "drop";
        if(id.contains("fuel")||id.contains("tank"))return "pump";
        if(id.contains("co2")||id.contains("maf")||id.contains("air"))return "air";
        if(id.contains("power")||id.contains("torque")||id.contains("accel")||id.contains("time_"))return "fast";
        if(id.contains("pressure")||id.contains("vacuum")||id.contains("boost")||id.equals("map"))return "dial";
        if(id.contains("load")||id.contains("coverage")||id.contains("throttle"))return "bars";
        return "sensor";
    }
    private void fill(int color){p.setStyle(Paint.Style.FILL);p.setColor(color);p.setAlpha(alpha);}
    private void stroke(int color,float width){fill(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);}
    private void line(Canvas c,float... xy){
        path.reset();path.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);
        if(p.getStyle()==Paint.Style.FILL)path.close();c.drawPath(path,p);
    }
    private void label(Canvas c,String s,float x,float y,float size){
        p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);p.setTypeface(Typeface.DEFAULT_BOLD);c.drawText(s,x,y,p);
    }
    @Override public void draw(Canvas c){
        Rect b=getBounds();c.save();c.translate(b.left,b.top);c.scale(b.width()/24f,b.height()/24f);
        final int white=Color.WHITE;
        switch(shape){
            case "clock":case "idle":
                fill(AMBER);c.drawCircle(12,12,10.7f,p);stroke(white,2.2f);
                if(shape.equals("idle")){c.drawLine(9,8,9,16,p);c.drawLine(15,8,15,16,p);}
                else line(c,12,5.6f,12,12,17.5f,12);break;
            case "flag":
                fill(BLUE);c.drawRoundRect(2.8f,2,5.6f,22.6f,1.4f,1.4f,p);
                line(c,4,2,22,2,17.6f,7.5f,22,13,4,13);break;
            case "odometer":
                fill(INDIGO);c.drawRoundRect(.5f,4,23.5f,20,3,3,p);
                stroke(white,1.5f);for(int x=4;x<22;x+=7)c.drawRoundRect(x-1,8,x+2,16,1.5f,1.5f,p);break;
            case "road":
                fill(BLUE);line(c,7,2,17,2,23.5f,21.5f,.5f,21.5f);
                fill(white);c.drawRect(11.4f,2,12.6f,6,p);c.drawRect(11.15f,9,12.85f,13,p);c.drawRect(10.9f,16,13.1f,21.5f,p);break;
            case "speed":case "rpm":case "average":case "max":case "dial":
                fill(shape.equals("rpm")?CORAL:shape.equals("dial")?INDIGO:GREEN);c.drawCircle(12,12,10.7f,p);
                stroke(white,1.65f);c.drawArc(4.8f,4.8f,19.2f,19.2f,165,210,false,p);
                fill(white);c.drawCircle(12.8f,16.6f,1.7f,p);
                if(shape.equals("rpm")||shape.equals("max"))line(c,11.1f,16,17.5f,8,14.1f,17.6f);
                else line(c,11.3f,17.2f,7.7f,8.7f,14.1f,15.7f);
                if(shape.equals("average")){stroke(white,1.3f);c.drawLine(6,18.5f,18,6.5f,p);}
                if(shape.equals("max")){fill(white);line(c,3,18,6,13,9,18);}
                break;
            case "bolt":fill(TEAL);line(c,13,0,21,0,14.2f,9.5f,20,9.5f,6,24,9.4f,13.5f,3,13.5f);break;
            case "temp":
                stroke(CORAL,2.4f);line(c,9,13,9,3,14,3,14,13);c.drawArc(7,10.5f,16,19.5f,-32,245,false,p);
                fill(CORAL);c.drawCircle(11.5f,15,3,p);c.drawRoundRect(10.5f,7,12.5f,16,1,1,p);
                stroke(CORAL,1.45f);for(int i=0;i<3;i++)c.drawLine(16.5f,4+i*3,19-i%2,4+i*3,p);
                stroke(SKY,1.7f);line(c,2,21.5f,5,20,8.5f,22,12,20,15.5f,22,19,20,22,21.5f);break;
            case "pump":
                fill(TEAL);c.drawRoundRect(2,2,15,22,2.2f,2.2f,p);c.drawRoundRect(.5f,19.7f,16.5f,22,1,1,p);
                fill(white);c.drawRoundRect(4.5f,5,12.5f,10.5f,.8f,.8f,p);
                stroke(TEAL,2);line(c,14,12,17.1f,12,17.1f,17.5f,18.5f,19,20.5f,19,21.5f,17.7f,21.5f,7,17.8f,3.5f);
                fill(TEAL);c.drawCircle(20.5f,8,2.3f,p);break;
            case "drop":case "average-fuel":
                fill(TEAL);path.reset();path.moveTo(12,1);path.cubicTo(9,6,3.6f,10.6f,3.6f,15);path.cubicTo(3.6f,25.4f,20.4f,25.4f,20.4f,15);path.cubicTo(20.4f,10.6f,15,6,12,1);c.drawPath(path,p);
                stroke(white,1.8f);
                if(shape.equals("average-fuel")){c.drawCircle(12,14.5f,4.2f,p);c.drawLine(7.4f,19.2f,16.6f,9.8f,p);}
                else c.drawArc(7.3f,10.3f,17,19.4f,96,83,false,p);break;
            case "cost":fill(AMBER);c.drawCircle(12,12,10.7f,p);fill(white);label(c,"¤",12,17,17);break;
            case "gps":case "navigation":
                fill(SKY);line(c,2,10.3f,22.7f,1.3f,13.5f,22.8f,10.6f,13.4f);break;
            case "mountain":
                fill(BLUE);line(c,0,21,8,6,11,11,15,3,24,21);
                fill(white);line(c,11.8f,12.5f,15,6,18,12.5f,15,11);break;
            case "engine":
                stroke(0xFFE7A53F,2.3f);line(c,5,7,16,7,19,10,22,8,22,18,19,16,17,19,9,19,5,15,5,7);
                c.drawLine(1.5f,9,1.5f,15,p);c.drawLine(1.5f,12,5,12,p);c.drawLine(9,3.5f,14,3.5f,p);c.drawLine(11.5f,3.5f,11.5f,7,p);break;
            case "fast":case "moving":
                stroke(shape.equals("fast")?AMBER:GREEN,3.5f);line(c,4,5,11,12,4,19);line(c,13,5,20,12,13,19);break;
            case "air":
                stroke(SKY,2.2f);c.drawLine(1,8,11,8,p);c.drawArc(8,2,14,8,90,-215,false,p);
                c.drawLine(3,12,19,12,p);c.drawArc(16,6,22,12,90,-180,false,p);
                c.drawLine(1,16,13,16,p);c.drawArc(10,16,16,22,270,205,false,p);break;
            case "bars":
                fill(INDIGO);for(int i=0;i<4;i++)c.drawRoundRect(1.5f+5.6f*i,15-4.3f*i,5.2f+5.6f*i,21,1,1,p);break;
            case "plus":case "minus":
                stroke(white,2.1f);c.drawLine(6.5f,12,17.5f,12,p);
                if(shape.equals("plus"))c.drawLine(12,6.5f,12,17.5f,p);break;
            case "move":
                stroke(white,1.9f);line(c,2,12,22,12);line(c,12,2,12,22);
                line(c,8.5f,5.5f,12,2,15.5f,5.5f);line(c,8.5f,18.5f,12,22,15.5f,18.5f);
                line(c,5.5f,8.5f,2,12,5.5f,15.5f);line(c,18.5f,8.5f,22,12,18.5f,15.5f);break;
            case "done":stroke(white,2.4f);line(c,4,12,9.5f,17.5f,20,6.5f);break;
            case "cancel":stroke(white,2.2f);line(c,5,5,19,19);line(c,19,5,5,19);break;
            default:
                stroke(INDIGO,2.2f);c.drawRoundRect(4,4,20,20,4,4,p);c.drawCircle(12,12,3.1f,p);
                for(int i=8;i<=16;i+=8){c.drawLine(i,1,i,4,p);c.drawLine(i,20,i,23,p);c.drawLine(1,i,4,i,p);c.drawLine(20,i,23,i,p);}
        }
        if(!trip.isEmpty()){
            fill(0xFF4B6389);c.drawCircle(18,17.8f,6.65f,p);fill(white);label(c,trip,18,21.1f,9.3f);
        }
        c.restore();
    }
    @Override public int getIntrinsicWidth(){return edge;}
    @Override public int getIntrinsicHeight(){return edge;}
    @Override public void setAlpha(int a){alpha=a;invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
