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
        System.out.println("Gauge tests OK");
    }
}
