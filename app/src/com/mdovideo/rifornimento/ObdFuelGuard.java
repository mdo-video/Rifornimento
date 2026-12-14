package com.mdovideo.rifornimento;
/** Reject implausible fuel readings at ignition-off, before persistence or display.
 * Genuine zero remains possible, but requires fresh engine activity and confirmation.
 */
final class ObdFuelGuard {
    private int candidate=-1,count;
    private long first,last;
    void reset(){candidate=-1;count=0;first=last=0;}
    boolean accept(int previous,int level,boolean active,long sampledAt){
        if(level<0||level>100||sampledAt<=0){reset();return false;}
        boolean suspicious=level==0||(previous>=0&&previous-level>=10);
        if(!suspicious){reset();return true;}
        if(!active){reset();return false;}
        if(candidate<0||Math.abs(candidate-level)>2||sampledAt<last||sampledAt-last>30000L){
            candidate=level;count=1;first=last=sampledAt;return false;
        }
        if(sampledAt>last){count++;last=sampledAt;}
        return count>=3&&last-first>=10000L;
    }
}
