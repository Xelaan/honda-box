package com.crewbeat.hondabox;

import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import android.widget.LinearLayout.LayoutParams;
import com.crewbeat.vehicle.api.VehicleDataClient;
import com.crewbeat.vehicle.api.VehicleDataClient.*;
import java.util.*;

/** Read-only CU2 measurements. Never publish a manual snapshot as a dashboard reading. */
final class CanView extends HistoryPanel {
    private enum Evidence { VERIFIED, LIKELY, TEST }
    private static final Evidence V=Evidence.VERIFIED, L=Evidence.LIKELY, T=Evidence.TEST;

    private static final class Field {
        final String id,ru,en,format;
        final Evidence evidence;
        final int[] ids;
        Field(String id,String ru,String en,String format,Evidence evidence,int... ids){
            this.id=id;this.ru=ru;this.en=en;this.format=format;this.evidence=evidence;this.ids=ids;
        }
        boolean matches(int canId){
            for(int id:ids)if(id==canId)return true;
            return ids.length==0;
        }
    }
    private static final Field BRIGHTNESS=new Field("illumination_raw","Яркость приборки","Cluster brightness","brightness",T);
    private static final Field[][] GROUPS={
        {
            new Field("odometer","Пробег","Odometer","odo",V),
            new Field("trip_a","Пробег A","Trip A","km",V),
            new Field("trip_b","Пробег B","Trip B","km",V),
            new Field("range","Запас хода","Range","odo",V),
            new Field("average_a","Расход A","Trip A average","average",V),
            new Field("average_b","Расход B","Trip B average","average",V),
            new Field("speed_a","Ср. скорость A","Trip A avg speed","speed",V),
            new Field("minutes","Работа двигателя","Engine runtime","min",V),
            new Field("selector","Селектор АКПП","Gear selector","selector",V),
            new Field("rpm","Обороты","Engine speed","rpm",V),
            new Field("coolant","Охлаждающая жидкость","Coolant","temp",V),
            new Field("intake","Воздух на впуске","Intake air","temp",V),
            BRIGHTNESS,
            new Field("alert_raw","Предупреждение","Cluster alert","alert",T),
            new Field("washer_low","Мало омывайки?","Washer fluid low?","flag",T)
        },{
            new Field("speed","Скорость","Vehicle speed","speed",V),
            new Field("dash_speed","Спидометр","Speedometer","speed",V),
            new Field("gear","Передача","Gear","gear",V),
            new Field("steering_angle","Угол руля","Steering angle","angle",V),
            new Field("steering_rate","Скорость руля","Steering rate","rate",T),
            new Field("eps_raw","ЭУР · код","EPS code","raw",T),
            new Field("wheels_moving","Движение колёс","Wheels moving","bool",L),
            new Field("dash_fine","Скорость · точно","Cluster speed","wheel",L),
            new Field("rolling_distance","Счётчик пути","Distance counter","metres",L),
            new Field("brake","Тормоз","Brake pedal","pressed",V),
            new Field("brake_input","Усилие тормоза","Brake input","raw",V),
            new Field("accelerator","Педаль газа","Accelerator","pressed",V),
            new Field("wheel_0","Переднее левое","Front left","wheel",V),
            new Field("wheel_1","Переднее правое","Front right","wheel",V),
            new Field("tachometer","Тахометр","Tachometer","rpm",V),
            new Field("wheel_2","Заднее левое","Rear left","wheel",V),
            new Field("wheel_3","Заднее правое","Rear right","wheel",V),
            new Field("vtec","Клапан VTEC","VTEC valve","bool",T),
            new Field("brake_switch","Выключатель тормоза","Brake switch","bool",V),
            new Field("brake_copy","Усилие · дубль","Brake input copy","raw",V),
            new Field("reverse","Задний ход","Reverse","bool",V)
        },{
            new Field("lights","Свет","Lights","lights",V),
            new Field("front_fog","Передние ПТФ","Front fog lights","bool",L),
            new Field("turns","Поворотники","Turn signals","turns",V),
            new Field("wipers","Дворники","Wipers","wipers",T),
            new Field("belt_lamp","Индикатор ремня","Seat belt light","bool",V),
            new Field("belt_warning","Сигнал ремня","Belt warning","bool",V),
            new Field("handbrake","Ручник","Parking brake","bool",V),
            new Field("ac","Компрессор A/C","A/C compressor","bool",V),
            new Field("cruise_main","Круиз · MAIN","Cruise main","bool",V),
            new Field("cruise_button","Кнопка круиза","Cruise button","button",L),
            new Field("hazards","Аварийка","Hazards","hazard",L),
            new Field("cruise_active","Круиз активен","Cruise active","flag",T),
            new Field("trunk","Багажник","Trunk","trunk",T),
            new Field("door_fl","Передняя левая","Front left door","door",V),
            new Field("door_fr","Передняя правая","Front right door","door",V),
            new Field("washer_low","Мало омывайки?","Washer fluid low?","flag",T),
            new Field("door_rl","Задняя левая","Rear left door","door",V),
            new Field("door_rr","Задняя правая","Rear right door","door",V),
            BRIGHTNESS
        },{
            new Field("tank","Оценка уровня","Fuel estimate","pct",V),
            new Field("range","Запас хода","Range","odo",V),
            new Field("fuel_counter","Счётчик топлива","Fuel counter","count",V),
            new Field("fuel_raw","Уровень · код","Level code","raw",V),
            new Field("float","Поплавок · код","Sender code","raw",V),
            new Field("pressure_raw","Давление · код","Barometer code","raw",T),
            new Field("instant","Мгн. расход","Instant fuel","instant",T),
            new Field("instant_raw","Расход · код","Fuel use code","hex",T),
            new Field("rolling_distance","Счётчик пути","Distance counter","metres",L)
        },{
            test("all","Все изменения","All changes"),
            test("doors","Двери и багажник","Doors and trunk",0x374,0x405),
            test("brightness","Яркость","Brightness",0x294),
            test("front_fog","Передние ПТФ","Front fog lights",0x374,0x1A6,0x294),
            test("rear_fog","Задний ПТФ","Rear fog light",0x1A6,0x294),
            test("rear_belts","Задние ремни","Rear seat belts",0x305,0x374,0x405),
            test("washer","Омывайка","Washer fluid",0x405),
            test("parking","Парктроники","Parking sensors",0x374,0x405),
            test("ambient","За бортом","Outside temp.",0x294,0x374,0x454)
        }
    };

    private static Field test(String key,String ru,String en,int... ids){return new Field(key,ru,en,"test",T,ids);}
    private static final int COMPARE=GROUPS.length-1;
    private List<CanChange> changes=Collections.emptyList();
    private boolean comparable;
    private final int columns;
    private final TextView status;
    private final Button refresh;
    private final View save;
    private final ImageButton timer;
    private int intervalSeconds;
    private long nextAt;
    private CanCapture current,previous;
    private int renderedTab=-1;

    CanView(DuduSettingsUi style,VehicleDataClient provider,LinearLayout actions,int width,Runnable export){
        super(style,provider,"can");
        columns=width>=600?3:width>=330?2:1;
        save=ui.headerIcon("can-save",I18n.t(R.string.obd_fuel_save_log),export);
        save.setTag("can-export");actions.addView(save);
        timer=ui.iconButton("can-timer",tr("Интервал обновления","Refresh interval"),this::chooseInterval);
        timer.setTag("can-interval");
        actions.addView(timer,new LayoutParams(ui.touchTarget(),ui.touchTarget()));
        refresh=ui.button(tr("Обновить","Refresh"),true,this::request);
        refresh.setTag("can-refresh");
        LayoutParams p=new LayoutParams(-2,-2);p.leftMargin=ui.dp(10);actions.addView(refresh,p);
        status=ui.text("",16,ui.muted);
        status.setPadding(0,ui.dp(6),0,ui.dp(12));
        status.setTag("can-status");
        render();
    }
    private void request(){request("");}
    private void request(String label){
        if(client.requestCanCapture(label))nextAt=SystemClock.elapsedRealtime()+intervalSeconds*1000L;
        else Toast.makeText(activity,
                tr("Адаптер занят или отключён. Повторите позже.","Adapter busy or disconnected. Try again shortly."),
                Toast.LENGTH_SHORT).show();
        render();
    }
    void stopTimer(){
        intervalSeconds=0;nextAt=0;
        timer.setSelected(false);
    }
    private String timing(CanTiming t){
        String ms=tr(" мс"," ms");
        return tr("Вход в CAN  ","Enter CAN  ")+t.enterMs+ms+
                tr("   ·   Приём  ","   ·   Capture  ")+t.monitorMs+ms+
                tr("   ·   Возврат к OBD  ","   ·   Resume OBD  ")+t.restoreMs+ms;
    }
    private void chooseInterval(){
        LinearLayout body=ui.column();
        ui.add(body,ui.text(tr("Таймер действует до выхода с экрана CAN. Каждый снимок ненадолго прерывает опрос OBD.",
                "The timer stops when you leave CAN. Each capture briefly pauses OBD polling."),17,ui.muted));
        if(current!=null&&current.timing!=null)ui.add(body,ui.text(timing(current.timing),17,ui.text));
        for(int seconds:new int[]{0,30,60}){
            String label=seconds==0?tr("Вручную","Manual"):tr("Каждые ","Every ")+seconds+tr(" с"," s");
            View row=ui.choiceRow("can-interval-"+seconds,label,intervalSeconds==seconds,null,()->{
                ui.close();
                stopTimer();
                if(seconds>0){
                    intervalSeconds=seconds;
                    timer.setSelected(true);
                    nextAt=SystemClock.elapsedRealtime()+seconds*1000L;
                    if(current==null&&refresh.isEnabled()){request();return;}
                }
                render();
            });
            ui.add(body,row);
        }
        ui.showInformation(tr("Интервал обновления","Refresh interval"),body,null);
    }
    private void enabled(View v,boolean on){
        if(v.isEnabled()!=on){v.setEnabled(on);v.setAlpha(on?1f:.4f);}
    }
    private String summary(CanCapture snap,boolean connected,boolean busy){
        if(!client.canCaptureAvailable())return tr("Нужна сборка с поддержкой OBD.","Requires a build with OBD support.");
        if(busy)return tr("Идёт захват CAN…","Capturing CAN…");
        String prefix=demo?tr("Демо · ","Demo · "):connected?"":tr("Нет связи · ","Offline · ");
        if(snap==null)return connected?prefix+tr("Нажмите «Обновить» для разового чтения CAN.","Tap Refresh for a single CAN capture."):
                tr("Подключите OBD-адаптер, чтобы прочитать CAN.","Connect your OBD adapter to read CAN.");
        String time=date(snap.capturedAtMs,"dd.MM HH:mm:ss");
        if(snap.readings.isEmpty()){
            switch(snap.monitor.outcome){
                case CANCELLED:return prefix+time+tr(" · Захват прерван"," · Interrupted");
                case ADAPTER_UNSUPPORTED:return prefix+tr("Адаптер не поддерживает захват CAN.","Adapter does not support CAN capture.");
                case ERROR:return prefix+time+tr(" · Ошибка чтения CAN"," · CAN read failed");
                default:return prefix+time+tr(" · Нет подходящих кадров CU2"," · No matching CU2 frames");
            }
        }
        String elapsed=snap.timing==null?"":"   ·   "+number(snap.timing.totalMs()/1000d,2)+tr(" с"," s");
        return prefix+tr("Снимок ","Snapshot ")+time+tr("   ·   Кадров ","   ·   Frames ")+snap.frames+"   ·   ID "+snap.identifiers+elapsed;
    }
    @Override void render(){update(client.snapshot(),SystemClock.elapsedRealtime());}
    // Use the existing foreground tick. No timer thread, background jobs or catch-up bursts.
    void update(Snapshot state,long now){
        boolean live=demo||state.phase==Phase.LIVE;
        boolean ready=live&&client.canCaptureAvailable();
        boolean busy=client.canCaptureRunning();
        List<CanCapture> snapshots=client.canCaptures();
        int n=snapshots.size();
        CanCapture next=n==0?null:snapshots.get(n-1);
        if(!ready||(next!=current&&next!=null&&next.readings.isEmpty()))stopTimer();
        boolean allowed=ready&&!busy&&!client.fuelSampling().busy&&!client.fuelReport().running&&!client.faults().reading;
        if(intervalSeconds>0&&allowed&&now>=nextAt&&box.hasWindowFocus()&&ui.dialogs.isEmpty()){
            nextAt=now+intervalSeconds*1000L;
            if(client.requestCanCapture()){render();return;}
        }
        enabled(timer,ready);enabled(refresh,allowed);enabled(save,n>0&&!demo&&!busy);
        String label=busy?tr("Чтение…","Reading…"):tr("Обновить","Refresh");
        if(!label.contentEquals(refresh.getText()))refresh.setText(label);
        String message=summary(next,live,busy);
        if(intervalSeconds>0)message+=tr("   ·   Авто ","   ·   Auto ")+intervalSeconds+tr(" с"," s");
        if(!message.contentEquals(status.getText()))status.setText(message);
        if(current==next&&renderedTab==tab)return;
        int index=renderedTab==tab?list.getFirstVisiblePosition():0;
        int top=renderedTab==tab&&list.getChildCount()>0?list.getChildAt(0).getTop():0;
        current=next;previous=n<2?null:snapshots.get(n-2);
        begin("",null,null);
        header.addView(status,weight());
        tabs(tr("Приборка","Cluster"),tr("Движение","Driving"),tr("Кузов","Body"),tr("Топливо","Fuel"),tr("Сверка","Compare"));
        if(tab==COMPARE){
            comparable=current!=null&&current.canCompare(previous);
            changes=comparable?current.changesSince(previous):Collections.emptyList();
            note(comparable?stamp(previous)+"   →   "+stamp(current):
                    tr("Сделайте два снимка. Меняйте только один параметр за раз.",
                            "Take two snapshots. Change one setting at a time."));
        }
        renderedTab=tab;
        Field[] fields=GROUPS[tab];
        for(int i=0;i<fields.length;i+=columns){
            final int start=i;
            add(()->row(fields,start));
        }
        finish();
        list.setSelectionFromTop(index,top);
    }
    // Lever markings verified on the CU2. The decoder already separates the turn signal bits.
    private static String verifiedWiperMode(int code){
        switch(code){
            case 0x08:return "AUTO";
            case 0x10:return "LO";
            case 0x18:return "HI";
            default:return null;
        }
    }
    // CU2 cluster dimmer codes. The scale has no confirmed percentage conversion.
    static String brightnessLevel(int code){
        return code>=1&&code<=150?code+" / 150":null;
    }
    // This is a cluster message code, not a door bitmask. Other alerts have distinct codes.
    String clusterDoorStatus(int code){
        switch(code){
            case 0x00:return tr("Двери закрыты","Doors closed");
            case 0x57:return tr("Открыта дверь","Door open");
            default:return null;
        }
    }
    private Evidence evidence(Field field,CanReading reading){
        if(reading==null)return field.evidence;
        int code=(int)reading.value;
        if(field==BRIGHTNESS&&brightnessLevel(code)!=null)return V;
        if("alert_raw".equals(field.id)&&clusterDoorStatus(code)!=null)return V;
        if("wipers".equals(field.id)&&verifiedWiperMode(code)!=null)return V;
        return field.evidence;
    }
    private String confidence(Evidence evidence){
        return evidence==V?tr("Проверено","Verified"):evidence==L?tr("Вероятно","Likely"):tr("Проверить","To verify");
    }
    private String source(CanReading value){return String.format(Locale.ROOT,"0x%03X",value.canId);}
    private View row(Field[] fields,int start){
        LinearLayout row=ui.row();
        row.setPadding(0,0,0,ui.dp(14));
        for(int i=0;i<columns;i++){
            LayoutParams p=weight();if(i>0)p.leftMargin=ui.dp(14);
            row.addView(start+i<fields.length?card(fields[start+i]):new View(activity),p);
        }
        return row;
    }
    private CanReading reading(CanCapture snap,Field field){
        if(snap==null)return null;
        if("instant".equals(field.id)){
            CanReading distance=snap.readings.get("instant_l100");
            return distance!=null?distance:snap.readings.get("instant_lph");
        }
        return snap.readings.get(field.id);
    }
    private String display(CanCapture snap,Field field,CanReading r){
        if("instant".equals(field.id))
            return "≈ "+number(r.value,1)+(snap.readings.containsKey("instant_l100")?
                    tr(" л/100 км"," L/100 km"):tr(" л/ч"," L/h"));
        return format(field,"hazards".equals(field.id)?r.maximum:r.value);
    }
    private String stamp(CanCapture snap){
        String time=date(snap.capturedAtMs,"HH:mm:ss");
        for(Field f:GROUPS[COMPARE])if(f.id.equals(snap.label))return time+" · "+tr(f.ru,f.en);
        return time;
    }
    private int changedCount(Field field){
        int count=0;
        for(CanChange c:changes)if(field.matches(c.canId))count++;
        return count;
    }
    private String ids(Field field){
        if(field.ids.length==0)return tr("Все ID","All IDs");
        StringBuilder s=new StringBuilder();
        for(int id:field.ids){
            if(s.length()>0)s.append(" · ");
            s.append(String.format(Locale.ROOT,"0x%03X",id));
        }
        return s.toString();
    }
    private View card(Field field){
        boolean test="test".equals(field.format);
        CanReading r=test?null:reading(current,field);
        String title=tr(field.ru,field.en),text=r==null?"—":display(current,field,r);
        if(test)text=comparable&&current.canCompare(previous,field.ids)
                ?tr("Изменено байтов · ","Changed bytes · ")+changedCount(field):tr("Сравнить","Compare");
        FrameLayout frame=new FrameLayout(activity);
        frame.setTag("can-card-"+field.id);
        frame.setBackground(ui.ripple(ui.card,14));frame.setFocusable(true);
        LinearLayout content=ui.column();content.setPadding(ui.dp(16),ui.dp(12),ui.dp(14),ui.dp(12));
        frame.addView(content);
        TextView caption=line(title,18,ui.text);
        content.addView(caption);
        TextView value=line(text,test?20:text.length()>12?23:28,test?ui.accent:r==null?ui.muted:ui.text);
        value.setFontFeatureSettings("tnum");value.setTag("can-value-"+field.id);
        value.setPadding(0,ui.dp(6),0,ui.dp(5));content.addView(value);
        Evidence level=evidence(field,r);
        int tint=level==V?(ui.night?0xFF6ACBA1:0xFF25825C):
                level==L?ui.accent:(ui.night?0xFFFFBF70:0xFFAD6217);
        LinearLayout foot=ui.row();
        View dot=new View(activity);dot.setBackground(ui.shape(r==null?ui.muted:tint,4));
        foot.addView(dot,new LayoutParams(ui.dp(7),ui.dp(7)));
        String label=test?ids(field):r==null?tr("Нет данных","No data"):confidence(level)+" · "+source(r);
        TextView note=line(label,14,ui.muted);note.setPadding(ui.dp(7),0,ui.dp(9),0);
        foot.addView(note,weight());content.addView(foot);
        FrameLayout.LayoutParams corner=new FrameLayout.LayoutParams(ui.dp(15),ui.dp(15),Gravity.BOTTOM|Gravity.END);
        corner.setMargins(0,0,ui.dp(6),ui.dp(6));
        frame.addView(ui.icon("corner",ui.muted,15),corner);
        frame.setContentDescription(title+", "+text+", "+label);
        frame.setOnClickListener(v->{if(test)compare(field,title);else details(field,title);});
        return frame;
    }

    private String format(Field f,double x){
        int n=(int)x;
        switch(f.format){
            case "angle":return "≈ "+(x<0?"→ ":x>0?"← ":"")+number(Math.abs(x),1)+"°";
            case "rate":return number(x,0)+"°"+tr("/с","/s");
            case "metres":return n+tr(" м"," m");
            case "brightness":
                String level=brightnessLevel(n);
                if(level!=null)return level;
                break;
            case "alert":
                String doors=clusterDoorStatus(n);
                if(doors!=null)return doors;
                // Fall through to the raw code for other cluster messages.
            case "hex":return String.format(Locale.ROOT,"0x%02X · %d",n,n);
            case "door":return n==1?tr("Открыта","Open"):tr("Закрыта","Closed");
            case "trunk":return n==1?tr("Открыт","Open"):tr("Закрыт","Closed");
            case "flag":return n==1?tr("Да","Yes"):tr("Нет","No");
            case "hazard":return n==1?tr("Оба сигнала","Both sides"):tr("Не замечена","Not seen");
            case "odo":return n+tr(" км"," km");
            case "km":return km(x);
            case "speed":return number(x,1)+tr(" км/ч"," km/h");
            case "wheel":return number(x,2)+tr(" км/ч"," km/h");
            case "rpm":return n+tr(" об/мин"," rpm");
            case "min":return n+tr(" мин"," min");
            case "average":return number(x,1)+tr(" л/100 км"," L/100 km");
            case "temp":return n+" °C";
            case "pct":return number(x,1)+" %";
            case "bool":return n==1?tr("Вкл.","On"):tr("Выкл.","Off");
            case "pressed":return n==1?tr("Нажата","Pressed"):tr("Отпущена","Released");
            case "gear":return n==0?tr("Нет","None"):String.valueOf(n);
            case "selector":
                switch(n){
                    case 0x0100:return "P";
                    case 0x0200:return "R";
                    case 0x0400:return "N";
                    case 0x0800:return "D";
                    case 0x0010:return "S";
                }
                break;
            case "lights":
                switch(n){
                    case 0:return tr("Выкл.","Off");
                    case 1:return tr("Габариты","Position");
                    case 2:return tr("Ближний","Low beam");
                    case 3:return tr("Дальний","High beam");
                }
                break;
            case "turns":
                switch(n){
                    case 0:return tr("Выкл.","Off");
                    case 1:return tr("Левый","Left");
                    case 2:return tr("Правый","Right");
                    case 3:return tr("Оба","Both");
                }
                break;
            case "wipers":
                String mode=verifiedWiperMode(n);
                if(mode!=null)return mode;
                if(n==0x0c)return tr("Прерывисто","Intermittent");
                if(n==0x1c)return tr("Разово","Single wipe");
                break;
            case "button":
                switch(n){
                    case 0:return tr("Нет","None");
                    case 2:return "MAIN";
                    case 4:return "CANCEL";
                    case 6:return "SET−";
                    case 8:return "RES+";
                }
                break;
            default:return String.valueOf(n);
        }
        return String.format(Locale.ROOT,"0x%02X",n);
    }
    private String hint(Field f){
        switch(f.id){
            case "steering_angle":return tr("Поворот руля. Стрелка показывает направление. Влево — плюс, вправо — минус. Масштаб 0,1° требует сверки по известному углу.",
                    "The arrow shows steering direction. Left is positive and right is negative. The 0.1° scale needs a reference turn.");
            case "steering_rate":return tr("Предполагаемая скорость поворота. При неподвижном руле возможны небольшие колебания.",
                    "Estimated rotation rate. Small variations are possible while holding the wheel still.");
            case "eps_raw":return tr("Возможно, связан с электроусилителем. Назначение и единицы неизвестны.",
                    "May be related to power steering. Meaning and units are unknown.");
            case "rolling_distance":return tr("Короткий счётчик с предполагаемым шагом 10 м. Цикл 2,56 км. Возможен сброс при запуске.",
                    "Short counter with an estimated 10 m step. Wraps at 2.56 km and may reset on startup.");
            case "dash_fine":return tr("Дробное значение для сравнения со спидометром.","Fractional reading for comparison with the speedometer.");
            case "wheels_moving":return tr("Порог срабатывания на малой скорости ещё неизвестен.","The low-speed threshold is unknown.");
            case "hazards":return tr("За время снимка оба поворотника должны включиться одновременно. Короткий снимок может пропустить вспышку.",
                    "Detects both turn signals on together during the capture. A short capture may miss a flash.");
            case "cruise_active":return tr("Предполагаемый сигнал удержания скорости. Переключатель MAIN показан отдельно.",
                    "Possible speed hold signal. The MAIN switch has a separate card.");
            case "illumination_raw":return tr("Байт 2. Подтверждённый диапазон яркости приборки — 1–150. За его пределами показан исходный код.",
                    "Byte 2. The verified cluster brightness range is 1–150. Values outside this range appear as raw codes.");
            case "alert_raw":return tr("Байт 5. При закрытых дверях код 0x00 (0). При открытии любой двери — 0x57 (87). На вкладке «Кузов» видно, какая дверь открыта. Другие значения требуют проверки.",
                    "Byte 5 reads 0x00 (0) with all doors closed and 0x57 (87) when any door opens. See Body to identify the open door. Other values need verification.");
            case "washer_low":return tr("Бит 0 байта 5 может относиться к другому предупреждению. Сравните до доливки и после исчезновения сообщения на приборке.",
                    "Byte 5, bit 0 may reflect a different warning. Compare before refilling and after the message clears on the cluster.");
            case "trunk":return tr("Проверьте на стоянке, открывая и закрывая только багажник.",
                    "While parked, compare with just the trunk open and closed.");
            case "instant":return tr("Оценка по изменению счётчика за один снимок. Шаг 0,1 мл и время между кадрами приблизительны. До 5 км/ч показываем л/ч. Короткие и неполные серии могут дать прочерк.",
                    "Estimate from the counter during one snapshot. The 0.1 mL step and frame spacing are approximate. Uses L/h below 5 km/h. Short or incomplete samples can leave a dash.");
            case "instant_raw":return tr("Байт 6 менялся на ходу. Его связь с расходом пока не подтверждена.",
                    "Byte 6 changed while moving. Its relation to fuel use is unconfirmed.");
            case "front_fog":return tr("Байт 3, бит 0 (маска 0x01). Сверьте с индикатором на приборке при выключенной задней ПТФ.",
                    "Byte 3, bit 0 (mask 0x01). Check against the cluster indicator with the rear fog light off.");
            case "lights":return tr("Код света не позволяет отдельно распознать режим AUTO.",
                    "The lighting code cannot distinguish AUTO.");
            case "selector":return tr("Положение селектора передаётся отдельно от сигнала «Задний ход».",
                    "The selector position and the Reverse card use separate signals.");
            case "cruise_main":return tr("Показывает, включён ли главный переключатель круиз-контроля.",
                    "Shows whether the main cruise control switch is on.");
            case "cruise_button":return tr("Коды кнопок MAIN, CANCEL, SET− и RES+ ещё нужно сверить на Accord CU2.",
                    "The MAIN, CANCEL, SET− and RES+ button codes still need verification on the Accord CU2.");
            case "gear":return tr("Включённая передача. Положение селектора показано отдельно.",
                    "Engaged gear. The selector is shown separately.");
            case "fuel_counter":return tr("Показан код счётчика. Масштаб 0,1 мл на единицу ещё нужно уточнить. Счётчик может обнуляться или переполняться.",
                    "Raw count. The scale of 0.1 mL per unit needs verification. The counter may reset or wrap.");
            case "tank":case "float":case "fuel_raw":
                return tr("Для точного перевода показаний в литры нужна калибровка. Расчётный бак Honda Box не меняется.",
                        "Converting the level to litres requires calibration. The Honda Box tank estimate is unchanged.");
            case "pressure_raw":return tr("Возможно, атмосферное давление. Связь с наружной температурой не подтверждена.",
                        "Possibly barometric pressure. Outdoor temperature is unconfirmed.");
            case "brake_input":case "brake_copy":return tr("Показан код. Единица измерения неизвестна.",
                    "Raw code. The unit is unknown.");
            case "belt_lamp":case "belt_warning":return tr("Сигнал предупреждения о ремне.",
                    "Seat belt warning signal.");
        }
        if(f.evidence==T)return tr("Гипотеза по данным других моделей Honda. Требуется проверка на Accord CU2.",
                "Based on other Honda models. Needs verification on the Accord CU2.");
        return "";
    }
    private String testHint(String test){
        switch(test){
            case "doors":return tr("На стоянке сделайте снимок с закрытыми дверями. Откройте одну дверь или багажник и повторите. Сравните код приборки в 0x374 с битами 0x405.",
                    "While parked, capture with all doors closed. Open one door or the trunk and capture again. Compare the cluster code in 0x374 with the bits in 0x405.");
            case "brightness":return tr("Измените только яркость приборки, оставив свет включённым.",
                    "Leave the lights on and change only the instrument brightness.");
            case "front_fog":return tr("Переключите только передние ПТФ. Проверьте бит 0 байта 3 в 0x374 (маска 0x01).",
                    "Toggle only the front fog lights. Check byte 3, bit 0 of 0x374 (mask 0x01).");
            case "rear_fog":return tr("Переключите только задний противотуманный фонарь.",
                    "Change only the rear fog light.");
            case "rear_belts":return tr("Измените состояние одного заднего ремня на стоянке.",
                    "Change one rear belt buckle while parked.");
            case "washer":return tr("Сравните до доливки и после исчезновения предупреждения.",
                    "Compare before filling and after the warning clears.");
            case "parking":return tr("Сравните снимки с предупреждением парктроников и без него.",
                    "Compare captures with and without the parking sensor warning.");
            case "ambient":return tr("Запишите температуру с приборки для каждого снимка. Код наружной температуры пока не найден.",
                    "Note the cluster temperature for each snapshot. The outdoor temperature signal is unknown.");
            default:return tr("В списке только биты, которые были стабильны в обоих снимках и изменились между ними.",
                    "Only bits stable within both snapshots and different between them are listed.");
        }
    }
    private void compare(Field field,String title){
        LinearLayout body=ui.column();
        ui.add(body,ui.text(testHint(field.id),18,ui.text));
        if(field.ids.length!=0)ui.add(body,ui.text(tr("Поиск по выбранным ID. Назначение битов нужно подтвердить.",
                "Searching selected IDs. Bit meanings are unconfirmed."),16,ui.muted));
        if(current==null||previous==null){
            ui.add(body,ui.text(tr("Сделайте два снимка с этой меткой.","Take two captures with this label."),17,ui.muted));
        }else{
            ui.add(body,ui.text(stamp(previous)+"   →   "+stamp(current),17,ui.muted));
            if(!current.canCompare(previous,field.ids)){
                ui.add(body,ui.text(tr("Не хватает повторяющихся кадров.","Insufficient repeated frames."),18,ui.muted));
            }else if(changedCount(field)==0){
                ui.add(body,ui.text(tr("Устойчивых изменений не найдено.","No stable changes found."),18,ui.muted));
            }else{
                ui.add(body,ui.text(tr("ID · байт    Было → стало    Маска изменений",
                        "ID · byte    Before → after    Changed bits"),16,ui.muted));
                for(CanChange change:changes)if(field.matches(change.canId)){
                    TextView line=ui.text(String.format(Locale.ROOT,"0x%03X · %d    %02X → %02X    0x%02X",
                            change.canId,change.position,change.from,change.to,change.mask),18,ui.text);
                    line.setTypeface(android.graphics.Typeface.MONOSPACE);ui.add(body,line);
                }
            }
        }
        Button take=ui.button(tr("Снять с меткой","Capture and label"),true,()->{
            ui.close();stopTimer();request(field.id);
        });
        enabled(take,refresh.isEnabled());
        take.setTag("can-labeled-capture");
        ui.showInformation(title,body,null,take);
    }
    private void details(Field field,String title){
        LinearLayout body=ui.column();
        CanReading r=reading(current,field);
        CanReading before=reading(previous,field);
        Evidence level=evidence(field,r);
        ui.add(body,ui.text(confidence(level),17,ui.muted));
        if(r==null){
            ui.add(body,ui.text(current==null?tr("Сначала нажмите «Обновить».","Tap Refresh first."):
                    tr("Нет данных в последнем снимке.","Missing from the latest capture."),20,ui.text));
        }else{
            ui.add(body,ui.text(display(current,field,r)+"   ·   "+stamp(current),24,ui.text));
            if(r.minimum!=r.maximum)ui.add(body,ui.text(tr("Мин. и макс.  ","Min and max  ")+
                    format(field,r.minimum)+" / "+format(field,r.maximum),17,ui.muted));
            ui.add(body,ui.text(source(r)+tr("   ·   Замеров ","   ·   Samples ")+r.samples,17,ui.muted));
            TextView bytes=ui.text(r.lastFrame,19,ui.text);
            bytes.setTypeface(android.graphics.Typeface.MONOSPACE);
            bytes.setTextIsSelectable(true);ui.add(body,bytes);
        }
        if(before!=null)ui.add(body,ui.text(tr("Ранее  ","Previous  ")+display(previous,field,before)+
                "   ·   "+stamp(previous),18,ui.muted));
        String note=level==V&&"wipers".equals(field.id)
                ?tr("Положение переключателя дворников","Wiper lever position")+String.format(Locale.ROOT," · 0x%02X",(int)r.value)
                :hint(field);
        if(!note.isEmpty())ui.add(body,ui.text(note,17,ui.muted));
        ui.showInformation(title,body,null);
    }
    void help(){
        String text=tr("«Обновить» один раз считывает CAN на Accord CU2. Обычный опрос OBD ненадолго приостанавливается и затем возобновляется. Время снимка указано над вкладками.\n\n"+
                "Нажмите карточку для сравнения с предыдущим снимком и просмотра байтов. «Проверено» означает совпадение с приборкой, положением переключателя или данными OBD, «Вероятно» — совпадение по поведению, «Проверить» — гипотезу.\n\n"+
                "Во вкладке «Сверка» откройте тест и сделайте два снимка с меткой. Меняйте только один параметр. В списке видны устойчивые изменения между двумя последними снимками. Метка сохраняется в логе.\n\n"+
                "Кнопка сохранения добавит в лог до восьми последних снимков. Данные CAN не меняют пробег, поездки и бак в приложении.",
                "Refresh reads the Accord CU2 CAN bus once. Normal OBD polling pauses briefly, then resumes. Capture time appears above the tabs.\n\n"+
                "Tap a card to compare with the previous capture and see the bytes. Verified values match the instrument cluster, controls or OBD readings. Likely values follow expected changes. To verify marks hypotheses.\n\n"+
                "Open Compare, choose a test and take two labeled captures. Change one setting at a time. Compare shows stable differences between the last two captures. The log keeps the labels.\n\n"+
                "Save log includes up to eight recent snapshots. CAN readings leave app mileage, trips and fuel estimates unchanged.");
        ui.showInformation("CAN",ui.text(text,18,ui.text),null);
    }
}
