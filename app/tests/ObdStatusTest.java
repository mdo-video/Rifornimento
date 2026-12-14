package com.mdovideo.rifornimento;
public class ObdStatusTest {
    public static void main(String[] args){
        if(!ObdStatus.label(ObdStatus.Stage.ADAPTER).equals("Bluetooth collegato"))throw new AssertionError();
        if(!ObdStatus.label(ObdStatus.Stage.ECU).equals("Centralina collegata"))throw new AssertionError();
        if(ObdStatus.label(ObdStatus.Stage.READ_OK).contains("collegato"))throw new AssertionError("snapshot is not a live socket");
        if(!ObdStatus.failure(ObdStatus.Stage.WAIT_ECU).contains("centralina non risponde"))throw new AssertionError();
        if(!ObdStatus.likelyAdapter("OBDII")||!ObdStatus.likelyAdapter("ELM 327")||ObdStatus.likelyAdapter("Xiaomi 15 Ultra")||ObdStatus.likelyAdapter(null))throw new AssertionError();
        check(false,true,ObdStatus.Stage.READ_OK,true,false,ObdStatus.Dashboard.UNCONFIGURED);
        check(true,false,ObdStatus.Stage.READ_OK,true,false,ObdStatus.Dashboard.DISCONNECTED);
        check(true,true,ObdStatus.Stage.READ_OK,false,false,ObdStatus.Dashboard.DISCONNECTED);
        check(true,true,ObdStatus.Stage.READ_OK,true,false,ObdStatus.Dashboard.CONNECTED);
        check(true,true,ObdStatus.Stage.IDLE,true,true,ObdStatus.Dashboard.CONNECTING);
        check(true,true,ObdStatus.Stage.IDLE,true,false,ObdStatus.Dashboard.DISCONNECTED);
        check(true,true,ObdStatus.Stage.ERROR,true,false,ObdStatus.Dashboard.DISCONNECTED);
        for(ObdStatus.Stage stage:new ObdStatus.Stage[]{ObdStatus.Stage.CONNECTING,ObdStatus.Stage.ADAPTER,ObdStatus.Stage.WAIT_ECU,ObdStatus.Stage.ECU})
            check(true,true,stage,true,false,ObdStatus.Dashboard.CONNECTING);
        System.out.println("OBD status tests passed");
    }
    private static void check(boolean configured,boolean permitted,ObdStatus.Stage stage,boolean monitor,boolean scanning,ObdStatus.Dashboard expected){
        if(ObdStatus.dashboard(configured,permitted,stage,monitor,scanning)!=expected)
            throw new AssertionError("Unexpected dashboard status: "+stage+" / "+expected);
    }
}
