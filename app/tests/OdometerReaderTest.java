package com.mdovideo.rifornimento;
public class OdometerReaderTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args){
        check(OdometerReader.parse("6°C 173132 km\n20:31").unique()==173132,"Qubo");
        check(OdometerReader.parse("83628km\n7.5°C").unique()==83628,"Panda");
        check(OdometerReader.parse("83.628 km").unique()==83628,"Italian thousands");
        check(OdometerReader.parse("173 132 km").unique()==173132,"space thousands");
        check(OdometerReader.parse("ODO: 123456\nRange 479 km").unique()==123456,"explicit");
        check(OdometerReader.parse("Contachilometri totale\n123456").unique()==123456,"next line");
        check(OdometerReader.parse("TRIP 123.4 km\nAutonomia 479 km\n20:31\n50 km/h").unique()==-1,"exclude");
        check(OdometerReader.parse("Range\n479 km").unique()==-1,"range heading");
        check(OdometerReader.parse("12,5 km\n123.4 km").unique()==-1,"decimals");
        check(OdometerReader.parse("12345 km\n54321 km").candidates.size()==2,"ambiguous");
        check(OdometerReader.parse("20:31\n123456").unique()==-1,"unlabelled");
        check(OdometerReader.parse("ODO 9999999").unique()==-1,"upper bound");
        System.out.println("Odometer tests OK");
    }
}
