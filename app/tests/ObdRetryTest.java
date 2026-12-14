package com.mdovideo.rifornimento;
public class ObdRetryTest{
    public static void main(String[] args){
        long[] expected={30000,30000,60000,120000,240000,300000,300000};
        for(int i=0;i<expected.length;i++)if(ObdRetry.delay(i)!=expected[i])throw new AssertionError("retry "+i);
        if(ObdRetry.delay(Integer.MAX_VALUE)!=300000||ObdRetry.MAX_IDLE_MS!=1800000)throw new AssertionError("bounds");
        System.out.println("OBD retry tests passed");
    }
}
