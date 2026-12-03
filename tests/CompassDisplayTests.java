package com.crewbeat.hondabox;
public final class CompassDisplayTests {
 public static void main(String[] args){
  if(!CompassDisplay.format(0.,false).equals("N · 0°")||!CompassDisplay.format(45.,false).equals("NE · 45°")||!CompassDisplay.format(90.,true).equals("В · 90°")||!CompassDisplay.format(359.9,false).equals("N · 0°")||!CompassDisplay.format(null,false).equals("—")||!CompassDisplay.format(Double.NaN,false).equals("—"))throw new AssertionError("compass display");
  System.out.println("PASS: compass formatting, localization, wrap and unavailable values");
 }
}
