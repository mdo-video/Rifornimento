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
        final int fuel,odometer; final double quantity; final boolean full; final String station;
        Entry(long t,double e,int f){this(t,e,f,Double.NaN,-1,false,"");}
        Entry(long t,double e,int f,double q,int km,boolean filled,String s){time=t;euros=e;fuel=f;quantity=q;odometer=km;full=filled;station=s==null?"":s;}
        double unitPrice(){return validQuantity(quantity)?euros/quantity:Double.NaN;}
    }
    static boolean valid(double n){return n>0 && n<=500 && !Double.isNaN(n) && !Double.isInfinite(n);}
    static boolean validQuantity(double q){return Double.isFinite(q)&&q>0&&q<=250;}
    static boolean validEntry(Entry e){return e.time>=0&&valid(e.euros)&&e.fuel>=-1&&e.fuel<=3&&(Double.isNaN(e.quantity)||validQuantity(e.quantity))&&e.odometer>=-1&&e.odometer<=3000000&&e.station.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=80;}
    private static String hex(String s){StringBuilder b=new StringBuilder();for(byte v:s.getBytes(java.nio.charset.StandardCharsets.UTF_8)){int n=v&255;b.append(Character.forDigit(n>>>4,16)).append(Character.forDigit(n&15,16));}return b.toString();}
    private static String unhex(String s){if(s.length()>160||s.length()%2!=0)throw new IllegalArgumentException();byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++){int a=Character.digit(s.charAt(i*2),16),c=Character.digit(s.charAt(i*2+1),16);if(a<0||c<0)throw new IllegalArgumentException();b[i]=(byte)(a*16+c);}return new String(b,java.nio.charset.StandardCharsets.UTF_8);}
    static List<Entry> decode(String raw){
        List<Entry> list=new ArrayList<Entry>();
        if(raw==null||raw.isEmpty())return list;
        for(String line:raw.split(";")){
            try{
                String[] a=line.split(":",-1);if(a.length!=3&&a.length!=7)continue;
                long t=Long.parseLong(a[0]);double n=Double.parseDouble(a[1]);int f=Integer.parseInt(a[2]);
                Entry e=a.length==3?new Entry(t,n,f):new Entry(t,n,f,Double.parseDouble(a[3]),Integer.parseInt(a[4]),"1".equals(a[5]),unhex(a[6]));
                if(validEntry(e))list.add(e);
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
            Entry e=list.get(i);if(!validEntry(e))continue;
            if(b.length()>0)b.append(';');
            b.append(e.time).append(':').append(e.euros).append(':').append(e.fuel);
            if(!Double.isNaN(e.quantity)||e.odometer>=0||e.full||!e.station.isEmpty())b.append(':').append(e.quantity).append(':').append(e.odometer).append(':').append(e.full?1:0).append(':').append(hex(e.station));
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
