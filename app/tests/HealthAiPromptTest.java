package com.mdovideo.rifornimento;
public final class HealthAiPromptTest {
 public static void main(String[] args){
  String report="Temperatura refrigerante: 111 °C\n";
  String p=HealthAiPrompt.build(report);
  if(!p.endsWith(report)||!p.contains("Non inventare codici DTC"))throw new AssertionError("prompt safety/report");
  if(HealthAiPrompt.build("x".repeat(9000)).length()>4000)throw new AssertionError("provider limit");
  if(HealthAiPrompt.build(null).length()>4000)throw new AssertionError("null report");
  System.out.println("MDO AI prompt checks passed");
 }
}
