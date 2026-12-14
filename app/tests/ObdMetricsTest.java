package com.mdovideo.rifornimento;
public class ObdMetricsTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        check(ObdData.decode(0xA6,"41A6000CCB14")==83842.0);
        check(ObdData.decode(0xA6,"41A6FFFFFFFF")==429496729.5);
        check(ObdMetrics.odometer(83842.9,83842)==83842);
        check(ObdMetrics.odometer(83841.0,83842)==null);
        check(ObdMetrics.odometer(null,83842)==null);
        check(ObdMetrics.fuelPercent(83.4)==83);
        check(ObdMetrics.fuelPercent(Double.NaN)==null);
        check(ObdMetrics.fuelPercent(101.0)==null);
        check(ObdData.decode(0x0F,"410F40")==24.0);
        check(ObdData.decode(0x21,"41210064")==100.0);
        check(ObdData.decode(0x31,"41310064")==100.0);
        check(ObdData.decode(0xA6,"41A60000")==null);
        check("0102".equals(ObdData.rawPayload("41 12 01 02",0x12)));
        check(ObdData.rawPayload("411201\r411202",0x12)==null);
        check(ObdData.rawPayload("NO DATA",0x12)==null);
        check(Math.abs(ObdData.decode(0x45,"414510")-6.2745098)<0.0001);
        check(Math.abs(ObdData.decode(0x49,"414932")-19.607843)<0.0001);
        check(Math.abs(ObdData.decode(0x4A,"414A32")-19.607843)<0.0001);
        check(ObdData.decode(0x49,"41493200")==null);
        check(ObdData.readiness("0007A1A1").contains("Componenti: completato"));
        check(ObdData.readiness("00110000").contains("Mancate accensioni: non completato"));
        check(ObdData.readiness("0007")==null);
        System.out.println("OBD live metric tests passed");
    }
}
