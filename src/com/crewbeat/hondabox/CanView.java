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
        Field(String id,String ru,String en,String format,Evidence evidence){
            this.id=id;this.ru=ru;this.en=en;this.format=format;this.evidence=evidence;
        }
    }
    private static final Field[][] GROUPS={
        {
            new Field("odometer","Пробег","Odometer","odo",V),
            new Field("trip_a","Пробег A","Trip A","km",V),
            new Field("trip_b","Пробег B","Trip B","km",V),
            new Field("range","Запас хода","Range","odo",V),
            new Field("average_a","Расход A","Trip A average","average",V),
            new Field("average_b","Расход B","Trip B average","average",V),
            new Field("speed_a","Ср. скорость A","Trip A avg speed","speed",V),
            new Field("minutes","Работа двигателя","Engine runtime","min",L),
            new Field("selector","Селектор АКПП","Gear selector","selector",L),
            new Field("rpm","Обороты","Engine speed","rpm",V),
            new Field("coolant","Охлаждающая жидкость","Coolant","temp",V),
            new Field("intake","Воздух на впуске","Intake air","temp",V)
        },{
            new Field("speed","Скорость","Vehicle speed","speed",L),
            new Field("dash_speed","Спидометр","Speedometer","speed",L),
            new Field("gear","Передача","Gear","gear",L),
            new Field("brake","Тормоз","Brake pedal","pressed",V),
            new Field("brake_input","Усилие тормоза","Brake input","raw",L),
            new Field("accelerator","Педаль газа","Accelerator","pressed",L),
            new Field("wheel_0","Переднее левое","Front left","wheel",L),
            new Field("wheel_1","Переднее правое","Front right","wheel",L),
            new Field("tachometer","Тахометр","Tachometer","rpm",V),
            new Field("wheel_2","Заднее левое","Rear left","wheel",L),
            new Field("wheel_3","Заднее правое","Rear right","wheel",L),
            new Field("vtec","Клапан VTEC","VTEC valve","bool",T),
            new Field("brake_switch","Выключатель тормоза","Brake switch","bool",V),
            new Field("brake_copy","Усилие · дубль","Brake input copy","raw",L),
            new Field("reverse","Задний ход","Reverse","bool",T)
        },{
            new Field("lights","Свет","Lights","lights",L),
            new Field("turns","Поворотники","Turn signals","turns",T),
            new Field("wipers","Дворники","Wipers","wipers",T),
            new Field("belt_lamp","Индикатор ремня","Seat belt light","bool",L),
            new Field("belt_warning","Сигнал ремня","Belt warning","bool",L),
            new Field("handbrake","Ручник","Parking brake","bool",T),
            new Field("ac","Компрессор A/C","A/C compressor","bool",T),
            new Field("cruise_main","Круиз-контроль","Cruise main","bool",T),
            new Field("cruise_button","Кнопка круиза","Cruise button","button",T)
        },{
            new Field("tank","Оценка уровня","Fuel estimate","pct",L),
            new Field("range","Запас хода","Range","odo",V),
            new Field("fuel_counter","Счётчик топлива","Fuel counter","count",L),
            new Field("fuel_raw","Уровень · код","Level code","raw",L),
            new Field("float","Поплавок · код","Sender code","raw",L),
            new Field("pressure_raw","Давление · код","Barometer code","raw",T)
        }
    };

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
    private void request(){
        if(client.requestCanCapture())nextAt=SystemClock.elapsedRealtime()+intervalSeconds*1000L;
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
        tabs(tr("Приборка","Cluster"),tr("Движение","Driving"),tr("Кузов","Body"),tr("Топливо","Fuel"));
        renderedTab=tab;
        Field[] fields=GROUPS[tab];
        for(int i=0;i<fields.length;i+=columns){
            final int start=i;
            add(()->row(fields,start));
        }
        finish();
        list.setSelectionFromTop(index,top);
    }
    private String confidence(Field field){
        return field.evidence==V?tr("Проверено","Verified"):field.evidence==L?tr("Вероятно","Likely"):tr("Проверить","To verify");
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
    private View card(Field field){
        CanReading r=current==null?null:current.readings.get(field.id);
        String title=tr(field.ru,field.en),text=r==null?"—":format(field,r.value);
        FrameLayout frame=new FrameLayout(activity);
        frame.setTag("can-card-"+field.id);
        frame.setBackground(ui.ripple(ui.card,14));frame.setFocusable(true);
        LinearLayout content=ui.column();content.setPadding(ui.dp(16),ui.dp(12),ui.dp(14),ui.dp(12));
        frame.addView(content);
        TextView caption=line(title,18,ui.text);
        content.addView(caption);
        TextView value=line(text,text.length()>12?23:28,r==null?ui.muted:ui.text);
        value.setFontFeatureSettings("tnum");value.setTag("can-value-"+field.id);
        value.setPadding(0,ui.dp(6),0,ui.dp(5));content.addView(value);
        int tint=field.evidence==V?(ui.night?0xFF6ACBA1:0xFF25825C):
                field.evidence==L?ui.accent:(ui.night?0xFFFFBF70:0xFFAD6217);
        LinearLayout foot=ui.row();
        View dot=new View(activity);dot.setBackground(ui.shape(r==null?ui.muted:tint,4));
        foot.addView(dot,new LayoutParams(ui.dp(7),ui.dp(7)));
        String label=r==null?tr("Нет данных","No data"):confidence(field)+" · "+source(r);
        TextView note=line(label,14,ui.muted);note.setPadding(ui.dp(7),0,ui.dp(9),0);
        foot.addView(note,weight());content.addView(foot);
        FrameLayout.LayoutParams corner=new FrameLayout.LayoutParams(ui.dp(15),ui.dp(15),Gravity.BOTTOM|Gravity.END);
        corner.setMargins(0,0,ui.dp(6),ui.dp(6));
        frame.addView(ui.icon("corner",ui.muted,15),corner);
        frame.setContentDescription(title+", "+text+", "+label);
        frame.setOnClickListener(v->details(field,title));
        return frame;
    }

    private String format(Field f,double x){
        int n=(int)x;
        switch(f.format){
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
                    case 0x0200:return "R ?";
                    case 0x0400:return "N";
                    case 0x0800:return "D";
                    case 0x0010:return "S";
                }
                break;
            case "lights":
                switch(n){
                    case 0:return tr("Выкл. ?","Off ?");
                    case 1:return tr("Габариты","Position");
                    case 2:return tr("Ближний","Low beam");
                    case 3:return tr("Дальний ?","High beam ?");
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
            case "lights":return tr("Код света не позволяет отдельно распознать режим AUTO.",
                    "The lighting code cannot distinguish AUTO.");
            case "selector":return tr("Положение R ещё не проверяли. Неизвестные положения показаны кодом.",
                    "R is unverified. Unknown positions appear as codes.");
            case "handbrake":return tr("На этом Accord бит оставался нулевым даже при затянутом ручнике. Требуется проверка.",
                    "This bit stayed zero even with the parking brake applied on this Accord. Needs verification.");
            case "gear":return tr("Предполагаемая включённая передача. Положение селектора показано отдельно.",
                    "Possible engaged gear. The selector is shown separately.");
            case "fuel_counter":return tr("Гипотеза — 0,1 мл на единицу. Счётчик может обнуляться или переполняться.",
                    "Possibly 0.1 mL per unit. The counter may reset or wrap.");
            case "tank":case "float":case "fuel_raw":
                return tr("Сигналы уровня требуют калибровки. Расчётный бак Honda Box не меняется.",
                        "The level signals still need calibration. The Honda Box tank estimate is unchanged.");
            case "pressure_raw":return tr("Возможно, атмосферное давление. Связь с наружной температурой не подтверждена.",
                        "Possibly barometric pressure. Outdoor temperature is unconfirmed.");
            case "brake_input":case "brake_copy":return tr("Показан код. Единица измерения неизвестна.",
                    "Raw code. The unit is unknown.");
            case "belt_lamp":case "belt_warning":return tr("Возможный сигнал предупреждения о ремне.",
                    "Possible seat belt warning signal.");
        }
        if(f.format.equals("wheel"))return tr("Расположение колёс ещё нужно проверить.","Wheel order still needs verification.");
        if(f.evidence==T)return tr("Гипотеза по данным других моделей Honda. Требуется проверка на Accord CU2.",
                "Based on other Honda models. Needs verification on the Accord CU2.");
        return "";
    }
    private void details(Field field,String title){
        LinearLayout body=ui.column();
        CanReading r=current==null?null:current.readings.get(field.id);
        CanReading before=previous==null?null:previous.readings.get(field.id);
        ui.add(body,ui.text(confidence(field),17,ui.muted));
        if(r==null){
            ui.add(body,ui.text(current==null?tr("Сначала нажмите «Обновить».","Tap Refresh first."):
                    tr("Нет данных в последнем снимке.","Missing from the latest capture."),20,ui.text));
        }else{
            ui.add(body,ui.text(format(field,r.value)+"   ·   "+date(current.capturedAtMs,"HH:mm:ss"),24,ui.text));
            if(r.minimum!=r.maximum)ui.add(body,ui.text(tr("Мин. и макс.  ","Min and max  ")+
                    format(field,r.minimum)+" / "+format(field,r.maximum),17,ui.muted));
            ui.add(body,ui.text(source(r)+tr("   ·   Замеров ","   ·   Samples ")+r.samples,17,ui.muted));
            TextView bytes=ui.text(r.lastFrame,19,ui.text);
            bytes.setTypeface(android.graphics.Typeface.MONOSPACE);
            bytes.setTextIsSelectable(true);ui.add(body,bytes);
        }
        if(before!=null)ui.add(body,ui.text(tr("Ранее  ","Previous  ")+format(field,before.value)+
                "   ·   "+date(previous.capturedAtMs,"HH:mm:ss"),18,ui.muted));
        String note=hint(field);
        if(!note.isEmpty())ui.add(body,ui.text(note,17,ui.muted));
        ui.showInformation(title,body,null);
    }
    void help(){
        String text=tr("«Обновить» один раз считывает CAN на Accord CU2. Обычный опрос OBD ненадолго приостанавливается и затем возобновляется. Время снимка указано над вкладками.\n\n"+
                "Нажмите карточку для сравнения с предыдущим снимком и просмотра байтов. «Проверено» означает совпадение с приборкой или OBD, «Вероятно» — совпадение по поведению, «Проверить» — гипотезу.\n\n"+
                "Кнопка сохранения добавит в лог до восьми последних снимков. Данные CAN не меняют пробег, поездки и бак в приложении.",
                "Refresh reads the Accord CU2 CAN bus once. Normal OBD polling pauses briefly, then resumes. Capture time appears above the tabs.\n\n"+
                "Tap a card to compare with the previous capture and see the bytes. Verified values match the cluster or OBD. Likely values follow expected changes. To verify marks hypotheses.\n\n"+
                "Save log includes up to eight recent snapshots. CAN readings leave app mileage, trips and fuel estimates unchanged.");
        ui.showInformation("CAN",ui.text(text,18,ui.text),null);
    }
}
