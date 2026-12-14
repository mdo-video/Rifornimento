package com.mdovideo.rifornimento;
import java.io.*;
public class TankTest{
    public static void main(String[] args)throws Exception{
        String name="Fiat Panda 0.9L Turbo TwinAir 5MT FWD (85 HP)";
        String consumptionRows="Fiat\tPanda 1.2\t2012\t2018\t1242\t69\tBenzina\t5.2\t-\t-\n"
            +"Fiat\tPanda 1.2\t2012\t2018\t1242\t69\tGPL\t7.1\t-\t-\n";
        String spec="1242 / 2014 · 69 CV";
        if(VehicleCatalog.exactConsumption(new ByteArrayInputStream(consumptionRows.getBytes("UTF-8")),"Fiat Panda 1.2",spec,0)!=5.2)throw new AssertionError("exact petrol consumption");
        if(VehicleCatalog.exactConsumption(new ByteArrayInputStream(consumptionRows.getBytes("UTF-8")),"Fiat Panda 1.2",spec,2)!=7.1)throw new AssertionError("exact LPG consumption");
        if(VehicleCatalog.exactConsumption(new ByteArrayInputStream(consumptionRows.getBytes("UTF-8")),"Fiat Panda 1.2",spec,3)!=0)throw new AssertionError("wrong fuel consumption");
        if(VehicleCatalog.exactConsumption(new ByteArrayInputStream(consumptionRows.getBytes("UTF-8")),"Fiat Panda 1.2","1242 / 2019 · 69 CV",0)!=0)throw new AssertionError("wrong year");
        String conflicting=consumptionRows+"Fiat\tPanda 1.2\t2012\t2018\t1242\t69\tBenzina\t6.2\t-\t-\n";
        if(VehicleCatalog.exactConsumption(new ByteArrayInputStream(conflicting.getBytes("UTF-8")),"Fiat Panda 1.2",spec,0)!=0)throw new AssertionError("ambiguous consumption");

        double n=TankCatalog.lookup(new FileInputStream(args[0]),name,2014,2014,875,86,0);
        if(Math.abs(n-37.1)>.01)throw new AssertionError("Panda "+n);
        if(TankCatalog.lookup(new FileInputStream(args[0]),name,2014,2014,875,86,3)!=0)throw new AssertionError("wrong fuel");
        String raw=name+"\t2011\t2018\t875\t86\t0\t35\n"+name+"\t2011\t2018\t875\t86\t0\t37\n";
        if(TankCatalog.lookup(new ByteArrayInputStream(raw.getBytes("UTF-8")),name,2014,2014,875,86,0)!=0)throw new AssertionError("ambiguous");
        String sample="Fiat Panda 1.2 69 CV\t2012\t2020\t1242\t69\t0\t37\nFiat Panda 1.2 70 CV\t2012\t2020\t1242\t70\t0\t35\n";
        if(TankCatalog.candidates(new ByteArrayInputStream(sample.getBytes("UTF-8")),"Fiat Panda","1242 / 2014",0).size()!=2)throw new AssertionError("manual profile candidates");
        if(TankCatalog.candidates(new ByteArrayInputStream(sample.getBytes("UTF-8")),"Fiat Panda","1242 / 2014",3).size()!=0)throw new AssertionError("no kg/l mix");
        if(TankCatalog.Spec.parse("1242 / 2014– · 69 CV")==null)throw new AssertionError("open production range");
        TankCatalog.Candidate m=TankCatalog.manufacturerCandidate("Lancia Ypsilon 1.2L 5MT LPG FWD (69 HP)","1242 / 2019 · 69 CV",2);
        if(m==null||m.capacity!=30.5||TankCatalog.manufacturerCandidate("Lancia Ypsilon 1.2L 5MT LPG FWD (69 HP)","1242 / 2019 · 69 CV",0).capacity!=40)throw new AssertionError("verified separate capacities");
        TankCatalog.Candidate cng=TankCatalog.manufacturerCandidate("Fiat Panda 0.9 TwinAir Natural Power","875 / 2012 · 80 CV",3);
        if(cng==null||cng.capacity!=12||!cng.description().contains("kg"))throw new AssertionError("CNG mass not water volume");
        if(TankCatalog.manufacturerCandidate("Fiat Panda 1.2 EasyPower","1242 / 2012 · 69 CV",2).capacity!=30.5)throw new AssertionError("usable LPG not gross volume");
        if(TankCatalog.manufacturerCandidate("Lancia Ypsilon 1.2L","1242 / 2019 · 69 CV",0)!=null)throw new AssertionError("ambiguous factory variant not auto filled");
        if(TankCatalog.candidates(new ByteArrayInputStream(sample.getBytes("UTF-8")),"Fiat Panda","",0).size()!=2)throw new AssertionError("manual profile without year");
        int[] counts=CatalogFiles.counts(new ByteArrayInputStream(sample.getBytes("UTF-8")),CatalogFiles.TANKS);
        if(counts[0]!=2||counts[1]!=0)throw new AssertionError("tank coverage counts");
        try{CatalogFiles.counts(new ByteArrayInputStream("bad".getBytes("UTF-8")),CatalogFiles.ACI);throw new AssertionError("malformed catalog accepted");}catch(IOException expected){}
        String alias="Volkswagen Golf 2.0 TDI\t2019\t2022\t1968\t150\t1\t50\n";
        if(TankCatalog.lookup(new ByteArrayInputStream(alias.getBytes("UTF-8")),"VW Golf 2.0 TDI",2020,2020,1968,149,1)!=50)throw new AssertionError("normalized exact name and rounded power");
        if(TankCatalog.lookup(new ByteArrayInputStream(alias.getBytes("UTF-8")),"VW Golf 2.0 TDI",2020,2020,1968,148,1)!=0)throw new AssertionError("power mismatch");
        if(TankCatalog.lookup(new ByteArrayInputStream(alias.getBytes("UTF-8")),"VW Golf",2020,2020,1968,150,1)!=0)throw new AssertionError("family alone not automatic");
        String gas="Test Car CNG\t2020\t2022\t999\t90\t3\t12\nTest Car CNG\t2020\t2022\t999\t90\t0\t40\n";
        if(TankCatalog.lookup(new ByteArrayInputStream(gas.getBytes("UTF-8")),"Test Car CNG",2021,2021,999,90,3)!=12||TankCatalog.lookup(new ByteArrayInputStream(gas.getBytes("UTF-8")),"Test Car CNG",2021,2021,999,90,0)!=40)throw new AssertionError("extended catalog separates fuel");
        if(TankCatalog.candidates(new ByteArrayInputStream(gas.getBytes("UTF-8")),"Test Car CNG","999 / 2021 · 90 CV",3).size()!=1)throw new AssertionError("CNG candidate");
        TankCatalog.Candidate sandero=TankCatalog.manufacturerCandidate("Dacia Sandero 1.2 Eco-G 120","1199 / 2026 · 120 CV",2);
        if(sandero==null||sandero.capacity!=49.6||TankCatalog.manufacturerCandidate("Dacia Sandero 1.2 Eco-G 120","1199 / 2025 · 120 CV",2)!=null)throw new AssertionError("Dacia verified model year only");
        if(TankCatalog.officialCapacity("Lancia Ypsilon 1.2L 5MT LPG FWD (69 HP)","1242 / 2021– · 69 CV",0)!=40||TankCatalog.officialCapacity("Lancia Ypsilon 1.2L 5MT LPG FWD (69 HP)","1242 / 2021– · 69 CV",2)!=30.5)throw new AssertionError("documented open generation");
        if(TankCatalog.officialCapacity("Fiat Panda 1.2 EasyPower","1242 / 2012– · 69 CV",2)!=0)throw new AssertionError("unknown generation remains conservative");
        String qubo="Fiat Qubo 1.4L Natural Power 5MT FWD (70 HP)",qd="1360 / 2008–2019 · 77 CV";
        if(TankCatalog.officialCapacity(qubo,qd,0)!=45||TankCatalog.officialCapacity(qubo,qd,3)!=13)throw new AssertionError("documented variant with catalog cylinder discrepancy");
        if(TankCatalog.officialCapacity("Fiat Qubo 1.4L 5MT FWD (77 HP)",qd,3)!=0)throw new AssertionError("no methane for petrol-only variant");
        String dup="Test\tAuto 1.0\t2020\t2022\t999\t90\tBenzina\t5.0\tx\tx\nTest\tAuto 1.0\t2020\t2022\t999\t90\tBenzina\t6.0\tx\tx\nTest\tAuto 1.0\t2020\t2022\t999\t90\tBenzina\t5.0\tx\tx\n";
        java.util.List<VehicleCatalog.Car> cars=VehicleCatalog.search(new ByteArrayInputStream(dup.getBytes("UTF-8")),"Test Auto 2021");
        if(cars.size()!=1||cars.get(0).consumption!=0)throw new AssertionError("conflicting duplicate consumption is unknown");
        String okay=dup.replace("6.0","5.0");
        cars=VehicleCatalog.search(new ByteArrayInputStream(okay.getBytes("UTF-8")),"Test Auto 2021");
        if(cars.size()!=1||cars.get(0).consumption!=5)throw new AssertionError("identical duplicate grouped");
        String yaris="Toyota Yaris 1.5L eCVT FWD (91 HP)", yd="1490 / 2020 · 91 CV";
        if(TankCatalog.officialCapacity(yaris,yd,0)!=36)throw new AssertionError("saved Yaris profile");
        if(TankCatalog.officialCapacity("Toyota Yaris 1.5 Hybrid e-CVT", "1490 / 2021 · 92 CV",0)!=36)throw new AssertionError("Yaris alias");
        if(TankCatalog.officialCapacity("Toyota Yaris Cross 1.5 eCVT FWD",yd,0)!=0||TankCatalog.officialCapacity("Toyota Yaris 1.5 CVT FWD",yd,0)!=0||TankCatalog.officialCapacity(yaris,yd,2)!=0||TankCatalog.officialCapacity(yaris,"1497 / 2020 · 91 CV",0)!=0)throw new AssertionError("reject incompatible variant");
        String equivalent="Test Model 1.2L TwinAir 5MT FWD (85 HP)\t2014\t2018\t1242\t85\t0\t42\n";
        if(TankCatalog.lookup(new ByteArrayInputStream(equivalent.getBytes("UTF-8")),"Test Model 1.2 Twin Air 5MT FWD 86 CV",2015,2015,1242,86,0)!=42)throw new AssertionError("equivalent technical spelling");
        if(TankCatalog.lookup(new ByteArrayInputStream(equivalent.getBytes("UTF-8")),"Test Model 1.2 Twin Air 5MT AWD 86 CV",2015,2015,1242,86,0)!=0)throw new AssertionError("different drivetrain");
        String disagree=equivalent+"Test Model 1.2 Twin Air 5MT FWD 86 CV\t2014\t2018\t1242\t86\t0\t45\n";
        if(TankCatalog.lookup(new ByteArrayInputStream(disagree.getBytes("UTF-8")),"Test Model 1.2 Twin Air 5MT FWD 86 CV",2015,2015,1242,86,0)!=0)throw new AssertionError("reject normalized conflicts");
        System.out.println("Tank catalog tests OK");
    }
}
