package com.mdovideo.rifornimento;
public class ObdRetryTest{
    public static void main(String[] args){
        for(int i=1;i<=10000;i++){
            if(ObdRetry.delay(i,false,false)!=300000L)throw new AssertionError("away "+i);
            if(ObdRetry.delay(i,true,false)!=(i==1?30000L:300000L))throw new AssertionError("loss "+i);
            if(ObdRetry.delay(i,false,true)!=30000L)throw new AssertionError("trigger "+i);
        }
        if(ObdRetry.MAX_IDLE_MS!=7200000L||ObdRetry.PARKED_MS!=1800000L)throw new AssertionError("bounds");
        System.out.println("OBD retry tests passed");
    }
}
