package com.crewbeat.hondabox;
import java.util.*;
public class MaintenanceTests {
 static int n;static void eq(int actual,int expected){n++;if(actual!=expected)throw new AssertionError(actual+" != "+expected);}
 public static void main(String[] args){Calendar c=Calendar.getInstance();c.set(2025,0,31,0,0,0);c.set(Calendar.MILLISECOND,0);long start=c.getTimeInMillis(),now=start+86400000L;
 eq(MaintenancePlan.status(0,null,200000d,15000,12,now),-1);
 eq(MaintenancePlan.status(start,100000d,114000d,15000,12,now),1);
 eq(MaintenancePlan.status(start,100000d,115000d,15000,12,now),2);
 eq(MaintenancePlan.status(start,100000d,100001d,15000,12,now),0);
 eq(MaintenancePlan.status(start,null,null,15000,12,MaintenancePlan.nextDate(start,12)),2);
 eq(MaintenancePlan.status(start,100000d,90000d,15000,12,now),0);
 eq(MaintenancePlan.status(start,100000d,110000d,7500,12,now),2);
 c.setTimeInMillis(MaintenancePlan.nextDate(start,1));eq(c.get(Calendar.DAY_OF_MONTH),28);
 eq(MaintenancePlan.status(start,100000d,null,15000,12,MaintenancePlan.nextDate(start,12)-86400000L),1);
 eq(Double.compare(MaintenancePlan.urgency(0,null,null,15000,12,now),MaintenancePlan.urgency(start,null,null,15000,12,now)),1);
 eq(Double.compare(MaintenancePlan.urgency(start,100000d,116000d,15000,12,now),MaintenancePlan.urgency(start,100000d,114000d,15000,12,now)),-1);
 eq(Double.compare(MaintenancePlan.urgency(start,100000d,114500d,15000,12,now),MaintenancePlan.urgency(start,null,null,15000,12,now)),-1);
 eq(Double.compare(MaintenancePlan.urgency(start,100000d,90000d,15000,12,now),MaintenancePlan.urgency(start,null,null,15000,12,now)),0);
 System.out.println(n+" maintenance checks passed");}
}
