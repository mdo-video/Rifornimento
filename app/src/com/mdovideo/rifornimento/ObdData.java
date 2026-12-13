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
    static boolean supports(byte[] bitmap,int base,int pid){
        int bit=pid-base-1;
        return bitmap!=null&&bitmap.length==4&&bit>=0&&bit<32&&((bitmap[bit/8]&255)&(128>>(bit%8)))!=0;
    }
    static Double decode(int pid,String raw){
        int n=(pid==0x0C||pid==0x10||pid==0x42||pid==0x5E)?2:1;
        byte[] p=payload(raw,pid,n);
        if(p==null)return null;
        int a=p[0]&255,b=n==2?p[1]&255:0;
        switch(pid){
            case 0x2F:return a*100.0/255;
            case 0x0C:return (a*256+b)/4.0;
            case 0x0D:return (double)a;
            case 0x05:return (double)(a-40);
            case 0x10:return (a*256+b)/100.0;
            case 0x42:return (a*256+b)/1000.0;
            case 0x5E:return (a*256+b)/20.0;
            default:return null;
        }
    }
}
