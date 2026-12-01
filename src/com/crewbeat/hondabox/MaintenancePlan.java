package com.crewbeat.hondabox;
import java.util.Calendar;
/** Local service history; no diagnostic reset or ECU writes. */
final class MaintenancePlan {
 static final String SOURCE="https://honda72.ru/upload/medialibrary/4ba/honda-accord-_cu1_cu2_-2009_-2012-maintenance-schedule-2015-_incl.-vat_-for-dealers-2015.09.01.pdf";
 static final class Item {
  final String id,ru,en; final int km,months;
  Item(String id,String ru,String en,int km,int months){this.id=id;this.ru=ru;this.en=en;this.km=km;this.months=months;}
 }
 static final Item[] ITEMS={
  new Item("oil","Масло двигателя и фильтр","Engine oil and filter",15000,12),
  new Item("air","Воздушный фильтр","Engine air filter",30000,24),
  new Item("cabin","Салонный фильтр","Cabin filter",30000,24),
  new Item("atf","Жидкость АКПП","Automatic transmission fluid",45000,36),
  new Item("brake","Тормозная жидкость","Brake fluid",45000,36),
  new Item("valves","Регулировка клапанов","Valve clearance adjustment",45000,36),
  new Item("fuel","Топливный фильтр","Fuel filter",90000,72),
  new Item("plugs","Иридиевые свечи","Iridium spark plugs",120000,96),
  new Item("coolant","Охлаждающая жидкость","Coolant",100000,60),
  new Item("idle","Проверка холостого хода","Idle speed inspection",90000,72),
  new Item("inspection","Проверки каждого ТО","Routine service inspections",15000,12)
 };
 static long nextDate(long date,int months){Calendar c=Calendar.getInstance();c.setTimeInMillis(date);c.add(Calendar.MONTH,months);return c.getTimeInMillis();}
 // Compare proximity in warning windows (30 days / 1,000 km), not a predicted driving rate.
 static double urgency(long date,Double lastKm,Double current,int intervalKm,int months,long now){
  if(date<=0)return Double.POSITIVE_INFINITY;
  double time=(nextDate(date,months)-now)/(30d*86400000);
  double distance=lastKm==null||current==null||current<lastKm?Double.POSITIVE_INFINITY:(lastKm+intervalKm-current)/1000d;
  return Math.min(time,distance);
 }
 // -1 unknown, 0 OK, 1 soon, 2 due. A missing mileage never disables time reminders.
 static int status(long date,Double lastKm,Double current,int intervalKm,int months,long now){
  if(date<=0)return -1;
  long due=nextDate(date,months);double left=lastKm==null||current==null||current<lastKm?Double.POSITIVE_INFINITY:lastKm+intervalKm-current;
  if(now>=due||left<=0)return 2;
  return due-now<=30L*86400000||left<=1000?1:0;
 }
}
