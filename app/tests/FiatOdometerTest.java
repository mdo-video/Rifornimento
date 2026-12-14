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
        String calibration="83880;1000;FIAT|74137.0|CAN 29 bit · 6220010B4FFA";
        check(FiatOdometer.calibrationOffset(calibration)==9743.0);
        check(FiatOdometer.calibrated(calibration,"FIAT|74137.0|CAN 29 bit · 6220010B4FFA",1000)==83880.0);
        check(FiatOdometer.calibrated(calibration,"FIAT|74147.0|CAN 29 bit · 6220010B505E",2000)==83890.0);
        check(FiatOdometer.calibrated(calibration,"FIAT|74130.0|CAN 29 bit · 6220010B4FB4",2000)==null);
        check(FiatOdometer.calibrated(calibration,"FIAT|74137.0|CAN 29 bit · 6220010B4FFA",999)==null);
        check(FiatOdometer.calibrated(calibration,"STANDARD|83880|01 A6",2000)==null);
        check(FiatOdometer.calibrated(calibration,"FIAT|74137.0|CAN 11 bit (variante sperimentale) · 6220010B4FFA",2000)==null);
        check(FiatOdometer.calibrated("", "FIAT|74137.0|CAN 29 bit · 6220010B4FFA",2000)==null);
        check(FiatOdometer.preferEstimate(83880.0,1000,83650,900));
        check(!FiatOdometer.preferEstimate(83880.0,1000,83890,1100));
        check(!FiatOdometer.preferEstimate(83880.0,1000,83650,1100));
        check(FiatOdometer.comparisonDashboard(calibration)==83880);
        check(FiatOdometer.comparisonTime(calibration)==1000);
        check(FiatOdometer.dueAtStop(false,false,true,1000,61000));
        check(!FiatOdometer.dueAtStop(false,false,true,1000,60999));
        check(!FiatOdometer.dueAtStop(false,false,false,1000,61000));
        System.out.println("Fiat odometer experimental decoder tests passed");
    }
}
