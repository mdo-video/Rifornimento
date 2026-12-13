package com.mdovideo.rifornimento;
public class ObdDataTest {
    static void check(boolean yes){if(!yes)throw new AssertionError();}
    public static void main(String[] args){
        check(Math.abs(ObdData.decode(0x2F,"012F\r41 2F 80\r>")-50.196078)<0.001);
        check(ObdData.decode(0x2F,"412F00")==0.0);
        check(ObdData.decode(0x2F,"412FFF")==100.0);
        check(ObdData.decode(0x5E,"415E0064")==5.0);
        check(ObdData.decode(0x0C,"410C1AF8")==1726.0);
        check(ObdData.decode(0x42,"414237B0")==14.256);
        check(ObdData.decode(0x2F,"NO DATA")==null);
        check(ObdData.decode(0x2F,"412F80\r412F81")==null);
        check(ObdData.decode(0x2F,"412F8000")==null);
        check(ObdData.decode(0x2F,"412F80\r412F80")!=null);
        byte[] b=ObdData.payload("SEARCHING...\r410080000001",0,4);
        check(ObdData.supports(b,0,1)&&ObdData.supports(b,0,32)&&!ObdData.supports(b,0,2));
        check(!ObdData.supports(null,0,1));
        System.out.println("OBD parser tests passed");
    }
}
