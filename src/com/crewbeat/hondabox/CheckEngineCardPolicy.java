package com.crewbeat.hondabox;
import java.util.*;
/** An active warning is transient presentation, never a saved dashboard selection. */
final class CheckEngineCardPolicy {
 static List<String> displayed(Collection<String> selected,boolean active){
  List<String> result=new ArrayList<>();
  if(active)result.add("sae_01_MIL");
  for(String id:selected)if(!active||!(id.equals("sae_01_MIL")||id.endsWith("_sae_01_MIL")))result.add(id);
  return result;
 }
}
