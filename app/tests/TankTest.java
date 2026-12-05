package com.mdovideo.rifornimento;
import java.io.*;
public class TankTest{
    public static void main(String[] args)throws Exception{
        String name="Fiat Panda 0.9L Turbo TwinAir 5MT FWD (85 HP)";
        double n=TankCatalog.lookup(new FileInputStream(args[0]),name,2014,2014,875,86,0);
        if(Math.abs(n-37.1)>.01)throw new AssertionError("Panda "+n);
        if(TankCatalog.lookup(new FileInputStream(args[0]),name,2014,2014,875,86,3)!=0)throw new AssertionError("wrong fuel");
        String raw=name+"\t2011\t2018\t875\t86\t0\t35\n"+name+"\t2011\t2018\t875\t86\t0\t37\n";
        if(TankCatalog.lookup(new ByteArrayInputStream(raw.getBytes("UTF-8")),name,2014,2014,875,86,0)!=0)throw new AssertionError("ambiguous");
        System.out.println("Tank catalog tests OK");
    }
}
