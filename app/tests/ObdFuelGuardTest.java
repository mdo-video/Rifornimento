package com.mdovideo.rifornimento;
public class ObdFuelGuardTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        ObdFuelGuard g=new ObdFuelGuard();
        check(g.accept(63,62,true,1000));
        for(int i=1;i<=100;i++)check(!g.accept(62,0,false,1000+i*5000));
        check(!g.accept(62,0,true,600000));
        check(!g.accept(62,0,true,605000));
        check(!g.accept(62,0,false,610000));
        check(g.accept(62,61,true,615000));
        check(!g.accept(62,30,false,620000));
        check(g.accept(0,62,false,625000));
        check(!g.accept(2,0,true,630000));
        check(!g.accept(2,0,true,635000));
        check(g.accept(2,0,true,640000));
        check(!g.accept(62,0,false,645000));
        check(!g.accept(62,0,true,650000));
        check(!g.accept(62,0,true,650000));
        check(!g.accept(62,0,true,650000));
        System.out.println("OBD fuel guard regression tests passed");
    }
}
