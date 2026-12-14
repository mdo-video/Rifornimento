package com.mdovideo.rifornimento;
import java.util.*;
/** Standard scalar Mode 01 signals. No manufacturer-specific guessing. */
final class ObdMetrics {
    static final class Metric {
        final int pid,bytes,decimals; final String label,unit,group;
        Metric(int p,int b,String l,String u,int d,String g){pid=p;bytes=b;label=l;unit=u;decimals=d;group=g;}
    }
    static final Metric[] ALL={
        new Metric(0x2F,1,"Livello carburante","%",1,"Carburante e autonomia"),
        new Metric(0x5E,2,"Portata carburante","L/h",2,"Carburante e autonomia"),
        new Metric(0xA6,4,"Contachilometri totale","km",1,"Carburante e autonomia"),
        new Metric(0x0D,1,"Velocità","km/h",0,"Motore e guida"),
        new Metric(0x0C,2,"Giri motore","rpm",0,"Motore e guida"),
        new Metric(0x04,1,"Carico motore","%",1,"Motore e guida"),
        new Metric(0x11,1,"Posizione acceleratore (farfalla)","%",1,"Motore e guida"),
        new Metric(0x45,1,"Posizione relativa farfalla","%",2,"Motore e guida"),
        new Metric(0x47,1,"Posizione assoluta farfalla B","%",2,"Motore e guida"),
        new Metric(0x48,1,"Posizione assoluta farfalla C","%",2,"Motore e guida"),
        new Metric(0x49,1,"Sensore pedale acceleratore D","%",2,"Motore e guida"),
        new Metric(0x4A,1,"Sensore pedale acceleratore E","%",2,"Motore e guida"),
        new Metric(0x4B,1,"Sensore pedale acceleratore F","%",2,"Motore e guida"),
        new Metric(0x4C,1,"Comando attuatore farfalla","%",2,"Motore e guida"),
        new Metric(0x5A,1,"Posizione relativa pedale acceleratore","%",2,"Motore e guida"),
        new Metric(0x1F,2,"Tempo dall'avvio motore","s",0,"Motore e guida"),
        new Metric(0x0E,1,"Anticipo accensione","°",1,"Motore e guida"),
        new Metric(0x05,1,"Temperatura liquido refrigerante","°C",0,"Temperature"),
        new Metric(0x0F,1,"Temperatura aria aspirata","°C",0,"Temperature"),
        new Metric(0x46,1,"Temperatura esterna","°C",0,"Temperature"),
        new Metric(0x5C,1,"Temperatura olio motore","°C",0,"Temperature"),
        new Metric(0x42,2,"Tensione centralina","V",2,"Alimentazione e sensori"),
        new Metric(0x10,2,"Flusso aria MAF","g/s",2,"Alimentazione e sensori"),
        new Metric(0x0B,1,"Pressione collettore","kPa",0,"Alimentazione e sensori"),
        new Metric(0x33,1,"Pressione atmosferica","kPa",0,"Alimentazione e sensori"),
        new Metric(0x06,1,"Correzione carburante breve B1","%",1,"Alimentazione e sensori"),
        new Metric(0x07,1,"Correzione carburante lunga B1","%",1,"Alimentazione e sensori"),
        new Metric(0x08,1,"Correzione carburante breve B2","%",1,"Alimentazione e sensori"),
        new Metric(0x09,1,"Correzione carburante lunga B2","%",1,"Alimentazione e sensori"),
        new Metric(0x0A,1,"Pressione carburante","kPa",0,"Alimentazione e sensori"),
        new Metric(0x21,2,"Distanza con spia motore accesa","km",0,"Diagnostica"),
        new Metric(0x31,2,"Distanza da cancellazione errori","km",0,"Diagnostica"),
        new Metric(0x30,1,"Cicli riscaldamento da cancellazione errori","",0,"Diagnostica"),
        new Metric(0x4D,2,"Tempo con spia motore accesa","min",0,"Diagnostica"),
        new Metric(0x4E,2,"Tempo da cancellazione errori","min",0,"Diagnostica")
    };
    static Metric get(int pid){for(Metric m:ALL)if(m.pid==pid)return m;return null;}
    static boolean fast(int pid){return pid==0x2F||pid==0x5E||pid==0xA6||pid==0x0D||pid==0x0C||pid==0x04||pid==0x11;}
    static Integer fuelPercent(Double v){return v!=null&&Double.isFinite(v)&&v>=0&&v<=100?(int)Math.round(v):null;}
    static Integer odometer(Double v,int old){if(v==null||!Double.isFinite(v)||v<0||v>3000000)return null;int n=(int)Math.floor(v);return n>=old?n:null;}
}
