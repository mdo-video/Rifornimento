package com.mdovideo.rifornimento;
public class GaugeCalibrationTest{
 public static void main(String[] args){
  GaugeReader.Hit first=new GaugeReader.Hit(100,300,300,320,65,0,100);
  GaugeCalibration c=GaugeCalibration.decode(GaugeCalibration.from(first,500,500).encode());
  GaugeReader.Hit next=new GaugeReader.Hit(200,600,600,640,20,0,100);
  GaugeReader.Hit wrong=new GaugeReader.Hit(200,200,600,240,40,0,100);
  if(c.match(java.util.Arrays.asList(wrong,next),1000,1000)!=next)throw new AssertionError("match fresh level");
  if(c.match(java.util.Arrays.asList(next,next),1000,1000)!=null)throw new AssertionError("ambiguous");
  if(c.match(java.util.Arrays.asList(next),1000,700)!=null)throw new AssertionError("framing");
  if(GaugeCalibration.decode("NaN,0.5,0.4,1")!=null)throw new AssertionError("invalid");
  System.out.println("Gauge calibration tests OK");
 }
}
