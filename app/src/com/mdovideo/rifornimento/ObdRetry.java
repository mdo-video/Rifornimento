package com.mdovideo.rifornimento;
/** Bounded, non-escalating reconnect policy. */
final class ObdRetry {
    static final long SAMPLE_MS=30000L,MAX_IDLE_MS=2*60*60*1000L,PARKED_MS=30*60*1000L;
    static long delay(int failures,boolean hadLive,boolean triggered){
        if(triggered)return 30000L;
        return hadLive&&failures<=1?30000L:300000L;
    }
}
