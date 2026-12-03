package com.crewbeat.hondabox;
import java.util.*;
/** Transient notification samples; independent of saved trip routes. */
final class RefuelSampleBuffer {
 static final long WINDOW_MS=30*60000L,INTERVAL_MS=10000;
 static final int MAX_SAMPLES=181;
 static final class Sample {final long at;final double lat,lon;final Double speed,rpm;Sample(long at,double lat,double lon,Double speed,Double rpm){this.at=at;this.lat=lat;this.lon=lon;this.speed=speed;this.rpm=rpm;}}
 private final ArrayDeque<Sample> samples=new ArrayDeque<>();private long lastAt=-1;
 void prune(long now){if(lastAt>now)clear();while(!samples.isEmpty()&&now-samples.peekFirst().at>WINDOW_MS)samples.removeFirst();}
 void add(Sample sample){prune(sample.at);if(lastAt>=0&&sample.at-lastAt<INTERVAL_MS)return;if(!Double.isFinite(sample.lat)||Math.abs(sample.lat)>90||!Double.isFinite(sample.lon)||Math.abs(sample.lon)>180)return;samples.addLast(sample);lastAt=sample.at;while(samples.size()>MAX_SAMPLES)samples.removeFirst();}
 List<Sample> drain(long now){prune(now);List<Sample> out=new ArrayList<>(samples);samples.clear();return out;}
 void clear(){samples.clear();lastAt=-1;}
}
