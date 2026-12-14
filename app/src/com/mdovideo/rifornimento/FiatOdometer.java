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
    static Double reportKm(String report){
        if(report==null)return null;
        String[] p=report.split("\\|",3);
        if(p.length!=3||!("STANDARD".equals(p[0])||"FIAT".equals(p[0])))return null;
        try{double v=Double.parseDouble(p[1]);return Double.isFinite(v)&&v>0&&v<=3000000?v:null;}
        catch(NumberFormatException e){return null;}
    }
    static boolean sameSource(String oldReport,String newReport){
        if(reportKm(oldReport)==null||reportKm(newReport)==null)return false;
        String[] a=oldReport.split("\\|",3),b=newReport.split("\\|",3);
        if(!a[0].equals(b[0]))return false;
        if("STANDARD".equals(a[0]))return a[2].equals(b[2]);
        return a[2].startsWith("CAN 29 bit · 622001")&&b[2].startsWith("CAN 29 bit · 622001")||
               a[2].startsWith("CAN 11 bit (variante sperimentale) · 622001")&&b[2].startsWith("CAN 11 bit (variante sperimentale) · 622001");
    }
    /** Estimated calibration from a dashboard reading, never an ECU write. */
    static Double calibrated(String comparison,String report,long readAt){
        if(comparison==null||report==null||readAt<=0||!report.startsWith("FIAT|"))return null;
        String[] parts=comparison.split(";",3);
        if(parts.length!=3||!parts[2].startsWith("FIAT|")||!sameSource(parts[2],report))return null;
        try{
            int dash=Integer.parseInt(parts[0]);
            long baselineAt=Long.parseLong(parts[1]);
            Double baseline=reportKm(parts[2]),current=reportKm(report);
            if(baselineAt<=0||readAt<baselineAt||dash<0||dash>3000000||baseline==null||current==null||current<baseline)return null;
            double estimate=dash+(current-baseline);
            return Double.isFinite(estimate)&&estimate>=0&&estimate<=3000000?estimate:null;
        }catch(NumberFormatException e){return null;}
    }
    static Double calibrationOffset(String comparison){
        if(comparison==null)return null;
        String[] p=comparison.split(";",3);
        if(p.length!=3||!p[2].startsWith("FIAT|"))return null;
        try{int dash=Integer.parseInt(p[0]);long at=Long.parseLong(p[1]);Double raw=reportKm(p[2]);return dash>=0&&dash<=3000000&&at>0&&raw!=null?dash-raw:null;}
        catch(NumberFormatException e){return null;}
    }
    /** Prefer a fresh enough calibrated estimate, never silently replace a newer or larger confirmed total. */
    static boolean preferEstimate(Double estimate,long readAt,int confirmed,long confirmedAt){
        return estimate!=null&&Double.isFinite(estimate)&&estimate>=0&&estimate<=3000000&&readAt>0&&readAt>=confirmedAt&&estimate>=confirmed;
    }
    static int comparisonDashboard(String comparison){
        if(comparison==null)return -1;
        String[] p=comparison.split(";",3);
        if(p.length!=3||reportKm(p[2])==null)return -1;
        try{int n=Integer.parseInt(p[0]);return n>=0&&n<=3000000&&Long.parseLong(p[1])>0?n:-1;}
        catch(NumberFormatException e){return -1;}
    }
    static long comparisonTime(String comparison){
        if(comparisonDashboard(comparison)<0)return 0;
        return Long.parseLong(comparison.split(";",3)[1]);
    }
    static boolean dueAtStop(boolean initial,boolean requested,boolean calibrated,long lastAttempt,long now){
        return initial||requested||(calibrated&&(lastAttempt<0||now-lastAttempt>=60000L));
    }
    static double gap(int dashboard,double candidate){return dashboard-candidate;}
    static String response(String raw){
        if(raw==null)return "nessuna risposta";
        String s=raw.replaceAll("[^A-Za-z0-9 ?\\r\\n]","").replaceAll("\\s+"," ").trim();
        return s.isEmpty()?"nessuna risposta":s.substring(0,Math.min(180,s.length()));
    }
}
