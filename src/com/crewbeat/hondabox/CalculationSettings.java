package com.crewbeat.hondabox;
import android.app.Activity;import android.text.InputType;import android.view.View;import android.widget.*;import com.crewbeat.vehicle.api.VehicleDataClient;

/** Optional inputs for estimates. Saving never modifies ECU configuration. */
final class CalculationSettings {
 private final Activity activity;private final DuduSettingsUi ui;private final VehicleDataClient client;private String fuel;private final Runnable saved;
 CalculationSettings(Activity a,Runnable saved){activity=a;ui=new DuduSettingsUi(a);client=VehicleDataAccess.get(a);this.saved=saved;fuel=client.profile().fuel;}
 private String t(int id){return I18n.t(id);}
 private EditText field(LinearLayout body,int name,double value){ui.add(body,ui.text(t(name),18,ui.text));EditText input=ui.input(value==0?"":Double.toString(value),t(name));input.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);ui.add(body,input);return input;}
 private double number(EditText v){String s=v.getText().toString().trim().replace(',','.');return s.isEmpty()?0:Double.parseDouble(s);}
 View controls(){LinearLayout body=ui.column();body.setTag("obd-profile-controls");ui.add(body,ui.heading(t(R.string.obd_calculation_profile),t(R.string.obd_profile_help)));VehicleDataClient.VehicleProfile p=client.profile();LinearLayout choices=ui.column();ui.add(body,choices);fuelChoices(choices);
  EditText engine=field(body,R.string.obd_profile_engine,p.engineLitres),mass=field(body,R.string.obd_profile_mass,p.massKg),tank=field(body,R.string.obd_profile_tank,p.tankLitres),price=field(body,R.string.obd_profile_price,p.pricePerLitre);engine.setTag("obd-profile-engine");mass.setTag("obd-profile-mass");tank.setTag("obd-profile-tank");price.setTag("obd-profile-price");EditText currency=ui.input(p.currency,t(R.string.obd_profile_currency));currency.setTag("obd-profile-currency");ui.add(body,currency);
  Double initialOdometer=client.calculatedOdometer();EditText odometer=field(body,R.string.obd_calc_odometer,initialOdometer==null?0:initialOdometer);odometer.setTag("obd-profile-odometer");final String originalOdometerText=odometer.getText().toString();
  ui.add(body,ui.text(t(R.string.obd_odometer_help),17,ui.muted));
  Button setOdometer=ui.button(t(R.string.obd_odometer_set),false,()->{try{String entered=odometer.getText().toString().trim();if(entered.isEmpty())throw new IllegalArgumentException();client.setCalculatedOdometer(number(odometer));saved.run();}catch(IllegalArgumentException e){odometer.setError(t(R.string.obd_profile_invalid));}});setOdometer.setTag("obd-profile-odometer-set");setOdometer.setEnabled(client.snapshot().problem!=VehicleDataClient.Problem.BACKEND_MISSING);ui.add(body,setOdometer);
  Double remaining=client.calculatedFuel();EditText litres=field(body,R.string.obd_calc_tank_remaining,remaining==null?0:remaining);litres.setTag("obd-profile-fuel-litres");ui.add(body,ui.text(t(R.string.obd_tank_help),17,ui.muted));
  String originalLitres=litres.getText().toString();
  FuelJournalUi journal=new FuelJournalUi(activity,client,ui);
  for(int mode=0;mode<3;mode++){
   final int action=mode;
   int label=mode==0?R.string.obd_tank_set:mode==1?R.string.obd_tank_add:R.string.obd_tank_full;
   Button button=ui.button(t(label),false,()->{
    if(action==2&&client.calculatedTankCapacity()<=0){litres.setError(t(R.string.obd_tank_invalid));return;}
    String input=litres.getText().toString().trim();
    if(action!=0){journal.refill(action==2,input.equals(originalLitres)?"":input,saved);return;}
    try{if(input.isEmpty())throw new IllegalArgumentException();client.setCalculatedFuel(number(litres));saved.run();}
    catch(IllegalArgumentException e){litres.setError(t(R.string.obd_tank_invalid));}
   });
   button.setTag("obd-tank-action-"+mode);
   button.setEnabled(client.snapshot().problem!=VehicleDataClient.Problem.BACKEND_MISSING);
   ui.add(body,button);
  }
  Button save=ui.button(t(R.string.ui_save),true,()->{try{String enteredMileage=odometer.getText().toString().trim();boolean mileageEdited=!enteredMileage.equals(originalOdometerText.trim());Double mileage=null;if(mileageEdited){try{mileage=number(odometer);if(enteredMileage.isEmpty()||!Double.isFinite(mileage)||mileage<0||mileage>10000000)throw new IllegalArgumentException();}catch(IllegalArgumentException invalid){odometer.setError(t(R.string.obd_profile_invalid));return;}}client.configureProfile(new VehicleDataClient.VehicleProfile(fuel,number(engine),number(mass),number(tank),number(price),currency.getText().toString()));if(mileage!=null)client.setCalculatedOdometer(mileage);saved.run();}catch(IllegalArgumentException e){engine.setError(t(R.string.obd_profile_invalid));}});save.setTag("obd-profile-save");save.setEnabled(client.snapshot().problem!=VehicleDataClient.Problem.BACKEND_MISSING);ui.add(body,save);return body;}
 private void fuelChoices(LinearLayout box){box.removeAllViews();String[] values={"auto","petrol","diesel"};int[] labels={R.string.obd_fuel_auto,R.string.obd_fuel_petrol,R.string.obd_fuel_diesel};for(int i=0;i<values.length;i++){String selected=values[i];ui.add(box,ui.choiceRow("obd-profile-fuel-"+selected,t(labels[i]),fuel.equals(selected),null,()->{fuel=selected;fuelChoices(box);}));}}
}
