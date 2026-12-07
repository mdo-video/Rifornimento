package com.mdovideo.rifornimento;
final class NeedleVision {
 static final class Result {
  final int left,top,right,bottom,percent; final double quality;
  Result(int l,int t,int r,int b,int p,double q){left=l;top=t;right=r;bottom=b;percent=p;quality=q;}
 }
 private static int sample(int[] rgb,int w,int h,double x,double y,int shift){int xx=(int)Math.round(x),yy=(int)Math.round(y);return xx<0||xx>=w||yy<0||yy>=h?0:(rgb[yy*w+xx]>>>shift)&255;}
 private static double clip(double d,double max){return Math.max(0,Math.min(max,d));}
 // Qubo dashboard geometry, anchored to the detected LCD. No fixed photo coordinates.
 static Result fit(int[] rgb,int w,int h,int left,int top,int width,int height){
  if(rgb==null||w<100||h<80||(long)w*h!=rgb.length||width<100||height<40||left<0||top<0||left+width>w||top+height>h)return null;
  double best=-1,bx=0,by=0,br=0,coverage=0;
  double[] cs=new double[24],sn=new double[24];for(int i=0;i<24;i++){double a=Math.toRadians(-137+5*i);cs[i]=Math.cos(a);sn[i]=Math.sin(a);}
  for(int xi=0;xi<=15;xi++)for(int yi=0;yi<=14;yi++)for(int ri=0;ri<=11;ri++){
   if(Thread.currentThread().isInterrupted())return null;
   double cx=left+width*(-.14+.01*xi),cy=top+width*(-.43+.01*yi),rad=width*(.35+.01*ri);
   if(cx-rad<0||cy-rad<0||cx+rad>=w||cy>=top)continue;
   double sum=0;int seen=0;for(int i=0;i<24;i++){double dx=rad*cs[i],dy=rad*sn[i];double d=sample(rgb,w,h,cx+dx,cy+dy,8)-(sample(rgb,w,h,cx+.94*dx,cy+.94*dy,8)+sample(rgb,w,h,cx+1.06*dx,cy+1.06*dy,8))/2.0;sum+=clip(d,50);if(d>12)seen++;}
   double score=(sum+15*seen)/24;if(score>best){best=score;bx=cx;by=cy;br=rad;coverage=seen/24.0;}
  }
  if(best<25||coverage<.45)return null;
  double[] scores=new double[144],support=new double[144];int idx=-1;double high=-1;
  for(int i=0;i<scores.length;i++){
   double angle=Math.toRadians(-139+i),sum=0;int seen=0,n=0;
   for(double f=.32;f<.89;f+=.035){double radius=br*f,d=-100;for(int shift:new int[]{8,16}){int a=sample(rgb,w,h,bx+radius*Math.cos(angle),by+radius*Math.sin(angle),shift),b=sample(rgb,w,h,bx+radius*Math.cos(angle-.104719755),by+radius*Math.sin(angle-.104719755),shift),c=sample(rgb,w,h,bx+radius*Math.cos(angle+.104719755),by+radius*Math.sin(angle+.104719755),shift);d=Math.max(d,a-(b+c)/2.0);}sum+=clip(d,70);if(d>10)seen++;n++;}
   support[i]=(double)seen/n;scores[i]=sum/n+18*support[i];if(scores[i]>high){high=scores[i];idx=i;}
  }
  if(idx<0||high<25||support[idx]<.55)return null;
  double rival=0;for(int i=0;i<scores.length;i++)if(Math.abs(i-idx)>9)rival=Math.max(rival,scores[i]);if(high<rival*1.25)return null;
  int angle=idx-139,percent=(int)Math.round(Math.max(0,Math.min(1,-angle/137.0))*20)*5;
  int l=(int)(bx-br),t=(int)(by-br),r=(int)(bx+br),b=(int)(by+br*.15);if(l<0||t<0||r>=w||b>=h)return null;
  return new Result(l,t,r,b,percent,best+high);
 }
}
