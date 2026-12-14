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
        System.out.println("Fiat odometer experimental decoder tests passed");
    }
}
