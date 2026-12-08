package com.mdovideo.rifornimento;
import java.util.*;
import java.util.regex.*;
import java.text.SimpleDateFormat;

/** Conservative parser. Never invent fields or silently select one of several different totals. */
final class ReceiptParser {
    static final class Result {
        double total=Double.NaN,quantity=Double.NaN,price=Double.NaN;
        int fuel=-1,odometer=-1;
        String unit="",station="",warning="";
        long date=-1;
        boolean conflict;
        void warn(String s){warning=warning.isEmpty()?s:warning+" · "+s;}
    }
    private static final String NUM="(?<![\\d.,])(\\d{1,4}[,.]\\d{1,3})(?![\\d.,])";
    private static final Pattern NUMBER=Pattern.compile(NUM);
    private static final Pattern QUANTITY=Pattern.compile("(?i)"+NUM+"\\s*(kg|litri|litro|l|lt)\\b(?!\\s*/)");
    private static final Pattern PRICE=Pattern.compile("(?i)(?:€|eur|euro)\\s*/\\s*(?:kg|l|lt|litri)\\b|(?:prezzo\\s*(?:unitario|al\\s*litro|al\\s*kg)|€/l|€/kg)");
    private static final Pattern TOTAL=Pattern.compile("(?i)\\b(?:totale(?:\\s+(?:pagato|erogato|documento|da\\s+pagare|rifornimento))?|importo(?:\\s+(?:totale|pagato|erogato))?|pagato)\\b");
    private static final Pattern QLABEL=Pattern.compile("(?i)\\b(?:quantit[àa]|litri|litro|kg\\s+erogati)\\b");
    private static double val(String s){try{return Double.parseDouble(s.replace(',','.'));}catch(Exception e){return Double.NaN;}}
    private static void add(List<Double> list,double v,double max){if(!Double.isFinite(v)||v<=0||v>max)return;for(double n:list)if(Math.abs(n-v)<.00001)return;list.add(v);}
    private static String lastNumber(String s){Matcher m=NUMBER.matcher(s);String out="";while(m.find())out=m.group(1);return out;}
    private static double unique(List<Double> l){return l.size()==1?l.get(0):Double.NaN;}
    static Result parse(String raw){
        Result r=new Result();if(raw==null||raw.trim().isEmpty()){r.warn("Nessun testo leggibile");return r;}
        String text=raw.replace('\u00a0',' ').replace('\r','\n');
        if(text.length()>20000)text=text.substring(0,20000);
        String[] lines=text.split("\\n");List<Double> totals=new ArrayList<>(),qs=new ArrayList<>(),prices=new ArrayList<>();
        Set<Integer> fuels=new HashSet<>();Set<String> units=new HashSet<>();Set<Long> dates=new HashSet<>();Set<Integer> kms=new HashSet<>();
        for(int i=0;i<lines.length;i++){
            String line=lines[i].trim();if(line.isEmpty())continue;
            String lower=line.toLowerCase(Locale.ITALY);
            if(lower.matches(".*\\b(?:benzina|senza piombo|unleaded)\\b.*"))fuels.add(0);
            if(lower.matches(".*\\b(?:gasolio|diesel)\\b.*"))fuels.add(1);
            if(lower.matches(".*\\b(?:gpl|lpg)\\b.*"))fuels.add(2);
            if(lower.matches(".*\\b(?:metano|cng)\\b.*"))fuels.add(3);
            boolean tax=lower.matches(".*\\b(?:iva|imponibile|imposta|sconto|resto|contanti|preautorizzazione)\\b.*");
            boolean priceLine=PRICE.matcher(line).find();
            if(priceLine)add(prices,val(lastNumber(line)),6);
            if(!tax&&!priceLine&&TOTAL.matcher(line).find()){
                String n=lastNumber(line);if(n.isEmpty()&&i+1<lines.length&&lines[i+1].trim().matches("\\d{1,3}[,.]\\d{2}\\s*(?:€|EUR)?"))n=lastNumber(lines[i+1]);add(totals,val(n),500);
            }
            if(!priceLine&&!tax){Matcher qm=QUANTITY.matcher(line);while(qm.find()){add(qs,val(qm.group(1)),250);units.add(qm.group(2).equalsIgnoreCase("kg")?"kg":"L");}
                if(QLABEL.matcher(line).find()&&!TOTAL.matcher(line).find()){String n=lastNumber(line);if(!n.isEmpty())add(qs,val(n),250);if(lower.matches(".*\\b(?:litri|litro)\\b.*"))units.add("L");if(lower.matches(".*\\bkg\\b.*"))units.add("kg");}
            }
            Matcher d=Pattern.compile("(?<!\\d)(\\d{1,2})[./-](\\d{1,2})[./-](20\\d{2}|\\d{2})(?!\\d)").matcher(line);
            while(d.find()){try{int year=Integer.parseInt(d.group(3));if(year<100)year+=2000;SimpleDateFormat fmt=new SimpleDateFormat("dd/MM/yyyy",Locale.ITALY);fmt.setLenient(false);Date dt=fmt.parse(d.group(1)+"/"+d.group(2)+"/"+year);if(year>=2000&&dt.getTime()<=System.currentTimeMillis())dates.add(dt.getTime());}catch(Exception ignored){}}
            Matcher km=Pattern.compile("(?i)\\b(?:odometro|contachilometri|chilometraggio|km\\s*[:=])\\s*[:=]?\\s*(\\d{1,7})(?!\\d)").matcher(line);
            if(km.find()){int n=Integer.parseInt(km.group(1));if(n<=3000000)kms.add(n);}
            if(r.station.isEmpty()&&lower.startsWith("distributore:")){String n=line.substring(line.indexOf(':')+1).trim();if(n.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=80)r.station=n;}
        }
        r.total=unique(totals);r.quantity=unique(qs);r.price=unique(prices);
        if(fuels.size()==1)r.fuel=fuels.iterator().next();
        if(units.size()==1)r.unit=units.iterator().next();
        if(dates.size()==1)r.date=dates.iterator().next();
        if(kms.size()==1)r.odometer=kms.iterator().next();
        if(fuels.size()>1||units.size()>1||totals.size()>1||qs.size()>1||prices.size()>1){r.conflict=true;r.warn("Più valori possibili: verifica il testo");}
        if(dates.size()>1)r.warn("Più date: scegli quella corretta");
        if(r.fuel>=0&&!r.unit.isEmpty()&&(r.fuel==3)!=r.unit.equals("kg")){r.conflict=true;r.warn("Unità non coerente con il carburante");}
        if(Double.isFinite(r.total)&&Double.isFinite(r.quantity)&&Double.isFinite(r.price)&&Math.abs(r.total-r.quantity*r.price)>Math.max(.06,r.total*.005)){r.conflict=true;r.warn("Quantità × prezzo non coincide con il totale");}
        if(!Double.isFinite(r.total))r.warn("Importo non riconosciuto");
        if(!Double.isFinite(r.quantity))r.warn("Quantità non riconosciuta");
        return r;
    }
}
