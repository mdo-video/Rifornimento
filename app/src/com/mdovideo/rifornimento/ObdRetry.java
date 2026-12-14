package com.mdovideo.rifornimento;
final class ObdRetry {
    static final long SAMPLE_MS=30000L,PARKED_MS=30*60*1000L;
    static final long DISCOVERY_LIMIT_MS=15000L,DISCOVERY_PAUSE_MS=20000L,COMPATIBILITY_MS=60000L,RETRY_MS=30000L,COOLDOWN_MS=120000L,BURST_MS=120000L;
    static boolean burstExpired(long start,long now,int failures){return failures>=4||now-start>=BURST_MS;}
}
