package com.mdovideo.rifornimento;
import java.util.*;
final class GaugeReader {
    private GaugeReader(){}
    static final class Hit {
        final int left,top,right,bottom,percent; final double slope,score;
        Hit(int l,int t,int r,int b,int p,double s,double q){left=l;top=t;right=r;bottom=b;percent=p;slope=s;score=q;}
        double y(double x){return (top+bottom)/2.0+slope*x;}
    }
    static int estimate(double[] a){
        if(a==null||a.length<24)return -1;
        int n=a.length;double[] smooth=new double[n];
        for(int i=0;i<n;i++){double[] z=new double[5];for(int j=0;j<5;j++)z[j]=a[Math.max(0,Math.min(n-1,i+j-2))];Arrays.sort(z);smooth[i]=z[2];}
        double[] order=smooth.clone();Arrays.sort(order);double lo=order[n/10],hi=order[n-1-n/10];if(hi-lo<35)return -1;
        int best=-1,wrongBest=n;double cut=(lo+hi)/2;
        for(int k=n/10;k<=n-n/10;k++){int wrong=0;for(int i=0;i<n;i++)if((smooth[i]>cut)!=(i<k))wrong++;if(wrong<wrongBest){wrongBest=wrong;best=k;}}
        if(best<0||wrongBest>.13*n)return -1;
        int bright=0,dark=0;for(int i=0;i<best;i++)if(smooth[i]>=lo+.7*(hi-lo))bright++;for(int i=best;i<n;i++)if(smooth[i]<=lo+.3*(hi-lo))dark++;
        if(bright<best*.72||dark<(n-best)*.72)return -1;
        return (int)Math.round(20.0*best/n)*5;
    }
    // Sample the interior along the line selected by the user, not the illuminated outline.
    static int estimateLine(int[] rgb,int w,int h,int x1,int y1,int x2,int y2){
        if(rgb==null||w<24||h<8||rgb.length!=w*h)return -1;
        if(x1>x2){int tmp=x1;x1=x2;x2=tmp;tmp=y1;y1=y2;y2=tmp;}
        int length=x2-x1;
        if(length<24||x1<0||x2>=w||y1<0||y1>=h||y2<0||y2>=h||Math.abs(y2-y1)>length*.25)return -1;
        double[] samples=new double[80];
        int half=Math.max(1,Math.min(12,(int)(length*.018)));
        for(int i=0;i<samples.length;i++){
            double f=.025+.95*(i+.5)/samples.length;
            int x=(int)Math.round(x1+length*f),y=(int)Math.round(y1+(y2-y1)*f);
            double sum=0;int count=0;
            for(int dy=-half;dy<=half;dy++)if(y+dy>=0&&y+dy<h){
                int c=rgb[(y+dy)*w+x];
                sum+=(54*((c>>16)&255)+183*((c>>8)&255)+19*(c&255))/256.0;count++;
            }
            samples[i]=sum/count;
        }
        return estimate(samples);
    }
    static int at(int[] g,int w,int h,int x,int y,double slope){int yy=y+(int)Math.round(slope*x);return yy<0||yy>=h?0:g[yy*w+x];}
    static List<Hit> detect(int[] rgb,int w,int h){
        List<Hit> hits=new ArrayList<Hit>();if(w<80||h<40||rgb.length!=w*h)return hits;
        int[] g=new int[rgb.length];for(int i=0;i<g.length;i++){int c=rgb[i];g[i]=(54*((c>>16)&255)+183*((c>>8)&255)+19*(c&255))/256;}
        int min=Math.max(32,(int)(w*.035)),gap=Math.max(2,w/300);
        for(double slope:new double[]{0,.035,-.035,.07,-.07})for(int threshold:new int[]{75,95,115,125,155,185,215}){
            if(Thread.currentThread().isInterrupted())return new ArrayList<Hit>();
            List<List<int[]>> rows=new ArrayList<List<int[]>>();
            for(int y=0;y<h;y++){
                List<int[]> runs=new ArrayList<int[]>();int l=-1,last=-1,count=0;
                for(int x=0;x<=w;x++){
                    boolean bright=x<w&&at(g,w,h,x,y,slope)>=threshold;
                    if(bright){if(l<0)l=x;last=x;count++;}
                    if(l>=0&&(x==w||x-last>gap)){int len=last-l+1;if(len>=min&&len<=w*.65&&count>=.8*len)runs.add(new int[]{l,last});l=-1;last=-1;count=0;}
                }rows.add(runs);
            }
            for(int y=0;y<h;y++)for(int[] a:rows.get(y)){
                int width=a[1]-a[0];
                for(int y2=y+Math.max(5,(int)(width*.035));y2<h&&y2<=y+width*.22;y2++)for(int[] b:rows.get(y2)){
                    int mismatch=Math.abs(a[0]-b[0])+Math.abs(a[1]-b[1]);
                    if(mismatch>width*.10)continue;
                    int l=Math.max(a[0],b[0]),r=Math.min(a[1],b[1]),height=y2-y;
                    if((r-l)<6*height)continue;
                    int pad=Math.max(3,(int)((r-l)*.06));l+=pad;r-=pad;if(r-l<24)continue;
                    int mid0=y+Math.max(2,height/3),mid1=y2-Math.max(1,height/3);if(mid1<=mid0)continue;
                    double[] samples=new double[80];double border=0,avg=0;
                    for(int i=0;i<80;i++){int x=l+(int)((i+.5)*(r-l)/80);double sum=0;for(int yy=mid0;yy<mid1;yy++)sum+=at(g,w,h,x,yy,slope);samples[i]=sum/(mid1-mid0);avg+=samples[i];border+=(at(g,w,h,x,y,slope)+at(g,w,h,x,y2,slope))/2.0;}
                    avg/=80;border/=80;if(border-avg<20)continue;
                    double[] sorted=samples.clone();Arrays.sort(sorted);double contrast=sorted[71]-sorted[8];
                    int percent=estimate(samples);boolean empty=percent<0&&contrast<25&&border-avg>65;
                    if(empty)percent=0;if(percent<0)continue;
                    double score=(empty?border-avg:contrast)*(r-l)/(1.0+mismatch);
                    if(score<800)continue;
                    int edge=0;for(int yy=y+2;yy<y2-1;yy++)if(at(g,w,h,Math.min(w-1,r+pad),yy,slope)>=threshold)edge++;
                    if(edge<Math.max(1,(height-3)*.35))continue;
                    hits.add(new Hit(l,y,r,y2,percent,slope,score));
                }
            }
        }
        Collections.sort(hits,new Comparator<Hit>(){public int compare(Hit a,Hit b){return Double.compare(b.score,a.score);}});
        List<Hit> result=new ArrayList<Hit>();for(Hit a:hits){boolean same=false;for(Hit b:result){double x=(a.left+a.right)/2.0;if(Math.abs(a.y(x)-b.y(x))<Math.max(8,Math.max(a.bottom-a.top,b.bottom-b.top))&&Math.min(a.right,b.right)>Math.max(a.left,b.left))same=true;}if(!same){result.add(a);if(result.size()==5)break;}}
        return result;
    }
}
