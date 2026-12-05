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
        final int fuel,odometer,fuelKm; final double quantity; final boolean full; final String station;
        Entry(long t,double e,int f){this(t,e,f,Double.NaN,-1,false,"");}
        Entry(long t,double e,int f,double q,int km,boolean filled,String s){this(t,e,f,q,km,filled,s,-1);}
        Entry(long t,double e,int f,double q,int km,boolean filled,String s,int fuelKm){time=t;euros=e;fuel=f;quantity=q;odometer=km;full=filled;station=s==null?"":s;this.fuelKm=fuelKm;}
        double unitPrice(){return validQuantity(quantity)?euros/quantity:Double.NaN;}
    }
    static boolean valid(double n){return n>0 && n<=500 && !Double.isNaN(n) && !Double.isInfinite(n);}
    static boolean validQuantity(double q){return Double.isFinite(q)&&q>0&&q<=250;}
    static boolean validEntry(Entry e){return e.time>=0&&valid(e.euros)&&e.fuel>=-1&&e.fuel<=3&&(Double.isNaN(e.quantity)||validQuantity(e.quantity))&&e.odometer>=-1&&e.odometer<=3000000&&e.station.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=80&&(e.fuelKm==-1||e.fuelKm>=1&&e.fuelKm<=3000&&e.full&&e.fuel>=0&&e.odometer>=0&&e.fuelKm<=e.odometer&&validQuantity(e.quantity));}
    private static String hex(String s){StringBuilder b=new StringBuilder();for(byte v:s.getBytes(java.nio.charset.StandardCharsets.UTF_8)){int n=v&255;b.append(Character.forDigit(n>>>4,16)).append(Character.forDigit(n&15,16));}return b.toString();}
    private static String unhex(String s){if(s.length()>160||s.length()%2!=0)throw new IllegalArgumentException();byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++){int a=Character.digit(s.charAt(i*2),16),c=Character.digit(s.charAt(i*2+1),16);if(a<0||c<0)throw new IllegalArgumentException();b[i]=(byte)(a*16+c);}return new String(b,java.nio.charset.StandardCharsets.UTF_8);}
    static List<Entry> decode(String raw){
        List<Entry> list=new ArrayList<Entry>();
        if(raw==null||raw.isEmpty())return list;
        for(String line:raw.split(";")){
            try{
                String[] a=line.split(":",-1);if(a.length!=3&&a.length!=7&&a.length!=8)continue;
                long t=Long.parseLong(a[0]);double n=Double.parseDouble(a[1]);int f=Integer.parseInt(a[2]);
                Entry e=a.length==3?new Entry(t,n,f):new Entry(t,n,f,Double.parseDouble(a[3]),Integer.parseInt(a[4]),"1".equals(a[5]),unhex(a[6]),a.length==8?Integer.parseInt(a[7]):-1);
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
            if(e.fuelKm>=0)b.append(':').append(e.fuelKm);
        }
        return b.toString();
    }
    /** Full-to-full estimate for one fuel only. A partial fill counts toward
     * the following full. Missing, unordered or incompatible records break
     * the chain; the starting full's quantity is never counted. */
    static final class Consumption {
        final int intervals,km;final double quantity,cost;
        Consumption(int n,int km,double q,double cost){this.intervals=n;this.km=km;quantity=q;this.cost=cost;}
        double average(){return km>0?100*quantity/km:Double.NaN;}
        double costPerKm(){return km>0?cost/km:Double.NaN;}
    }
    static Consumption measured(List<Entry> records,int fuel){
        if(fuel<0||fuel>3)return new Consumption(0,0,0,0);
        List<Entry> ordered=new ArrayList<Entry>(records);
        ordered.sort((x,y)->Long.compare(x.time,y.time));
        Entry start=null,previous=null;double q=0,cost=0,totalQ=0,totalCost=0;int n=0,totalKm=0;
        for(Entry e:ordered){
            if(!validEntry(e)||e.time<=0||e.fuel!=fuel){
                start=null;previous=null;q=cost=0;continue;
            }
            if(previous!=null&&(e.time<=previous.time||(e.odometer>=0&&previous.odometer>=0&&e.odometer<previous.odometer))){
                start=null;q=cost=0;
            }
            if(start!=null&&e.odometer>=0&&e.odometer<start.odometer){start=null;q=cost=0;}
            if(start!=null){
                if(!validQuantity(e.quantity)){start=null;q=cost=0;}
                else{
                    q+=e.quantity;cost+=e.euros;
                    if(e.full){
                        int distance=e.odometer<0?-1:e.odometer-start.odometer;
                        double avg=distance>0?100*q/distance:0;
                        if(distance>=100&&distance<=3000&&avg>=.5&&avg<=50){
                            n++;totalKm+=distance;totalQ+=q;totalCost+=cost;
                        }
                        start=null;q=cost=0;
                    }
                }
            }
            if(e.full&&e.odometer>=0){start=e;q=cost=0;}
            previous=e;
        }
        return new Consumption(n,totalKm,totalQ,totalCost);
    }
    // Closing full must state distance on THIS fuel since the preceding full.
    static Consumption measuredDual(List<Entry> records,int fuel){
        if(fuel<0||fuel>3)return new Consumption(0,0,0,0);
        List<Entry> ordered=new ArrayList<>(records);ordered.sort((x,y)->Long.compare(x.time,y.time));
        Entry start=null,previous=null;double q=0,cost=0,totalQ=0,totalCost=0;int n=0,totalKm=0;
        for(Entry e:ordered){
            if(!validEntry(e)||e.time<=0||e.fuel<0){start=null;previous=null;q=cost=0;continue;}
            if(previous!=null&&(e.time<=previous.time||e.odometer>=0&&previous.odometer>=0&&e.odometer<previous.odometer)){start=null;q=cost=0;}
            previous=e;
            if(start!=null&&e.odometer>=0&&e.odometer<start.odometer){start=null;q=cost=0;}
            if(e.fuel!=fuel)continue;
            if(start!=null){
                if(!validQuantity(e.quantity)){start=null;q=cost=0;}
                else{
                    q+=e.quantity;cost+=e.euros;
                    if(e.full){
                        int total=e.odometer<0?-1:e.odometer-start.odometer;
                        double avg=e.fuelKm>0?100*q/e.fuelKm:0;
                        if(e.fuelKm>=100&&total>=e.fuelKm&&avg>=.5&&avg<=50){
                            n++;totalKm+=e.fuelKm;totalQ+=q;totalCost+=cost;
                        }
                        start=null;q=cost=0;
                    }
                }
            }
            if(e.full&&e.odometer>=0){start=e;q=cost=0;}
        }
        return new Consumption(n,totalKm,totalQ,totalCost);
    }
    private static String decimal(double v,int places){return String.format(java.util.Locale.ITALY,"%."+places+"f",v);}
    private static String cell(String s){
        if(s==null)s="";
        // Prevent spreadsheet formula interpretation of user-entered text.
        String trimmed=s.trim();
        if(!trimmed.isEmpty()&&"=+-@".indexOf(trimmed.charAt(0))>=0)s="'"+s;
        return "\""+s.replace("\"","\"\"")+"\"";
    }
    static String csv(List<Entry> entries,String vehicle){
        StringBuilder out=new StringBuilder("\uFEFFData;Veicolo;Carburante;Importo EUR;Quantita;Unita;Prezzo unitario EUR;Contachilometri km;Pieno;Distributore;Km con questo carburante dal pieno precedente\r\n");
        java.text.SimpleDateFormat fmt=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",java.util.Locale.ITALY);
        for(Entry e:entries){
            if(!validEntry(e))continue;
            boolean quantity=validQuantity(e.quantity)&&e.fuel>=0;
            out.append(cell(e.time>0?fmt.format(new java.util.Date(e.time)):"")).append(';')
               .append(cell(vehicle)).append(';').append(cell(e.fuel>=0?Fuel.NAMES[e.fuel]:"")).append(';')
               .append(decimal(e.euros,2)).append(';').append(quantity?decimal(e.quantity,3):"").append(';')
               .append(quantity?(e.fuel==3?"kg":"L"):"").append(';').append(quantity?decimal(e.unitPrice(),3):"").append(';')
               .append(e.odometer>=0?Integer.toString(e.odometer):"").append(';').append(e.full?"Si":"No").append(';')
               .append(cell(e.station)).append(';').append(e.fuelKm>=0?Integer.toString(e.fuelKm):"").append("\r\n");
        }
        return out.toString();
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
