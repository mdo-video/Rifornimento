package com.mdovideo.rifornimento;

/** Offline instrument-specific readers; uncertain results are never saved automatically. */
final class DashboardVision {
    enum Kind { HORIZONTAL, CNG_STEPS, ANALOG }
    static Kind kind(String model,int fuel){
        String m=model==null?"":model.toLowerCase(java.util.Locale.ROOT);
        if(m.contains("qubo"))return fuel==3?Kind.CNG_STEPS:fuel==0?Kind.ANALOG:Kind.HORIZONTAL;
        return Kind.HORIZONTAL;
    }
    static final class Reading {
        final int left,top,right,bottom,percent,segments; final double quality;
        Reading(int l,int t,int r,int b,int p,int n,double q){left=l;top=t;right=r;bottom=b;percent=p;segments=n;quality=q;}
    }
    private static final class Box {
        int l,t,r,b,count;
        Box(int x,int y){l=r=x;t=b=y;}
        int w(){return r-l+1;} int h(){return b-t+1;}
    }
    private static boolean redLCD(int c,int threshold){int r=(c>>>16)&255,g=(c>>>8)&255;return r>140&&g>threshold&&r>g*1.25;}
    private static java.util.List<Box> screens(int[] rgb,int w,int h,int threshold){
        java.util.List<Box> out=new java.util.ArrayList<>();boolean[] seen=new boolean[rgb.length];int[] queue=new int[rgb.length];
        for(int p=0;p<rgb.length;p++){
            if((p&65535)==0&&Thread.currentThread().isInterrupted())return out;
            if(seen[p]||!redLCD(rgb[p],threshold))continue;
            int head=0,tail=0;queue[tail++]=p;seen[p]=true;Box b=new Box(p%w,p/w);
            while(head<tail){int q=queue[head++],x=q%w,y=q/w;b.l=Math.min(b.l,x);b.r=Math.max(b.r,x);b.t=Math.min(b.t,y);b.b=Math.max(b.b,y);
                for(int d=0;d<4;d++){int xx=x+(d==0?-1:d==1?1:0),yy=y+(d==2?-1:d==3?1:0);if(xx<0||xx>=w||yy<0||yy>=h)continue;int z=yy*w+xx;if(!seen[z]&&redLCD(rgb[z],threshold)){seen[z]=true;queue[tail++]=z;}}
            }
            b.count=tail;double ratio=(double)b.w()/b.h();
            if(b.w()>=100&&b.h()>=40&&ratio>=1.55&&ratio<=3.4&&tail>=b.w()*b.h()*.47&&b.w()<=w*.98)out.add(b);
        }
        out.sort((a,b)->Integer.compare(b.count,a.count));return out.size()>3?out.subList(0,3):out;
    }
    private static int pixel(int[] rgb,int w,int h,double x,double y){int xx=(int)Math.round(x),yy=(int)Math.round(y);if(xx<0||xx>=w||yy<0||yy>=h)return 0;return (rgb[yy*w+xx]>>>8)&255;}
    private static final double[] FRACTIONS={.25,.5,.75}, EDGE_X={-.45,0,.45}, CORE_X={-.25,0,.25}, CORE_Y={.35,.55,.72};
    private static double contrast(int[] rgb,int w,int h,double c,double base,double ht,double hw){
        double side=0,top=0,bottom=0,pad=Math.max(1,hw*.30),inner=Math.max(.6,hw*.16);
        for(double f:FRACTIONS)for(int d=-1;d<=1;d+=2){double y=base-ht*f;double e=Math.min(pixel(rgb,w,h,c+d*hw,y),pixel(rgb,w,h,c+d*(hw-inner),y));side+=pixel(rgb,w,h,c+d*(hw+pad),y)-e;}
        for(double f:EDGE_X){double x=c+f*hw;top+=pixel(rgb,w,h,x,base-ht-pad)-Math.min(pixel(rgb,w,h,x,base-ht),pixel(rgb,w,h,x,base-ht+inner));bottom+=pixel(rgb,w,h,x,base+pad)-Math.min(pixel(rgb,w,h,x,base),pixel(rgb,w,h,x,base-inner));}
        return side/6*.65+top/3*.20+bottom/3*.15;
    }
    private static double core(int[] rgb,int w,int h,double c,double base,double ht,double hw){
        double sum=0;for(double dx:CORE_X)for(double f:CORE_Y)sum+=pixel(rgb,w,h,c+dx*hw,base-ht*f);
        double pad=Math.max(1,hw*.30);double bg=(pixel(rgb,w,h,c-hw-pad,base-ht*.55)+pixel(rgb,w,h,c+hw+pad,base-ht*.55))/2.0;
        return bg-sum/9;
    }
    private static Reading fit(int[] rgb,int w,int h,Box b){
        double best=-1,bx=0,bp=0,by=0,bh=0,bs=0,bfirst=0;double[] dark=new double[4];
        for(int xi=0;xi<=10;xi++)for(int pi=0;pi<=7;pi++)for(int yi=0;yi<=9;yi++)for(int hi=0;hi<=7;hi++)for(int si=0;si<=3;si++)for(int fi=0;fi<=1;fi++){
            double x=b.l+b.w()*(.17+.005*xi),pitch=b.w()*(.037+.002*pi),base=b.t+b.h()*(.86+.01*yi),unit=b.h()*(.045+.005*hi),first=b.h()*.015*fi,slope=-.10+.04*si,half=pitch*.40;
            if(pitch<5||unit<4)continue;double total=0,min=Double.POSITIVE_INFINITY;
            for(int i=0;i<4;i++){double q=contrast(rgb,w,h,x+i*pitch,base+i*pitch*slope,unit*(i+1)+first,half);total+=q;min=Math.min(min,q);}
            double score=total+2*min;
            if(min>=9&&total>=80&&score>best){best=score;bx=x;bp=pitch;by=base;bh=unit;bs=slope;bfirst=first;for(int i=0;i<4;i++)dark[i]=core(rgb,w,h,x+i*pitch,base+i*pitch*slope,unit*(i+1)+first,half);}
        }
        if(best<105)return null;
        int n=0;boolean off=false;for(double d:dark){if(d>=22){if(off)return null;n++;}else if(d<=10)off=true;else return null;}
        int l=(int)Math.floor(bx-bp*.45),r=(int)Math.ceil(bx+bp*3.45),t=(int)Math.floor(by+3*bp*bs-4*bh-bfirst),bottom=(int)Math.ceil(by+3);
        if(l<0||t<0||r>=w||bottom>=h)return null;
        return new Reading(l,t,r,bottom,n*25,n,best);
    }
    static Reading cng(int[] rgb,int w,int h){
        if(rgb==null||w<100||h<80||(long)w*h!=rgb.length)return null;
        Reading best=null;
        for(int threshold:new int[]{20,35,50,70,90})for(Box b:screens(rgb,w,h,threshold)){
            if(Thread.currentThread().isInterrupted())return null;
            Reading result=fit(rgb,w,h,b);if(result!=null&&(best==null||result.quality>best.quality))best=result;
        }
        return best;
    }
    static NeedleVision.Result petrol(int[] rgb,int w,int h){
        if(rgb==null||w<100||h<80||(long)w*h!=rgb.length)return null;
        NeedleVision.Result best=null;int low=101,high=-1;
        for(int threshold:new int[]{20,35,50,70,90})for(Box b:screens(rgb,w,h,threshold)){
            if(Thread.currentThread().isInterrupted())return null;
            NeedleVision.Result r=NeedleVision.fit(rgb,w,h,b.l,b.t,b.w(),b.h());
            if(r!=null){low=Math.min(low,r.percent);high=Math.max(high,r.percent);if(best==null||r.quality>best.quality)best=r;}
        }
        return high-low>10?null:best;
    }
    // Calibrated angle, clockwise or counterclockwise, whichever arc spans E to F
    // and contains the needle; reject degenerate or implausibly large sweeps.
    static int analog(double cx,double cy,double ex,double ey,double fx,double fy,double nx,double ny){
        double e=Math.atan2(ey-cy,ex-cx),f=Math.atan2(fy-cy,fx-cx),n=Math.atan2(ny-cy,nx-cx);
        if(Math.hypot(ex-cx,ey-cy)<8||Math.hypot(fx-cx,fy-cy)<8||Math.hypot(nx-cx,ny-cy)<8)return -1;
        double sweep=Math.atan2(Math.sin(f-e),Math.cos(f-e)),delta=Math.atan2(Math.sin(n-e),Math.cos(n-e));
        if(Math.abs(sweep)<Math.toRadians(35)||Math.abs(sweep)>Math.toRadians(175))return -1;
        double level=delta/sweep;if(level<-.08||level>1.08)return -1;
        return (int)Math.round(Math.max(0,Math.min(1,level))*20)*5;
    }
}
