package com.crewbeat.hondabox;

import android.app.*;
import android.text.InputFilter;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import android.widget.LinearLayout.LayoutParams;
import com.crewbeat.hondabox.FuelJournal.Entry;
import com.crewbeat.vehicle.api.VehicleDataClient;
import java.math.BigDecimal;
import java.util.*;

/** Only a new receipt opened through the calculated tank may change its live state. */
final class FuelReceiptEditor {
    private final FuelJournalUi journal;
    private final DuduSettingsUi ui;
    private final VehicleDataClient client;
    private final Entry original;
    private final Runnable saved;
    private final String initial;
    private final double capacity;
    private final boolean live;
    private final Calendar at = Calendar.getInstance();
    private boolean full;
    private Dialog dialog;
    private EditText litres, odometer, price, station, currency;
    private CheckBox covered;
    private TextView day, time;

    FuelReceiptEditor(FuelJournalUi journal, Entry original, Boolean liveFull, String initial, Runnable saved) {
        this.journal = journal;
        ui = journal.ui;
        client = journal.client;
        this.original = original;
        this.saved = saved;
        this.initial = initial;
        capacity = client.calculatedTankCapacity();
        live = liveFull != null;
        full = live ? liveFull : original != null && original.full;
        if (original != null) at.setTimeInMillis(original.at);
    }

    private String tr(String ru, String en) { return journal.tr(ru, en); }

    private String decimal(Double n) {
        return n == null ? "" : BigDecimal.valueOf(n).stripTrailingZeros().toPlainString();
    }

    private EditText input(String tag, String value, String hint, boolean numeric) {
        EditText edit = ui.input(value, hint);
        edit.setTag(tag);
        if (numeric) {
            // A head unit can have a different keyboard locale from the app.
            edit.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,"));
            edit.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        } else edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        edit.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(numeric ? 18 : 80)});
        return edit;
    }

    private void field(LinearLayout parent, String title, EditText input, float weight) {
        LinearLayout field = ui.column();
        TextView caption = journal.line(title, 16, ui.muted);
        caption.setPadding(ui.dp(4), 0, 0, ui.dp(5));
        field.addView(caption);
        input.setContentDescription(title);
        field.addView(input);
        LayoutParams lp = journal.weight(weight);
        if (parent.getChildCount() != 0) lp.leftMargin = ui.dp(12);
        parent.addView(field, lp);
    }

    void show() {
        if (!journal.current()) return;
        LinearLayout panel = journal.panel("fuel-receipt-editor");
        LinearLayout header = ui.row();
        String title = live ? journal.type(full) : original == null ?
                tr("Добавить заправку","Add refill") : tr("Изменить заправку","Edit refill");
        TextView heading = journal.line(title,25,ui.text);
        header.addView(heading,journal.weight(1));
        if (!live) {
            day = dateButton("fuel-receipt-date", this::pickDate);
            time = dateButton("fuel-receipt-time", this::pickTime);
            updateDate();
            header.addView(day);
            LayoutParams t = new LayoutParams(-2,-2);
            t.leftMargin = ui.dp(8);
            header.addView(time,t);
        }
        if (original != null) {
            View delete = ui.headerIcon("delete",tr("Удалить заправку","Delete refill"),this::delete);
            delete.setTag("fuel-receipt-delete");
            header.addView(delete);
        }
        if (live && full) {
            header.addView(ui.help(title,tr(
                    "Заправляйтесь до одинакового полного уровня и учитывайте все доливы. Поправка применяется после трёх согласованных замеров с разбросом до 10%.",
                    "Fill to the same level each time and log all top-ups. Calibration requires three consistent observations within 10%.")));
            View reset = ui.headerIcon("restart",tr("Сбросить калибровку","Reset calibration"),this::reset);
            reset.setTag("full-tank-reset");
            header.addView(reset);
        }
        header.setMinimumHeight(ui.touchTarget());
        panel.addView(header);
        View gap = new View(journal.activity);
        panel.addView(gap,new LayoutParams(-1,ui.dp(10)));

        ScrollView scroll = new ScrollView(journal.activity);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout fields = ui.column();
        fields.setFocusableInTouchMode(true);
        scroll.addView(fields);
        panel.addView(scroll,new LayoutParams(-1,0,1));
        if (!live) {
            LinearLayout selector = ui.column();
            selectType(selector);
            ui.add(fields,selector);
        }

        VehicleDataClient.VehicleProfile profile = client.profile();
        Double km = original == null ? client.calculatedOdometer() : original.km;
        Double unitPrice = original == null ? (profile.pricePerLitre > 0 ? Double.valueOf(profile.pricePerLitre) : null) : original.price;
        litres = input(live && full ? "full-tank-litres" : "fuel-receipt-litres",
                original == null ? initial : decimal(original.litres), "0.00", true);
        String mileage = original == null && km != null ? journal.number(km,1) : decimal(km);
        odometer = input("fuel-receipt-km", mileage, tr("Если известен","If known"),true);
        price = input("fuel-receipt-price",decimal(unitPrice),"—",true);
        currency = input("fuel-receipt-currency",original == null ? profile.currency : original.currency,"—",false);
        currency.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        station = input("fuel-receipt-station",original == null ? "" : original.station,
                tr("Необязательно","Optional"),false);
        LinearLayout quantity = ui.row();
        field(quantity,tr("Заправлено, л","Litres added"),litres,1);
        field(quantity,tr("Пробег, км","Odometer, km"),odometer,1);
        ui.add(fields,quantity);
        if (live && full && client.tankCalibration().active) {
            covered = ui.toggle("full-tank-coverage",
                    tr("Все поездки и заправки с прошлого полного бака учтены",
                            "All trips and refills since the previous full tank were recorded"),false,null,b -> {});
            ui.add(fields,covered);
        }
        LinearLayout details = ui.row();
        field(details,tr("Цена за литр","Price per litre"),price,1.1f);
        field(details,tr("Валюта","Currency"),currency,.84f);
        field(details,tr("АЗС","Station"),station,1.7f);
        ui.add(fields,details);
        String hint = live ? full
                ? tr("Укажите объём по чеку для калибровки. Пробег нужен для расхода между полными заправками.",
                        "Enter the litres on the receipt for calibration. The odometer gives full-to-full consumption.")
                : tr("Заправка увеличит остаток в баке и сохранится в журнале.",
                        "This refill updates the calculated tank and the journal.")
                : tr("Запись в журнале не меняет остаток и калибровку бака.",
                        "Journal entries leave tank level and calibration unchanged.");
        ui.add(fields,ui.text(hint,16,ui.muted));
        Button save = ui.button(original == null ? tr("Сохранить заправку","Save refill") :
                tr("Сохранить изменения","Save changes"),true,this::save);
        save.setTag("fuel-receipt-save");
        LayoutParams bottom = new LayoutParams(-1,-2);
        bottom.topMargin = ui.dp(12);
        panel.addView(save,bottom);
        dialog = ui.showFixedPanel(panel,true,() -> {});
    }

    private void selectType(LinearLayout selector) {
        selector.removeAllViews();
        selector.addView(ui.segments("fuel-receipt-type",
                new String[]{journal.type(false),journal.type(true)},full ? 1 : 0, choice -> {
                    full = choice == 1;
                    selectType(selector);
                }));
    }

    private TextView dateButton(String tag, Runnable action) {
        TextView b = journal.line("",18,ui.text);
        b.setTag(tag);
        b.setFocusable(true);
        b.setGravity(Gravity.CENTER);
        b.setMinimumHeight(ui.touchTarget());
        b.setMinimumWidth(ui.touchTarget());
        b.setPadding(ui.dp(15),0,ui.dp(15),0);
        b.setBackground(ui.ripple(ui.control,24));
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private void updateDate() {
        day.setText(journal.date(at.getTimeInMillis(),journal.activity.getResources().getConfiguration().screenWidthDp<600 ? "dd.MM.yy" : "d MMM yyyy"));
        time.setText(journal.date(at.getTimeInMillis(),"HH:mm"));
    }

    private void pickDate() {
        ui.pickPastDate(at, this::updateDate);
    }

    private void pickTime() {
        ui.pickTime(at, this::updateDate);
    }

    private Double read(EditText field, boolean required, double max) {
        String s = field.getText().toString().trim().replace(',','.');
        if (!required && s.isEmpty()) return null;
        double value;
        try { value = Double.parseDouble(s); }
        catch (NumberFormatException bad) { value = Double.NaN; }
        if (!Double.isFinite(value) || value < 0 || value > max || required && value == 0) {
            field.setError(required ? tr("Укажите объём по чеку","Enter the litres on the receipt")
                    : tr("Проверьте значение","Check this value"));
            field.requestFocus();
            throw new IllegalArgumentException("value");
        }
        return value;
    }

    private void save() {
        if (!dialog.isShowing()) return;
        if (!journal.current() || live && capacity != client.calculatedTankCapacity()) {
            dialog.dismiss();
            return;
        }
        long now = System.currentTimeMillis();
        long timestamp = live ? now : at.getTimeInMillis();
        if (timestamp > now || timestamp <= 0) {
            Toast.makeText(journal.activity,tr("Проверьте дату и время","Check the date and time"),Toast.LENGTH_SHORT).show();
            return;
        }
        Entry record;
        try {
            record = new Entry(original == null ? UUID.randomUUID().toString() : original.id, timestamp, full,
                    read(litres,true,1000),read(odometer,false,10000000),read(price,false,1000000),
                    currency.getText().toString(),station.getText().toString());
        } catch (IllegalArgumentException invalid) { return; }
        if (live) {
            try {
                if (full) client.fillCalculatedTank(record.litres,covered != null && covered.isChecked());
                else client.addCalculatedFuel(record.litres);
            } catch (IllegalArgumentException rejected) {
                litres.setError(I18n.t(R.string.obd_tank_invalid));
                litres.requestFocus();
                return;
            }
        }
        journal.store.put(record);
        dialog.dismiss();
        saved.run();
    }

    private void delete() {
        String description = journal.date(original.at,"d MMM yyyy, HH:mm") + "  ·  " + journal.volume(original.litres);
        confirm(tr("Удалить заправку?","Delete refill?"),description + "\n" +
                tr("Расход между полными заправками будет пересчитан. Текущий остаток и калибровка сохранятся.",
                        "Full-to-full consumption will be recalculated. Tank level and calibration stay unchanged."),
                tr("Удалить","Delete"),() -> journal.store.remove(original.id));
    }

    private void reset() {
        confirm(tr("Сбросить калибровку?","Reset calibration?"),
                tr("Удалить временные замеры и вернуть коэффициент 1? Остаток и журнал сохранятся.",
                        "Clear provisional observations and restore factor 1? The tank level and journal will be kept."),
                tr("Сбросить","Reset"),client::resetTankCalibration);
    }

    private void confirm(String title, String message, String label, Runnable action) {
        final Dialog[] confirm = {null};
        Button yes = ui.button(label,true,() -> {
            if (journal.current() && dialog.isShowing()) action.run();
            confirm[0].dismiss();
            dialog.dismiss();
            saved.run();
        });
        yes.setTag("fuel-receipt-confirm");
        confirm[0] = ui.showInformation(title,ui.text(message,20,ui.text),null,yes);
    }
}
