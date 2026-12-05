package com.mdovideo.rifornimento;
import java.util.Arrays;

/** Conservative reader for a selected horizontal, left-to-right illuminated bar. */
final class GaugeReader {
    private GaugeReader(){}
    static int estimate(double[] samples){
        if(samples==null||samples.length<24)return -1;
        int n=samples.length;
        double[] smooth=new double[n];
        for(int i=0;i<n;i++){
            double[] window=new double[5];
            for(int j=0;j<5;j++)window[j]=samples[Math.max(0,Math.min(n-1,i+j-2))];
            Arrays.sort(window);smooth[i]=window[2];
        }
        double[] ordered=smooth.clone();Arrays.sort(ordered);
        double lo=ordered[n/10],hi=ordered[n-1-n/10];
        if(hi-lo<35)return -1;
        double cut=(lo+hi)/2;
        double best=1;int boundary=-1;
        for(int k=n/10;k<=n-n/10;k++){
            int wrong=0;
            for(int i=0;i<n;i++)if((smooth[i]>cut)!=(i<k))wrong++;
            double error=(double)wrong/n;
            if(error<best){best=error;boundary=k;}
        }
        if(boundary<0||best>.13)return -1;
        // Reject gradients without a distinctly illuminated and dark plateau.
        int bright=0,dark=0;
        for(int i=0;i<boundary;i++)if(smooth[i]>=lo+.7*(hi-lo))bright++;
        for(int i=boundary;i<n;i++)if(smooth[i]<=lo+.3*(hi-lo))dark++;
        if(bright<boundary*.72||dark<(n-boundary)*.72)return -1;
        return Math.max(0,Math.min(100,(int)Math.round(20.0*boundary/n)*5));
    }
}
