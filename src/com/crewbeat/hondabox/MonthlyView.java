package com.crewbeat.hondabox;

import android.view.*;
import android.widget.*;
import com.crewbeat.vehicle.api.VehicleDataClient;
import com.crewbeat.vehicle.api.VehicleDataClient.TripRecord;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

final class MonthlyView extends HistoryPanel {
    private static final Executor loader=Executors.newSingleThreadExecutor();
    private List<MonthlyTotals> months=Collections.emptyList();
    private int selected, revision;
    private final LinearLayout actions;

    MonthlyView(DuduSettingsUi ui,VehicleDataClient client,LinearLayout actions){
        super(ui,client,"monthly"); this.actions=actions;
        refresh();
    }
    void refresh(){
        int request=++revision;
        FuelJournal example=demo?new FuelJournalStore(activity,true,client.calculatedOdometer()).read():null;
        loader.execute(()->{
            FuelJournal journal=demo?example:new FuelJournalStore(activity,false,null).read();
            List<MonthlyTotals> result=MonthlyTotals.group(System.currentTimeMillis(),TimeZone.getDefault(),
                    client.monthlyTrips(),journal.receipts);
            box.post(()->{
                if(request!=revision||!box.isAttachedToWindow()||demo!=client.snapshot().demo)return;
                long old=months.isEmpty()?0:months.get(selected).start;
                months=result;selected=0;
                for(int i=0;i<months.size();i++)if(months.get(i).start==old)selected=i;
                render();
            });
        });
    }
    private View arrow(boolean previous){
        int index=selected+(previous?1:-1);
        View v=ui.headerIcon("back",previous?tr("Предыдущий месяц","Previous month"):tr("Следующий месяц","Next month"),
                ()->{selected=index;render();});
        v.setTag(previous?"month-previous":"month-next");
        if(!previous)v.setRotation(180);
        v.setEnabled(index>=0&&index<months.size());
        if(!v.isEnabled())v.setAlpha(.25f);
        return v;
    }
    private String spend(MonthlyTotals month){
        List<String> values=new ArrayList<>();
        for(Map.Entry<String,Double> item:month.spent.entrySet())
            values.add(number(item.getValue(),2)+" "+item.getKey());
        return values.isEmpty()?"—":android.text.TextUtils.join(" + ",values);
    }
    @Override void render(){
        if(months.isEmpty())return;
        MonthlyTotals m=months.get(selected);
        begin("",null,null);
        actions.removeAllViews();
        actions.addView(arrow(true));
        TextView month=line(date(m.start,"LLLL yyyy"),21,ui.text);
        month.setTag("month-name");
        month.setGravity(Gravity.CENTER);
        actions.addView(month);
        actions.addView(arrow(false));
        actions.addView(ui.headerIcon("restart",tr("Обновить","Refresh"),this::refresh));
        tabs(tr("Поездки","Driving"),tr("Расходы на топливо","Fuel expenses"));
        if(tab==0){
            stats(tr("Пробег","Distance"),m.trips.isEmpty()?"—":km(m.distance),
                    tr("За рулём","Driving time"),m.seconds>0?duration(m.moving):"—",
                    tr("Топливо","Fuel used"),m.measured>0?litres(m.litres):"—",
                    tr("Оплачено на АЗС","Fuel spend"),m.spent.size()>1?tr("По валютам","By currency"):spend(m));
            if(m.trips.isEmpty())note(tr("За этот месяц нет записанных поездок.","No drives recorded this month."));
            else {
                note(tr("Поездок · ","Trips · ")+m.trips.size()+tr("    Холостой ход · ","    Idle · ")+duration(m.idle)
                        +tr("    Данные расхода · ","    Fuel coverage · ")+(m.seconds>0?number(100*m.measured/m.seconds,1)+"%":"—")
                        +(m.unpriced>0?tr("    Без цены или валюты · ","    Missing price or currency · ")+m.unpriced:""));
                int n=0;
                for(TripRecord t:m.trips){
                    boolean linked=!t.id.isEmpty()||demo;
                    String title=date(t.endedAt,"d MMM, HH:mm")+(linked?"":tr("  ·  Эта поездка","  ·  This Trip"));
                    row("month-trip-"+n++,"vehicle",title,
                            tr("За рулём · ","Driving · ")+duration(t.moving)+tr("    Холостой ход · ","    Idle · ")+duration(t.idle),
                            km(t.distance),t.fuelSeconds>0?litres(t.fuel):"—",ui.text,
                            linked?()->TripTracksView.showRecord(activity,client,ui,"CURRENT",t):null);
                }
            }
        }else{
            stats(tr("Оплачено на АЗС","Fuel spend"),m.spent.size()>1?tr("По валютам","By currency"):spend(m),
                    tr("Заправок","Refills"),""+m.receipts.size(),
                    tr("Куплено","Fuel bought"),litres(m.purchased),
                    tr("Израсходовано","Fuel used"),m.measured>0?litres(m.litres):"—");
            if(m.receipts.isEmpty())note(tr("Расходы появятся после добавления чеков в журнал заправок.",
                    "Add receipts to the fuel journal to see spending here."));
            else {
                if(m.spent.size()>1)note(spend(m));
                if(m.unpriced>0)note(tr("Без цены или валюты, не учтено в расходах · ",
                        "Missing price or currency, excluded from spending · ")+m.unpriced);
                int n=0;
                for(FuelJournal.Entry e:m.receipts){
                    String label=e.full?tr("Полный бак","Full tank"):tr("Долив","Partial fill");
                    row("month-receipt-"+n++,"fuel",label+(e.station.isEmpty()?"":"  ·  "+e.station),
                            date(e.at),litres(e.litres),e.price==null||e.currency.isEmpty()?"—":number(e.price*e.litres,2)+" "+e.currency,
                            ui.text,()->new FuelReceiptEditor(new FuelJournalUi(activity,client,ui),e,null,"",this::refresh).show());
                }
            }
        }
        finish();
    }
    void help(){
        ui.showInformation(tr("По месяцам","Monthly stats"),ui.text(tr(
                "Поездка относится к месяцу её окончания. Учтена и текущая поездка. Время за рулём — время движения. Холостой ход показан отдельно. Расходы считаются по чекам за месяц. Каждая валюта суммируется отдельно.",
                "Each drive counts once in the month it ended. This Trip uses its latest driving date. Driving time counts movement. Idle time is separate. Fuel expenses use receipts dated in the month, grouped by currency."),19,ui.text),null);
    }
}
