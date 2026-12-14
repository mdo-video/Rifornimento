package com.mdovideo.rifornimento;
public class ObdRetryTest{
    public static void main(String[] args){
        if(ObdRetry.burstExpired(1000,31000,1)||ObdRetry.burstExpired(1000,91000,3))throw new AssertionError("early");
        if(!ObdRetry.burstExpired(1000,121000,3)||!ObdRetry.burstExpired(1000,91000,4))throw new AssertionError("bounded");
        if(ObdRetry.RETRY_MS!=30000L||ObdRetry.COMPATIBILITY_MS!=60000L||ObdRetry.DISCOVERY_LIMIT_MS!=15000L)throw new AssertionError("timing");
        if(ObdRetry.remainingSeconds(31000,1000)!=30||ObdRetry.remainingSeconds(31000,1500)!=30||ObdRetry.remainingSeconds(31000,2000)!=29||ObdRetry.remainingSeconds(31000,30999)!=1||ObdRetry.remainingSeconds(31000,31000)!=0||ObdRetry.remainingSeconds(31000,32000)!=0)throw new AssertionError("countdown");
        System.out.println("OBD discovery retry and countdown tests passed");
    }
}
