package com.mdovideo.rifornimento;
import java.util.Locale;
/** Experimental FIAT 500 DID 2001 candidate. Not verified on Panda 319.
 * Reference: https://pelican.clutch.engineering/cars/fiat/500/parameters
 * No security access, diagnostic-session changes, writes, routines or ECU resets.
 */
final class FiatOdometer {
    static boolean eligible(String model,String details){
        String s=(model+" "+details).toLowerCase(Locale.ROOT);
        return (s.contains("fiat")||s.contains("panda"))&&(s.contains("panda")||s.contains("500"))&&(s.contains("twinair")||s.contains("twin air"));
    }
    static int protocol(String raw){
        if(raw==null)return -1;
        String s=raw.replaceAll("\\s","").toUpperCase(Locale.ROOT);
        if(s.matches("A?[6789]"))return s.charAt(s.length()-1)-'0';
        return -1;
    }
    static Double decode(String raw){
        if(raw==null)return null;
        Double found=null;
        for(String line:raw.toUpperCase(Locale.ROOT).split("[\\r\\n]+")){
            String s=line.replaceAll("\\s","").replace(">","");
            if(!s.matches("622001[0-9A-F]{6}"))continue;
            double km=Integer.parseInt(s.substring(6),16)/10.0;
            if(km<=0||km>1677721)return null;
            if(found!=null&&Double.compare(found,km)!=0)return null;
            found=km;
        }
        return found;
    }
    static String response(String raw){
        if(raw==null)return "nessuna risposta";
        String s=raw.replaceAll("[^A-Za-z0-9 ?\\r\\n]","").replaceAll("\\s+"," ").trim();
        return s.isEmpty()?"nessuna risposta":s.substring(0,Math.min(180,s.length()));
    }
}
