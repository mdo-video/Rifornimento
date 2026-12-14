package com.mdovideo.rifornimento;
public class ObdStatusTest {
    public static void main(String[] args){
        if(!ObdStatus.label(ObdStatus.Stage.ADAPTER).equals("Bluetooth collegato"))throw new AssertionError();
        if(!ObdStatus.label(ObdStatus.Stage.ECU).equals("Centralina collegata"))throw new AssertionError();
        if(ObdStatus.label(ObdStatus.Stage.READ_OK).contains("collegato"))throw new AssertionError("snapshot is not a live socket");
        if(!ObdStatus.failure(ObdStatus.Stage.WAIT_ECU).contains("centralina non risponde"))throw new AssertionError();
        if(!ObdStatus.likelyAdapter("OBDII")||!ObdStatus.likelyAdapter("ELM 327")||ObdStatus.likelyAdapter("Xiaomi 15 Ultra")||ObdStatus.likelyAdapter(null))throw new AssertionError();
        System.out.println("OBD status tests passed");
    }
}
