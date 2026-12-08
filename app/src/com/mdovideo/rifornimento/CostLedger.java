package com.mdovideo.rifornimento;
import java.time.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

/** Actual registered expenses and reimbursement requests are intentionally separate. */
final class CostLedger {
    static final String COSTS="ownership_costs_v1",TRIPS="professional_trips_v1";
    static final String[] LABELS={"Assicurazione","Bollo","Revisione","Pedaggi e parcheggi","Altre spese"};
    static final int LIMIT=500;
    static final long MAX_CENTS=10000000;
    static final class Cost {
        final String date,note;final int kind;final long cents;
        Cost(String d,int k,long c,String n){date=d;kind=k;cents=c;note=n;}
    }
    static final class Trip {
        final String date,route,reason,source;final int km10,rate10000;final long extras;
        Trip(String d,String r,String why,int k,int rate,String src,long e){date=d;route=r;reason=why;km10=k;rate10000=rate;source=src;extras=e;}
        long mileage(){return (km10*(long)rate10000+500)/1000;}
        long total(){return mileage()+extras;}
    }
    static boolean date(String d){return d!=null&&!d.isEmpty()&&VehicleCare.validDate(d);}
    static boolean note(String s,int max){return s!=null&&s.getBytes(StandardCharsets.UTF_8).length<=max&&!s.matches("(?s).*[\\p{Cntrl}].*");}
    static boolean valid(Cost c){return c!=null&&date(c.date)&&c.kind>=0&&c.kind<LABELS.length&&c.cents>0&&c.cents<=MAX_CENTS&&note(c.note,200);}
    static boolean valid(Trip t){return t!=null&&date(t.date)&&note(t.route,240)&&!t.route.trim().isEmpty()&&note(t.reason,200)&&note(t.source,160)&&!t.source.trim().isEmpty()&&t.km10>0&&t.km10<=100000&&t.rate10000>0&&t.rate10000<=200000&&t.extras>=0&&t.extras<=MAX_CENTS;}
    static String enc(String s){return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));}
    static String dec(String s){return new String(Base64.getUrlDecoder().decode(s),StandardCharsets.UTF_8);}
    static String encodeCosts(List<Cost> list){StringBuilder b=new StringBuilder();for(Cost c:list){if(b.length()>0)b.append(';');b.append(c.date).append(',').append(c.kind).append(',').append(c.cents).append(',').append(enc(c.note));}return b.toString();}
    static String encodeTrips(List<Trip> list){StringBuilder b=new StringBuilder();for(Trip t:list){if(b.length()>0)b.append(';');b.append(t.date).append(',').append(t.km10).append(',').append(t.rate10000).append(',').append(t.extras).append(',').append(enc(t.route)).append(',').append(enc(t.reason)).append(',').append(enc(t.source));}return b.toString();}
    static List<Cost> costs(String raw){
        ArrayList<Cost> out=new ArrayList<>();if(raw==null||raw.length()>512*1024)return out;
        for(String row:raw.split(";",-1))try{String[] a=row.split(",",-1);if(a.length!=4)continue;Cost c=new Cost(a[0],Integer.parseInt(a[1]),Long.parseLong(a[2]),dec(a[3]));if(valid(c)&&out.size()<LIMIT)out.add(c);}catch(RuntimeException ignored){}
        return out;
    }
    static List<Trip> trips(String raw){
        ArrayList<Trip> out=new ArrayList<>();if(raw==null||raw.length()>512*1024)return out;
        for(String row:raw.split(";",-1))try{String[] a=row.split(",",-1);if(a.length!=7)continue;Trip t=new Trip(a[0],dec(a[4]),dec(a[5]),Integer.parseInt(a[1]),Integer.parseInt(a[2]),dec(a[6]),Long.parseLong(a[3]));if(valid(t)&&out.size()<LIMIT)out.add(t);}catch(RuntimeException ignored){}
        return out;
    }
    static boolean validCosts(String raw){return raw!=null&&raw.equals(encodeCosts(costs(raw)));}
    static boolean validTrips(String raw){return raw!=null&&raw.equals(encodeTrips(trips(raw)));}
    static LocalDate day(long timestamp){return Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate();}
    static boolean in(String date,LocalDate from,LocalDate to){return date.compareTo(from.toString())>=0&&date.compareTo(to.toString())<=0;}
    static final class Summary {
        final long[] cents=new long[2+LABELS.length];int unknown;
        long total(){long n=0;for(long c:cents)n+=c;return n;}
    }
    static Summary summarize(List<History.Entry> history,List<Maintenance.Entry> maintenance,List<Cost> costs,LocalDate from,LocalDate to){
        Summary s=new Summary();
        for(History.Entry e:history){if(!History.validEntry(e))continue;if(e.time<=0){s.unknown++;continue;}if(in(day(e.time).toString(),from,to))s.cents[0]+=Math.round(e.euros*100);}
        for(Maintenance.Entry e:maintenance)if(in(e.date,from,to)){if(e.cents>=0)s.cents[1]+=e.cents;else s.unknown++;}
        for(Cost c:costs)if(valid(c)&&in(c.date,from,to))s.cents[c.kind+2]+=c.cents;
        return s;
    }
    static final class Distance {
        final LocalDate from,to;final int km;
        Distance(LocalDate f,LocalDate t,int k){from=f;to=t;km=k;}
    }
    static Distance distance(List<VehicleCare.Reading> readings,List<History.Entry> history,LocalDate from,LocalDate to){
        TreeMap<Long,Integer> sorted=new TreeMap<>();
        for(VehicleCare.Reading r:readings)if(r.time>0&&r.km>=0&&r.km<=VehicleCare.MAX_KM&&in(day(r.time).toString(),from,to)){Integer p=sorted.put(r.time,r.km);if(p!=null&&p!=r.km)return null;}
        for(History.Entry e:history)if(e.time>0&&e.odometer>=0&&e.odometer<=VehicleCare.MAX_KM&&in(day(e.time).toString(),from,to)){Integer p=sorted.put(e.time,e.odometer);if(p!=null&&p!=e.odometer)return null;}
        int last=-1;for(int n:sorted.values()){if(n<last)return null;last=n;}
        if(sorted.size()<2)return null;LocalDate first=day(sorted.firstKey()),end=day(sorted.lastKey());int km=sorted.lastEntry().getValue()-sorted.firstEntry().getValue();
        return km>0&&end.isAfter(first)?new Distance(first,end,km):null;
    }
    // Excel formula injection prevention; fields are semicolon-separated.
    static String csvText(String s){String q=s==null?"":s;String trimmed=q.trim();if(!trimmed.isEmpty()&&"=+-@".indexOf(trimmed.charAt(0))>=0)q="'"+q;return "\""+q.replace("\"","\"\"")+"\"";}
    static String money(long cents){return java.math.BigDecimal.valueOf(cents,2).toPlainString().replace('.',',');}
    static String rate(int rate10000){return java.math.BigDecimal.valueOf(rate10000,4).toPlainString().replace('.',',');}
    static String km(int km10){return java.math.BigDecimal.valueOf(km10,1).toPlainString().replace('.',',');}
}
