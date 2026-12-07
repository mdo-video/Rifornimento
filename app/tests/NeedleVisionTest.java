package com.mdovideo.rifornimento;
public class NeedleVisionTest{
 static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
 public static void main(String[] args){
  int w=640,h=480,l=320,t=300,sw=250,sh=110;int[] rgb=new int[w*h];java.util.Arrays.fill(rgb,0xff141414);
  double cx=300,cy=207.5,r=100;
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){double dx=x-cx,dy=y-cy,rad=Math.hypot(dx,dy),angle=Math.toDegrees(Math.atan2(dy,dx));if(Math.abs(rad-r)<1.5&&angle>=-140&&angle<=0)rgb[y*w+x]=0xffbbbbbb;if(rad>=r*.25&&rad<=r*.91&&Math.abs(angle+35)<=1.4)rgb[y*w+x]=0xffff6040;}
  NeedleVision.Result result=NeedleVision.fit(rgb,w,h,l,t,sw,sh);check(result!=null&&Math.abs(result.percent-25)<=5,"synthetic needle: "+(result==null?"null":result.percent));
  java.util.Arrays.fill(rgb,0xff141414);check(NeedleVision.fit(rgb,w,h,l,t,sw,sh)==null,"uniform");System.out.println("Needle tests OK");
 }
}
