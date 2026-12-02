package com.crewbeat.hondabox;
import java.util.*;
/** Individual completion records, ordered by service date, newest first. */
final class MaintenanceHistory {
 static final class Entry {final String id;final long date;final Double km;Entry(String id,long date,Double km){this.id=id;this.date=date;this.km=km;}}
 static List<Entry> decode(String data){List<Entry> out=new ArrayList<>();if(data!=null&&!data.isEmpty())for(String line:data.split("\n")){String[] fields=line.split("\\|",-1);if(fields.length!=3)throw new IllegalArgumentException("history");long date=Long.parseLong(fields[1]);Double km=fields[2].isEmpty()?null:Double.valueOf(fields[2]);if(date<=0||km!=null&&(!Double.isFinite(km)||km<0||km>10000000))throw new IllegalArgumentException("history");out.add(new Entry(fields[0],date,km));}sort(out);return out;}
 static void sort(List<Entry> entries){Collections.sort(entries,(a,b)->Long.compare(b.date,a.date));}
 static String encode(List<Entry> entries){StringBuilder out=new StringBuilder();for(Entry e:entries){if(out.length()>0)out.append('\n');out.append(e.id).append('|').append(e.date).append('|').append(e.km==null?"":e.km);}return out.toString();}
 static void add(List<Entry> entries,long date,Double km){entries.add(0,new Entry(UUID.randomUUID().toString(),date,km));sort(entries);}
 static void remove(List<Entry> entries,String id){entries.removeIf(e->e.id.equals(id));}
}
