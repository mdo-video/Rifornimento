package com.mdovideo.rifornimento;
public class FiatOdometerTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        check(FiatOdometer.eligible("Fiat Panda 0.9 Turbo TwinAir","2014"));
        check(!FiatOdometer.eligible("Fiat Panda 1.2","2014"));
        check(FiatOdometer.protocol("A6\r")==6&&FiatOdometer.protocol("7")==7);
        check(FiatOdometer.protocol("A3")==-1);
        check(FiatOdometer.decode("62 20 01 0C CB 14")==83842.0);
        check(FiatOdometer.decode("622001000000")==null);
        check(FiatOdometer.decode("7F2231")==null);
        check(FiatOdometer.decode("6220010CCB14\r6220010CCB15")==null);
        check(FiatOdometer.decode("6220010CCB1400")==null);
        check(FiatOdometer.decode("NO DATA")==null);
        check(FiatOdometer.reportKm("FIAT|74130.0|CAN 29 bit · 6220010B4FB4")==74130.0);
        check(FiatOdometer.gap(83872,74130.0)==9742.0);
        check(FiatOdometer.reportKm("NO|0|NO DATA")==null);
        check(FiatOdometer.sameSource("FIAT|74130.0|CAN 29 bit · 6220010B4FB4","FIAT|74140.0|CAN 29 bit · 6220010B5018"));
        check(!FiatOdometer.sameSource("FIAT|74130.0|CAN 29 bit · 6220010B4FB4","STANDARD|83872|01 A6"));
        System.out.println("Fiat odometer experimental decoder tests passed");
    }
}
