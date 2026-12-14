package com.mdovideo.rifornimento;
/** Pure policy: bound repeated probes when the car is unavailable or parked. */
final class ObdRetry {
    static final long SAMPLE_MS=30000L,MAX_IDLE_MS=30*60*1000L;
    static long delay(int failures){
        return failures<=0?SAMPLE_MS:Math.min(300000L,30000L*(1L<<Math.min(4,failures-1)));
    }
}
