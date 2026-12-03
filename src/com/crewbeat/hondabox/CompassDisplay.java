package com.crewbeat.hondabox;
/** True-north GPS direction of travel, shared by calculated and dashboard cards. */
final class CompassDisplay {
 static String format(Double degrees,boolean ru){
  if(degrees==null||!Double.isFinite(degrees)||degrees<0||degrees>=360)return "—";
  String[] directions=ru?new String[]{"С","СВ","В","ЮВ","Ю","ЮЗ","З","СЗ"}:new String[]{"N","NE","E","SE","S","SW","W","NW"};
  return directions[(int)Math.floor((degrees+22.5)/45)%8]+" · "+(Math.round(degrees)%360)+"°";
 }
}
