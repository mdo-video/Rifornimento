package com.mdovideo.rifornimento;
public class DashboardVisionTest{
 static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
 public static void main(String[] args){
  check(DashboardVision.kind("Fiat Qubo 1.4 Natural Power",3)==DashboardVision.Kind.CNG_STEPS,"Qubo CNG");
  check(DashboardVision.kind("Fiat Qubo",0)==DashboardVision.Kind.ANALOG,"Qubo petrol");
  check(DashboardVision.kind("Fiat Panda",0)==DashboardVision.Kind.HORIZONTAL,"Panda");
  check(DashboardVision.analog(100,100,150,100,100,50,135,65)==50,"needle half");
  check(DashboardVision.analog(100,100,150,100,100,50,100,150)==-1,"wrong needle");
  int w=500,h=300;int[] rgb=new int[w*h];
  int sx=70,sy=60,sw=360,sh=160;
  for(int n=0;n<=4;n++){
    java.util.Arrays.fill(rgb,0xff111111);
    for(int y=sy;y<sy+sh;y++)for(int x=sx;x<sx+sw;x++)rgb[y*w+x]=0xffff9870;
    for(int i=0;i<4;i++){int cx=(int)Math.round(sx+sw*(.195+.043*i)),base=sy+144-(int)Math.round(i*1.1),ht=(i+1)*10;
      for(int y=base-ht;y<=base;y++)for(int x=cx-6;x<=cx+6;x++)if(i<n||x<=cx-5||x>=cx+5||y<=base-ht+1||y>=base-1)rgb[y*w+x]=0xff801a08;
    }
    DashboardVision.Reading r=DashboardVision.cng(rgb,w,h);check(r!=null&&r.segments==n,"CNG synthetic "+n+": "+(r==null?"null":r.segments));
  }
  java.util.Arrays.fill(rgb,0xffff9870);check(DashboardVision.cng(rgb,w,h)==null,"uniform");
  System.out.println("Dashboard vision tests OK");
 }
}
