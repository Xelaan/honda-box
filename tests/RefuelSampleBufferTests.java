package com.crewbeat.hondabox;
import java.util.*;
public final class RefuelSampleBufferTests {
 static void check(boolean value){if(!value)throw new AssertionError();}
 static RefuelSampleBuffer.Sample sample(long at){return new RefuelSampleBuffer.Sample(at,53,83,0.,800.);}
 public static void main(String[] args){
  RefuelSampleBuffer b=new RefuelSampleBuffer();b.add(sample(1000));b.add(sample(10999));b.add(sample(11000));check(b.drain(11000).size()==2);
  for(int i=0;i<400;i++)b.add(sample(21000+i*10000L));List<RefuelSampleBuffer.Sample> latest=b.drain(4011000);check(latest.size()==181);check(latest.get(0).at==2211000);check(b.drain(4011000).isEmpty());
  b.clear();b.add(sample(1000));check(b.drain(1801000).size()==1);b.clear();b.add(sample(1000));check(b.drain(1801001).isEmpty());
  b.add(sample(2000000));b.add(sample(1000));check(b.drain(1000).size()==1);
  RefuelStop s=new RefuelStop();s.station="a";s.name="Station";s.started=1000;s.lastSeen=1801000;s.engineOff=true;s.expire(1801001);check(s.station.isEmpty()&&s.name.isEmpty()&&!s.engineOff);
  System.out.println("PASS: 8 notification buffer and expiry checks");
 }
}
