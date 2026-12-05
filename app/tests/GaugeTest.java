package com.mdovideo.rifornimento;
public class GaugeTest{
    public static void main(String[] args){
        double[] a=new double[80];
        for(int i=0;i<a.length;i++)a[i]=i<40?220:70;
        if(GaugeReader.estimate(a)!=50)throw new AssertionError("half");
        for(int i=0;i<a.length;i++)a[i]=i<20?220:70;
        if(GaugeReader.estimate(a)!=25)throw new AssertionError("quarter");
        for(int i=0;i<a.length;i++)a[i]=120;
        if(GaugeReader.estimate(a)!=-1)throw new AssertionError("flat");
        for(int i=0;i<a.length;i++)a[i]=(i/10)%2==0?220:70;
        if(GaugeReader.estimate(a)!=-1)throw new AssertionError("ambiguous");
        for(int i=0;i<a.length;i++)a[i]=240-2*i;
        if(GaugeReader.estimate(a)!=-1)throw new AssertionError("gradient");
        int w=400,h=200;int[] pixels=new int[w*h];
        java.util.Arrays.fill(pixels,0xff252525);
        for(int y=80;y<=94;y++)for(int x=100;x<=260;x++)if(y==80||y==81||y==93||y==94||x<=102||x>=258||x<180)pixels[y*w+x]=0xffeeeeee;
        java.util.List<GaugeReader.Hit> hits=GaugeReader.detect(pixels,w,h);
        boolean ok=false;for(GaugeReader.Hit hit:hits)if(Math.abs(hit.percent-50)<=5)ok=true;
        if(!ok)throw new AssertionError("automatic bar detection");
        java.util.Arrays.fill(pixels,0xff777777);
        if(!GaugeReader.detect(pixels,w,h).isEmpty())throw new AssertionError("blank image");
        System.out.println("Gauge tests OK");
    }
}
