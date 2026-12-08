package com.mdovideo.rifornimento;
import java.io.*;
import java.util.*;
import java.security.*;
final class BackupFormat {
    static final int MAX_BYTES=8*1024*1024,MAX_STRING=512*1024,MAX_KEYS=4000;
    static final String MAGIC="RIFORNIMENTO-BACKUP",LEGACY="legacy";
    static final class Vehicle{
        String id;Map<String,Object> data=new TreeMap<String,Object>(),trip=new TreeMap<String,Object>();
    }
    static final class Snapshot{
        long created;int slots;String active;
        Map<String,Object> global=new TreeMap<String,Object>();
        List<Vehicle> cars=new ArrayList<Vehicle>();
        int entries(){int count=0;for(Vehicle car:cars){Object h=car.data.get("history_v1");if(h instanceof String)count+=History.decode((String)h).size();else{Object old=car.data.get("elog");if(old instanceof String&&!((String)old).isEmpty())count+=((String)old).split(",").length;}}return count;}
    }
    static boolean id(String s){return LEGACY.equals(s)||(s!=null&&s.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"));}
    static boolean allowed(String key,Object value,int type){
        if(key==null||key.length()>2048||value==null)return false;
        if(type==0){
            if(key.equals("setup")||key.equals("live_prices")||key.equals("dynamic_saving"))return value instanceof Boolean;
            if(key.equals("trip_reserve"))return value instanceof Integer&&Arrays.asList(15,20,25,30).contains(value);
            if(key.equals("comparison_min_saving"))return bounded(value,0,500);
            if(key.equals("comparison_detour_weight"))return bounded(value,0,.5);
            return false;
        }
        if(type==2){
            if(key.equals("trip_round"))return value instanceof Boolean;
            return (key.equals("trip_origin")||key.equals("trip_destination")||key.equals("trip_label")||key.equals("trip_km"))&&value instanceof String&&((String)value).length()<=4000;
        }
        if(key.equals("car")||key.equals("carDetails")||key.equals("carSource"))return value instanceof String&&((String)value).length()<=4000;
        if(key.equals(CostLedger.COSTS))return value instanceof String&&CostLedger.validCosts((String)value);
        if(key.equals(CostLedger.TRIPS))return value instanceof String&&CostLedger.validTrips((String)value);
        if(key.equals(Maintenance.LOG))return value instanceof String&&Maintenance.validLog((String)value);
        if(Maintenance.planKey(key))return value instanceof String&&Maintenance.validPlan((String)value);
        if(key.equals(VehicleCare.LOG))return value instanceof String&&VehicleCare.validLog((String)value);
        if(VehicleCare.dueKey(key))return value instanceof String&&VehicleCare.validDate((String)value);
        if(key.equals("elog")||key.equals("history_v1"))return value instanceof String&&((String)value).length()<=MAX_STRING;
        if(key.equals("fuel")||key.equals("factory_fuel_v1"))return integer(value,0,3);
        if(key.equals("comparison_mode"))return integer(value,0,3);
        if(key.equals("euros"))return bounded(value,0,500);
        if(key.equals("cons")||key.startsWith("cons:tank:"))return bounded(value,.01,50);
        if(key.equals("cons_profiles_v1")||key.startsWith("tank_reviewed:tank:")||key.startsWith("cons_checked:tank:"))return value instanceof Boolean;
        if(key.startsWith("cons_source:tank:"))return value instanceof String&&((String)value).length()<=4000;
        if(key.equals("auto"))return value instanceof Boolean;
        if(key.startsWith("tank:"))return bounded(value,0,250);
        if(key.startsWith("fill:tank:"))return integer(value,-1,100);
        if(key.startsWith("range:tank:"))return integer(value,-1,3000);
        if(key.startsWith("aci_rate:tank:")||key.startsWith("aci_ref:tank:"))return bounded(value,0,20);
        if(key.startsWith("aci_year:tank:"))return integer(value,0,9999);
        if(key.startsWith("aci_ref_name:tank:"))return value instanceof String&&((String)value).length()<=4000;
        if(key.startsWith("color:"))return value instanceof Integer;
        return false;
    }
    private static boolean integer(Object v,int lo,int hi){return v instanceof Integer&&(Integer)v>=lo&&(Integer)v<=hi;}
    private static boolean bounded(Object v,double lo,double hi){return v instanceof Float&&Float.isFinite((Float)v)&&(Float)v>=lo&&(Float)v<=hi;}
    static Map<String,Object> filter(Map<String,?> raw,int type){
        Map<String,Object> result=new TreeMap<String,Object>();for(Map.Entry<String,?> e:raw.entrySet())if(allowed(e.getKey(),e.getValue(),type))result.put(e.getKey(),e.getValue());return result;
    }
    static void validate(Snapshot s)throws IOException{
        if(s.created<=0||s.cars.size()<1||s.cars.size()>20||s.slots<Math.max(3,s.cars.size())||s.slots>20||!id(s.active))throw new IOException("Garage non valido");
        Set<String> seen=new HashSet<String>();
        validateMap(s.global,0);
        for(Vehicle car:s.cars){
            if(!id(car.id)||!seen.add(car.id))throw new IOException("Identificativo veicolo non valido");
            validateMap(car.data,1);validateMap(car.trip,2);
            if(Boolean.TRUE.equals(s.global.get("setup"))&&s.cars.size()>1&&(!(car.data.get("car") instanceof String)||((String)car.data.get("car")).trim().isEmpty()))throw new IOException("Profilo veicolo incompleto");
        }
        if(!seen.contains(s.active))throw new IOException("Veicolo attivo non valido");
    }
    private static void validateMap(Map<String,Object> m,int type)throws IOException{
        if(m.size()>MAX_KEYS)throw new IOException("Troppi dati");
        for(Map.Entry<String,Object> e:m.entrySet())if(!allowed(e.getKey(),e.getValue(),type))throw new IOException("Dato non compatibile");
    }
    private static void string(DataOutputStream out,String s)throws IOException{
        byte[] bytes=s.getBytes("UTF-8");if(bytes.length>MAX_STRING)throw new IOException("Campo troppo grande");out.writeInt(bytes.length);out.write(bytes);
    }
    private static String string(DataInputStream in)throws IOException{
        int n=in.readInt();if(n<0||n>MAX_STRING||n>in.available())throw new IOException("Campo non valido");byte[] b=new byte[n];in.readFully(b);return new String(b,"UTF-8");
    }
    private static void map(DataOutputStream out,Map<String,Object> data)throws IOException{
        out.writeInt(data.size());
        for(Map.Entry<String,Object> e:data.entrySet()){
            string(out,e.getKey());Object v=e.getValue();
            if(v instanceof String){out.writeByte(1);string(out,(String)v);}
            else if(v instanceof Integer){out.writeByte(2);out.writeInt((Integer)v);}
            else if(v instanceof Float){out.writeByte(3);out.writeFloat((Float)v);}
            else if(v instanceof Boolean){out.writeByte(4);out.writeBoolean((Boolean)v);}
            else throw new IOException("Tipo non supportato");
            if(out.size()>MAX_BYTES)throw new IOException("Backup troppo grande");
        }
    }
    private static Map<String,Object> map(DataInputStream in,int type)throws IOException{
        int n=in.readInt();if(n<0||n>MAX_KEYS)throw new IOException("Numero campi non valido");
        Map<String,Object> data=new TreeMap<String,Object>();
        for(int i=0;i<n;i++){
            String k=string(in);Object v;
            switch(in.readUnsignedByte()){
                case 1:v=string(in);break;case 2:v=in.readInt();break;case 3:v=in.readFloat();break;case 4:v=in.readBoolean();break;
                default:throw new IOException("Tipo non valido");
            }
            if(data.containsKey(k)||!allowed(k,v,type))throw new IOException("Dato non valido o duplicato");
            data.put(k,v);
        }return data;
    }
    private static byte[] hash(byte[] data)throws IOException{
        try{return MessageDigest.getInstance("SHA-256").digest(data);}catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
    static byte[] encode(Snapshot s)throws IOException{
        validate(s);ByteArrayOutputStream payload=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(payload);
        out.writeLong(s.created);out.writeInt(s.slots);string(out,s.active);map(out,s.global);out.writeInt(s.cars.size());
        for(Vehicle car:s.cars){string(out,car.id);map(out,car.data);map(out,car.trip);}
        out.flush();byte[] raw=payload.toByteArray();if(raw.length>MAX_BYTES-128)throw new IOException("Backup troppo grande");
        ByteArrayOutputStream all=new ByteArrayOutputStream();DataOutputStream envelope=new DataOutputStream(all);
        envelope.writeUTF(MAGIC);envelope.writeInt(1);envelope.writeInt(raw.length);envelope.write(hash(raw));envelope.write(raw);envelope.flush();return all.toByteArray();
    }
    static Snapshot decode(byte[] all)throws IOException{
        if(all==null||all.length>MAX_BYTES)throw new IOException("File troppo grande");
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(all));
        if(!MAGIC.equals(in.readUTF())||in.readInt()!=1)throw new IOException("Formato backup non supportato");
        int length=in.readInt();if(length<0||length>MAX_BYTES||in.available()!=length+32)throw new IOException("File incompleto");
        byte[] expected=new byte[32],raw=new byte[length];in.readFully(expected);in.readFully(raw);
        if(!MessageDigest.isEqual(expected,hash(raw)))throw new IOException("Integrità backup non valida");
        DataInputStream data=new DataInputStream(new ByteArrayInputStream(raw));Snapshot s=new Snapshot();
        s.created=data.readLong();s.slots=data.readInt();s.active=string(data);s.global=map(data,0);
        int n=data.readInt();if(n<1||n>20)throw new IOException("Numero veicoli non valido");
        for(int i=0;i<n;i++){Vehicle car=new Vehicle();car.id=string(data);car.data=map(data,1);car.trip=map(data,2);s.cars.add(car);}
        if(data.available()!=0)throw new IOException("Dati inattesi");validate(s);return s;
    }
    static byte[] read(InputStream source)throws IOException{
        if(source==null)throw new IOException("File non disponibile");
        try(InputStream in=source;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>MAX_BYTES)throw new IOException("File troppo grande");out.write(buf,0,n);}return out.toByteArray();
        }
    }
}
