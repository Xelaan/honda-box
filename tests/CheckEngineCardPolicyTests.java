package com.crewbeat.hondabox;
import java.util.*;
public final class CheckEngineCardPolicyTests {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  List<String> automatic=Arrays.asList("rpm","coolant");
  check(CheckEngineCardPolicy.displayed(automatic,false).equals(automatic));
  check(CheckEngineCardPolicy.displayed(automatic,true).equals(Arrays.asList("sae_01_MIL","rpm","coolant")));
  check(CheckEngineCardPolicy.displayed(automatic,false).equals(automatic));
  List<String> manual=Arrays.asList("rpm","sae_01_MIL","coolant");
  check(CheckEngineCardPolicy.displayed(manual,false).equals(manual));
  check(CheckEngineCardPolicy.displayed(manual,true).equals(Arrays.asList("sae_01_MIL","rpm","coolant")));
  check(CheckEngineCardPolicy.displayed(manual,false).equals(manual));
  check(CheckEngineCardPolicy.displayed(Arrays.asList("ecu_18DAF111_sae_01_MIL","rpm"),true).equals(Arrays.asList("sae_01_MIL","rpm")));
  check(CheckEngineCardPolicy.displayed(Collections.emptyList(),true).equals(Arrays.asList("sae_01_MIL")));
  System.out.println("8 Check Engine visibility checks passed");
 }
}
