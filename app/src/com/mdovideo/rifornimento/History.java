package com.mdovideo.rifornimento;
import java.util.ArrayList;
import java.util.List;
import java.util.Calendar;

/** Registro indipendente dalla UI. Le date non disponibili valgono zero. */
final class History {
    static final int LIMIT=2000;
    static final class Entry {
        final long time;
        final double euros;
        final int fuel;
        Entry(long t,double e,int f){time=t;euros=e;fuel=f;}
    }
    static boolean valid(double n){return n>0 && n<=500 && !Double.isNaN(n) && !Double.isInfinite(n);}
    static List<Entry> decode(String raw){
        List<Entry> list=new ArrayList<Entry>();
        if(raw==null||raw.isEmpty())return list;
        for(String line:raw.split(";")){
            try{
                String[] a=line.split(":");
                long t=Long.parseLong(a[0]);double n=Double.parseDouble(a[1]);int f=Integer.parseInt(a[2]);
                if(t>=0&&valid(n)&&f>=-1&&f<=3)list.add(new Entry(t,n,f));
            }catch(RuntimeException ignored){}
        }
        return list;
    }
    static List<Entry> migrate(List<Double> old){
        List<Entry> list=new ArrayList<Entry>();
        for(Double n:old)if(n!=null&&valid(n))list.add(new Entry(0,n,-1));
        return list;
    }
    static String encode(List<Entry> list){
        StringBuilder b=new StringBuilder();
        for(int i=Math.max(0,list.size()-LIMIT);i<list.size();i++){
            Entry e=list.get(i);if(!valid(e.euros))continue;
            if(b.length()>0)b.append(';');
            b.append(e.time).append(':').append(e.euros).append(':').append(e.fuel);
        }
        return b.toString();
    }
    static double sum(List<Entry> list){double total=0;for(Entry e:list)total+=e.euros;return total;}
    static double month(List<Entry> list,long now,int offset){
        Calendar from=Calendar.getInstance();from.setTimeInMillis(now);
        from.set(Calendar.DAY_OF_MONTH,1);from.set(Calendar.HOUR_OF_DAY,0);from.set(Calendar.MINUTE,0);from.set(Calendar.SECOND,0);from.set(Calendar.MILLISECOND,0);from.add(Calendar.MONTH,offset);
        Calendar to=(Calendar)from.clone();to.add(Calendar.MONTH,1);
        double total=0;for(Entry e:list)if(e.time>=from.getTimeInMillis()&&e.time<to.getTimeInMillis()&&e.time>0)total+=e.euros;
        return total;
    }
}
