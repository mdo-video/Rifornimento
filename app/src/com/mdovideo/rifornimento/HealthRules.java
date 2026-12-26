package com.mdovideo.rifornimento;
import java.util.*;
/** Read-only, advisory rules. No inference of a specific failure from one sensor. */
final class HealthRules {
    static final long MAX_GAP=35000L;
    static final class Observation {
        final String code,title,evidence; final long at;
        Observation(String c,String t,String e,long a){code=c;title=t;evidence=e;at=a;}
    }
    private static final class Window {
        long start=-1,last=-1;int count;double low,high;
        void reset(){start=last=-1;count=0;}
        boolean add(long at,double value,long duration,int minimum){
            if(last>=0&&at<=last)return false;
            if(last<0||at-last>MAX_GAP){start=at;count=0;low=high=value;}
            last=at;count++;low=Math.min(low,value);high=Math.max(high,value);
            return count>=minimum&&at-start>=duration;
        }
    }
    private final Window temperature=new Window(),voltage=new Window(),trim=new Window(),idle=new Window();
    private long lastRpm=-1,lastTemp=-1,lastVolt=-1,lastTrim=-1;
    private static boolean good(Double d,double min,double max){return d!=null&&Double.isFinite(d)&&d>=min&&d<=max;}
    private static String n(double x){return String.format(Locale.ITALY,"%.1f",x);}
    void reset(){temperature.reset();voltage.reset();trim.reset();idle.reset();lastRpm=lastTemp=lastVolt=lastTrim=-1;}
    List<Observation> inspect(long now,Double rpm,Long rpmAt,Double speed,Double coolant,Long coolantAt,
        Double volts,Long voltAt,Double fuelTrim,Long trimAt,Double pedal){
        List<Observation> out=new ArrayList<>();
        boolean running=good(rpm,400,9000)&&rpmAt!=null&&now>=rpmAt&&now-rpmAt<=15000;
        if(!running){reset();return out;}
        // Conservative configurable-by-design advisory values, not manufacturer-specific limits.
        if(good(coolant,-40,180)&&coolantAt!=null&&now>=coolantAt&&now-coolantAt<=30000){
            if(coolantAt>lastTemp){lastTemp=coolantAt;
                if(coolant>=110){
                    if(temperature.add(coolantAt,coolant,30000,3))out.add(new Observation("coolant","Temperatura refrigerante elevata","Temperatura OBD "+n(temperature.low)+"–"+n(temperature.high)+" °C per almeno "+(temperature.last-temperature.start)/1000+" s. Soglia osservativa 110 °C; non è il limite specifico del costruttore.",now));
                }else temperature.reset();
            }
        }else temperature.reset();
        if(good(volts,6,20)&&voltAt!=null&&now>=voltAt&&now-voltAt<=30000){
            if(voltAt>lastVolt){lastVolt=voltAt;
                if(volts<12){
                    if(voltage.add(voltAt,volts,45000,4))out.add(new Observation("voltage","Tensione centralina bassa","Tensione ECU "+n(voltage.low)+"–"+n(voltage.high)+" V a motore acceso per almeno "+(voltage.last-voltage.start)/1000+" s. Non è un test della batteria o dell'alternatore.",now));
                }else voltage.reset();
            }
        }else voltage.reset();
        if(good(coolant,70,180)&&good(fuelTrim,-100,100)&&trimAt!=null&&now>=trimAt&&now-trimAt<=30000){
            if(trimAt>lastTrim){lastTrim=trimAt;
                if(Math.abs(fuelTrim)>=20){
                    if(trim.count>0&&Math.signum(trim.low)!=Math.signum(fuelTrim))trim.reset();
                    if(trim.add(trimAt,fuelTrim,45000,4))out.add(new Observation("trim","Correzione carburante persistente","Correzione breve B1 "+n(trim.low)+"–"+n(trim.high)+"% con motore caldo, per almeno "+(trim.last-trim.start)/1000+" s. Non identifica la causa.",now));
                }else trim.reset();
            }
        }else trim.reset();
        // Stationary, cold, reasonable idle band. Pedal position is required to exclude deliberate acceleration.
        if(good(speed,0,0)&&good(coolant,-20,40)&&good(rpm,450,1700)&&good(pedal,0,3)){
            if(rpmAt>lastRpm){lastRpm=rpmAt;if(idle.start>=0&&rpmAt-idle.start>60000L)idle.reset();idle.add(rpmAt,rpm,20000,5);
                if(idle.count>=5&&idle.last-idle.start>=20000&&idle.high-idle.low>=350){
                    out.add(new Observation("idle","Oscillazione regime a freddo","A veicolo fermo e pedale rilasciato: "+Math.round(idle.low)+"–"+Math.round(idle.high)+" rpm, refrigerante "+n(coolant)+" °C. Può riflettere il normale riscaldamento; verificare se ricorrente.",now));idle.reset();
                }
            }
        }else idle.reset();
        return out;
    }
}
