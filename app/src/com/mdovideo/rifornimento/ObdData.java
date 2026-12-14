package com.mdovideo.rifornimento;
import java.util.Locale;
/** Standard OBD-II mode 01 only. Ambiguous or malformed ECU responses fail closed. */
final class ObdData {
    private ObdData(){}
    static byte[] payload(String raw,int pid,int bytes){
        if(raw==null)return null;
        byte[] found=null;
        String prefix=String.format(Locale.ROOT,"41%02X",pid);
        for(String line:raw.toUpperCase(Locale.ROOT).split("[\\r\\n]+")){
            String s=line.replaceAll("\\s","").replace(">","");
            if(!s.matches("[0-9A-F]+")||!s.startsWith(prefix)||s.length()!=4+bytes*2)continue;
            byte[] data=new byte[bytes];
            for(int i=0;i<bytes;i++)data[i]=(byte)Integer.parseInt(s.substring(4+i*2,6+i*2),16);
            if(found!=null&&!java.util.Arrays.equals(found,data))return null;
            found=data;
        }
        return found;
    }
    static String rawPayload(String raw,int pid){
        if(raw==null)return null;
        String found=null,prefix=String.format(Locale.ROOT,"41%02X",pid);
        for(String line:raw.toUpperCase(Locale.ROOT).split("[\\r\\n]+")){
            String s=line.replaceAll("\\s","").replace(">","");
            if(!s.startsWith(prefix)||!s.matches("[0-9A-F]+")||s.length()<6||s.length()>132||s.length()%2!=0)continue;
            String value=s.substring(4);
            if(found!=null&&!found.equals(value))return null;
            found=value;
        }
        return found;
    }
    static boolean supports(byte[] bitmap,int base,int pid){
        int bit=pid-base-1;
        return bitmap!=null&&bitmap.length==4&&bit>=0&&bit<32&&((bitmap[bit/8]&255)&(128>>(bit%8)))!=0;
    }
    /** PID 41 contains readiness flags, not a DTC or scalar sensor reading. */
    static String readiness(String hex){
        if(hex==null||!hex.matches("[0-9A-Fa-f]{8}"))return null;
        int b=Integer.parseInt(hex.substring(2,4),16);
        String[] names={"Mancate accensioni","Sistema carburante","Componenti"};
        StringBuilder out=new StringBuilder("Controlli del ciclo di guida");
        for(int i=0;i<3;i++){
            boolean enabled=(b&(1<<i))!=0,incomplete=(b&(1<<(i+4)))!=0;
            out.append("\n").append(names[i]).append(": ").append(!enabled?"non abilitato / non supportato":incomplete?"non completato":"completato");
        }
        return out.toString();
    }
    static Double decode(int pid,String raw){
        ObdMetrics.Metric m=ObdMetrics.get(pid);if(m==null)return null;
        byte[] p=payload(raw,pid,m.bytes);if(p==null)return null;
        int a=p[0]&255,b=p.length>1?p[1]&255:0;
        int ab=a*256+b;
        switch(pid){
            case 0x45:case 0x47:case 0x48:case 0x49:case 0x4A:case 0x4B:case 0x4C:case 0x5A:
            case 0x2F:case 0x04:case 0x11:return a*100.0/255;
            case 0x0C:return ab/4.0;
            case 0x05:case 0x0F:case 0x46:case 0x5C:return (double)(a-40);
            case 0x06:case 0x07:case 0x08:case 0x09:return (a-128)*100.0/128;
            case 0x0E:return a/2.0-64;
            case 0x0A:return a*3.0;
            case 0x10:return ab/100.0;
            case 0x42:return ab/1000.0;
            case 0x5E:return ab/20.0;
            case 0xA6:return ((a*16777216L)+(b*65536L)+((p[2]&255)*256L)+(p[3]&255))/10.0;
            case 0x1F:case 0x21:case 0x31:case 0x4D:case 0x4E:return (double)ab;
            default:return (double)a;
        }
    }
}
