package com.crewbeat.hondabox;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import android.widget.LinearLayout.LayoutParams;
import com.crewbeat.hondabox.FuelJournal.Entry;
import com.crewbeat.hondabox.FuelJournal.Interval;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.text.SimpleDateFormat;
import java.util.*;

/** Receipt history and full-to-full intervals share the same editable records. */
final class FuelJournalUi {
    final Activity activity;
    final VehicleDataClient client;
    final DuduSettingsUi ui;
    final boolean demo, ru;
    final FuelJournalStore store;
    final Locale locale;
    private final String device;
    private FuelJournal data;
    private TextView preview,caption;
    private ListView list;
    private TextView empty;
    private LinearLayout header,selector;
    private String selectedEnd;
    private int tab;

    FuelJournalUi(Activity a, VehicleDataClient client, DuduSettingsUi ui) {
        this.activity = a;
        this.client = client;
        this.ui = ui;
        this.demo = client.snapshot().demo;
        this.device = client.selectedDeviceId();
        this.store = new FuelJournalStore(a, demo, client.calculatedOdometer());
        ru = I18n.russian();
        locale = ru ? new Locale("ru") : Locale.ENGLISH;
    }

    boolean current() {
        return demo == client.snapshot().demo && Objects.equals(device, client.selectedDeviceId());
    }

    String tr(String ruText, String enText) { return ru ? ruText : enText; }
    String title() { return tr("Журнал заправок", "Fuel journal"); }
    String date(long at, String pattern) { return new SimpleDateFormat(pattern, locale).format(new Date(at)); }
    String km(double value) { return number(value, 1) + tr(" км", " km"); }
    String volume(double value) { return number(value, 2) + tr(" л", " L"); }
    String rate(double value) { return String.format(locale, "%.1f",value) + tr(" л/100 км"," L/100 km"); }
    String number(double value, int decimals) {
        java.text.NumberFormat f = java.text.NumberFormat.getNumberInstance(locale);
        f.setGroupingUsed(false);
        f.setMaximumFractionDigits(decimals);
        return f.format(value);
    }
    String type(boolean full) { return full ? tr("Полный бак","Full tank") : tr("Долив","Partial fill"); }

    LinearLayout panel(String tag) {
        LinearLayout box = ui.column();
        box.setTag(tag);
        box.setBackground(ui.shape(ui.dialog, 28));
        box.setPadding(ui.dp(24), ui.dp(14), ui.dp(24), ui.dp(18));
        return box;
    }

    TextView line(String text, int size, int color) {
        TextView t = ui.text(text, size, color);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    LayoutParams weight(float n) { return new LayoutParams(0, -2, n); }

    View action() {
        View v = ui.headerIcon("fuel", title(), () -> show(0));
        v.setTag("fuel-journal-open");
        return v;
    }

    View card() {
        LinearLayout box = ui.row();
        box.setTag("fuel-journal-card");
        box.setBackground(ui.ripple(ui.card, 12));
        box.setPadding(ui.dp(20),ui.dp(12),ui.dp(16),ui.dp(12));
        box.setMinimumHeight(ui.touchTarget());
        LinearLayout labels = activity.getResources().getConfiguration().screenWidthDp < 760 ? ui.column() : ui.row();
        labels.addView(line(title(),20,ui.text));
        caption = line("",17,ui.muted);
        if (labels.getOrientation() == LinearLayout.HORIZONTAL) {
            caption.setPadding(ui.dp(24),0,0,0);
            labels.addView(caption,weight(1));
        } else labels.addView(caption);
        box.addView(labels,weight(1));
        preview = line("",23,ui.accent);
        box.addView(preview);
        LayoutParams corner = new LayoutParams(ui.dp(16),ui.dp(16));
        corner.gravity = Gravity.BOTTOM;
        corner.leftMargin = ui.dp(14);
        box.addView(ui.icon("corner",ui.muted,16),corner);
        box.setOnClickListener(v -> show(data.intervals.isEmpty() ? 0 : 1));
        reload();
        return box;
    }

    void refill(boolean full, String initial, Runnable saved) {
        new FuelReceiptEditor(this, null, full, initial, saved).show();
    }

    private void edit(Entry entry) {
        new FuelReceiptEditor(this, entry, null, "", () -> {
            if (entry == null) tab = 0;
            reload();
        }).show();
    }

    private void show(int initialTab) {
        if (!current()) return;
        LinearLayout box = panel("fuel-journal");
        header = ui.row();
        ui.add(box, header);
        selector = ui.column();
        ui.add(box, selector);
        empty = ui.text("", 19, ui.muted);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(ui.dp(24), 0, ui.dp(24), 0);
        box.addView(empty, new LayoutParams(-1, 0, 1));
        list = new ListView(activity);
        list.setTag("fuel-journal-list");
        list.setDivider(null);
        list.setSelector(new ColorDrawable(Color.TRANSPARENT));
        list.setVerticalScrollBarEnabled(false);
        box.addView(list, new LayoutParams(-1, 0, 1));
        selectedEnd = null;
        tab = initialTab;
        reload();
        ui.showFixedPanel(box, () -> { list = null; header = selector = null; empty = null; });
    }

    void reload() {
        data = store.read();
        if (preview != null) {
            Interval last = data.intervals.isEmpty() ? null : data.intervals.get(0);
            if (last == null) {
                caption.setText(tr("Расход между полными заправками","Actual consumption between full tanks"));
                preview.setText(tr("Заправки","Refills"));
            } else {
                caption.setText(last.distance == null ? tr("Проверьте показания одометра","Check odometer readings")
                        : tr("Фактический расход за ", "Actual consumption over ") + km(last.distance));
                preview.setText(last.consumption == null ? "—" : rate(last.consumption));
            }
        }
        if (list != null) display();
    }

    private String dates(Interval pair) {
        String first = date(pair.start.at,"d MMM yyyy"), last = date(pair.end.at,"d MMM yyyy");
        if (first.equals(last)) return first + "  ·  " + date(pair.start.at,"HH:mm") + " – " + date(pair.end.at,"HH:mm");
        return date(pair.start.at, date(pair.start.at,"yyyy").equals(date(pair.end.at,"yyyy")) ? "d MMM" : "d MMM yyyy") + " – " + last;
    }

    private void stat(LinearLayout row, String name, String value) {
        LinearLayout block = ui.column();
        block.setBackground(ui.shape(ui.field,14));
        block.setPadding(ui.dp(18),ui.dp(12),ui.dp(18),ui.dp(12));
        block.addView(line(name,16,ui.muted));
        block.addView(line(value,23,row.getChildCount()==0 ? ui.accent : ui.text));
        LayoutParams lp = weight(1);
        if (row.getChildCount()>0) lp.leftMargin=ui.dp(12);
        row.addView(block,lp);
    }

    private void breakdown(Interval pair) {
        LinearLayout stats = ui.row();
        selector.addView(stats);
        stat(stats,tr("Фактический расход","Actual consumption"),pair.consumption==null ? "—" : rate(pair.consumption));
        stat(stats,tr("Пробег","Distance"),pair.distance==null ? "—" : km(pair.distance));
        if (activity.getResources().getConfiguration().screenWidthDp<640) {
            stats = ui.row();
            stats.setPadding(0,ui.dp(10),0,0);
            selector.addView(stats);
        }
        stat(stats,tr("Израсходовано","Fuel used"),volume(pair.litres));
        stat(stats,tr("Стоимость на 100 км","Cost per 100 km"),pair.costPer100==null ? "—" :
                number(pair.costPer100,2) + " " + pair.end.currency);
        TextView explanation = ui.text(pair.distance == null ?
                tr("Проверьте пробег. Между полными заправками показания одометра должны увеличиваться.",
                        "Check the odometer readings. The closing reading must be higher than the opening one.") :
                tr("В расход входят все доливы и последняя заправка до полного бака.",
                        "Fuel used includes all top-ups and the closing full tank."),16,ui.muted);
        explanation.setPadding(ui.dp(4),ui.dp(12),ui.dp(4),0);
        selector.addView(explanation);
    }

    private void display() {
        Interval match = null;
        if (selectedEnd != null) for (Interval pair : data.intervals) {
            if (pair.end.id.equals(selectedEnd)) { match = pair; break; }
        }
        final Interval detail = match;
        header.removeAllViews();
        selector.removeAllViews();
        if (detail != null) {
            header.addView(ui.backAction("fuel-interval-back", () -> { selectedEnd = null; display(); }));
            header.addView(line(dates(detail),25,ui.text),weight(1));
            breakdown(detail);
        } else {
            selectedEnd = null;
            header.addView(line(title() + (demo ? tr(" · Демо"," · Demo") : ""),26,ui.text),weight(1));
            Button add = ui.button(tr("+ Заправка", "+ Add refill"),true,() -> edit(null));
            add.setTag("fuel-journal-add");
            header.addView(add);
            selector.addView(ui.segments("fuel-journal-tab",
                    new String[]{tr("Заправки","Refills"), tr("От полного до полного","Full to full")}, tab, i -> {
                        if (i != tab) { tab = i; display(); }
                    }));
        }
        List<Entry> receipts = detail == null ? data.receipts : detail.receipts;
        final boolean periods = detail == null && tab == 1;
        boolean none = periods ? data.intervals.isEmpty() : receipts.isEmpty();
        empty.setVisibility(none ? View.VISIBLE : View.GONE);
        list.setVisibility(none ? View.GONE : View.VISIBLE);
        empty.setText(tab == 0
                ? tr("Пока нет заправок. Добавьте чек или заправьтесь через «Расчётный бак».",
                    "No refills yet. Add a receipt here or log a refill in Calculated tank.")
                : tr("Укажите пробег при двух полных заправках. Все доливы между ними войдут в расход.",
                    "Record two full tanks with odometer readings. The calculation includes every top-up between them."));
        list.setAdapter(new BaseAdapter() {
            public int getCount() { return periods ? data.intervals.size() : receipts.size(); }
            public Object getItem(int i) { return periods ? data.intervals.get(i) : receipts.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View reuse, ViewGroup parent) {
                return periods ? interval(data.intervals.get(i)) : receipt(receipts.get(i),detail);
            }
        });
        list.setOnItemClickListener((parent,view,index,id) -> {
            if (!periods) edit(receipts.get(index));
            else {
                selectedEnd = data.intervals.get(index).end.id;
                display();
            }
        });
    }

    private View row(String tag, boolean highlight, String name, String detail, String value, String sub) {
        LinearLayout wrapper = ui.column(), surface = ui.row();
        wrapper.setTag(tag);
        wrapper.setPadding(0,0,0,ui.dp(12));
        surface.setPadding(ui.dp(18),ui.dp(14),ui.dp(14),ui.dp(14));
        surface.setBackground(ui.ripple(ui.field,14));
        surface.addView(ui.icon("fuel",highlight ? ui.accent : ui.muted,32));
        LinearLayout left = ui.column(), right = ui.column();
        left.setPadding(ui.dp(16),0,ui.dp(10),0);
        left.addView(line(name,21,ui.text));
        TextView description = ui.text(detail,17,ui.muted);
        description.setMaxLines(2);
        description.setEllipsize(TextUtils.TruncateAt.END);
        left.addView(description);
        right.setGravity(Gravity.END);
        right.addView(line(value,23,highlight ? ui.accent : ui.text));
        if (!sub.isEmpty()) right.addView(line(sub,16,ui.muted));
        surface.addView(left,weight(1));
        surface.addView(right);
        LayoutParams corner = new LayoutParams(ui.dp(16),ui.dp(16));
        corner.gravity = Gravity.BOTTOM;
        corner.leftMargin = ui.dp(12);
        surface.addView(ui.icon("corner",ui.muted,16),corner);
        wrapper.addView(surface);
        return wrapper;
    }

    private View receipt(Entry e, Interval detail) {
        boolean opening = detail!=null && e==detail.start;
        String label = opening ? tr("Начало · полный бак","Opening full tank") :
                detail!=null && e==detail.end ? tr("Конец · полный бак","Closing full tank") : type(e.full);
        String name = label + (e.station.isEmpty() ? "" : "  ·  " + e.station);
        String info = date(e.at,"d MMM yyyy, HH:mm") + "  ·  " +
                (e.km != null ? km(e.km) : tr("Пробег не указан","No odometer"));
        String cost = e.price == null ? "" : number(e.price * e.litres, 2) + " " + e.currency;
        return row("fuel-record-"+e.id, e.full && !opening, name, info, volume(e.litres), cost);
    }

    private View interval(Interval pair) {
        String dates = dates(pair);
        String cost = pair.costPer100 == null ? "" : number(pair.costPer100,2) + " " + pair.end.currency + tr("/100 км","/100 km");
        return row("fuel-interval-"+pair.end.id, pair.consumption != null, dates,
                pair.distance == null ? tr("Проверьте пробег обеих заправок и доливов","Check the odometer readings for these refills")
                        : km(pair.distance) + "  ·  " + volume(pair.litres),
                pair.consumption == null ? "—" : rate(pair.consumption), cost);
    }
}
