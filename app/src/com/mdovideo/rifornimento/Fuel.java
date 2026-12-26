package com.mdovideo.rifornimento;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dati e calcoli, senza nulla di Android. Fonte: open data MIMIT (Osservaprezzi carburanti, IODL 2.0).
 * I prezzi sono quelli in vigore alle 8 del giorno prima.
 */
final class Fuel {

    static final String[] NAMES = {"Benzina", "Gasolio", "GPL", "Metano"};
    static final String[] UNITS = {"€/L", "€/L", "€/L", "€/kg"};
    static final int SELF = 0;
    static final int FULL = 1;
    static final int AUTO = 2;

    /** Km su strada stimati = distanza in linea d'aria x questo fattore. */
    static final double ROAD_FACTOR = 1.3;
    static final double ZONE_KM = 15;
    static final double LOAD_KM = 25;
    /** Default maximum estimated driving distance for generic price advice. */
    static final int PRICE_RADIUS_DEFAULT_KM = 5;

    static final String URL_ANAG = "https://www.mimit.gov.it/images/exportCSV/anagrafica_impianti_attivi.csv";
    static final String URL_PREZZI = "https://www.mimit.gov.it/images/exportCSV/prezzo_alle_8.csv";

    private static final long PRICES_MAX_AGE = 6L * 3600 * 1000;
    private static final long REGISTRY_MAX_AGE = 7L * 24 * 3600 * 1000;

    private Fuel() { }

    static final class Station {
        String id;
        String title;
        String address;
        double lat;
        double lng;
        /** Distanza in linea d'aria dalla posizione, in km. */
        double air;
        final double[][] price = new double[4][2];
        final long[][] communicated=new long[4][2];
        final boolean[][] live=new boolean[4][2];
        final boolean[][] stationDate=new boolean[4][2];

        Station() {
            for (int f = 0; f < 4; f++) {
                price[f][0] = Double.NaN;
                price[f][1] = Double.NaN;
            }
        }

        /** Per GPL e metano il self non conta: vale il prezzo più basso. */
        double priceFor(int fuel, int mode) {
            if (fuel >= 2 || mode == AUTO) {
                double a = price[fuel][0];
                double b = price[fuel][1];
                if (Double.isNaN(a)) return b;
                if (Double.isNaN(b)) return a;
                return Math.min(a, b);
            }
            return price[fuel][mode];
        }
    }

    static final class Dataset {
        final List<Station> stations = new ArrayList<Station>();
        String date = "";
        boolean offline;
        long priceStamp, registryStamp, liveStamp;
        int livePrices;
    }

    static final class Option {
        Station s;
        double price;
        double km;
        double total;
        int mode;
    }

    // ---------- Caricamento ----------

    static long priceStamp(File dir){return new File(dir,"prezzi.csv").lastModified();}
    static long registryStamp(File dir){return new File(dir,"anagrafica.csv").lastModified();}
    static boolean hasCache(File dir){return priceStamp(dir)>0&&registryStamp(dir)>0;}
    static boolean cacheDue(File dir,long now){
        long p=priceStamp(dir),a=registryStamp(dir);
        return p<=0||a<=0||p>now||a>now||now-p>=PRICES_MAX_AGE||now-a>=REGISTRY_MAX_AGE;
    }

    static synchronized boolean refreshCache(File dir,boolean force) throws IOException {
        File anag=new File(dir,"anagrafica.csv"),prezzi=new File(dir,"prezzi.csv");
        boolean ok=true;
        try{refresh(anag,URL_ANAG,REGISTRY_MAX_AGE,false);}
        catch(IOException e){if(!anag.isFile())throw e;ok=false;}
        try{refresh(prezzi,URL_PREZZI,PRICES_MAX_AGE,force);}
        catch(IOException e){if(!prezzi.isFile())throw e;ok=false;}
        return ok;
    }

    static Dataset loadCached(File dir,double lat,double lng) throws IOException {
        long p=priceStamp(dir),a=registryStamp(dir);
        if(p<=0||a<=0)throw new IOException("Prezzi non ancora scaricati");
        Dataset d=parse(new File(dir,"anagrafica.csv"),new File(dir,"prezzi.csv"),lat,lng);
        d.priceStamp=p;d.registryStamp=a;d.offline=cacheDue(dir,System.currentTimeMillis());
        return d;
    }

    static Dataset load(File dir,double lat,double lng,boolean force) throws IOException {
        boolean ok=refreshCache(dir,force);
        Dataset d=loadCached(dir,lat,lng);d.offline=d.offline||!ok;return d;
    }

    private static void refresh(File f, String url, long maxAge, boolean force) throws IOException {
        long age=System.currentTimeMillis()-f.lastModified();if(!force&&f.exists()&&age>=0&&age<maxAge)return;
        File tmp = new File(f.getPath() + ".tmp");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(15000);
            c.setReadTimeout(60000);
            c.setRequestProperty("User-Agent", "Rifornimento/1.69");
            c.setUseCaches(false);c.setRequestProperty("Cache-Control","no-cache");c.setRequestProperty("Pragma","no-cache");
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("Server MIMIT: errore " + code);
            try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(tmp)){
                byte[] buf = new byte[65536];
                int n;long bytes=0;
                while ((n = in.read(buf)) != -1) {
                    if(Thread.currentThread().isInterrupted())throw new IOException("Download sospeso");
                    bytes+=n;if(bytes>64L*1024*1024)throw new IOException("Dati MIMIT troppo grandi");out.write(buf,0,n);
                }
            }
        } catch(IOException e){tmp.delete();throw e;} finally {
            c.disconnect();
        }
        if (tmp.length() < 1000 || looksLikeHtml(tmp)) {
            tmp.delete();
            throw new IOException("Risposta non valida dal server MIMIT");
        }
        // Non eliminare la cache precedente prima della sostituzione.
        if (!tmp.renameTo(f)) {tmp.delete();throw new IOException("Impossibile salvare i dati");}
    }

    private static boolean looksLikeHtml(File f) throws IOException {
        InputStream in = new FileInputStream(f);
        try {
            byte[] b = new byte[64];
            int n = in.read(b);
            for (int i = 0; i < n; i++) {
                if (b[i] == '<') return true;
                if (b[i] > ' ' && b[i] != (byte) 0xEF && b[i] != (byte) 0xBB && b[i] != (byte) 0xBF) return false;
            }
            return false;
        } finally {
            in.close();
        }
    }

    // ---------- Lettura dei CSV ----------

    private static final class Csv {
        final BufferedReader reader;
        char delim = '|';
        String[] header;
        String firstLine = "";

        Csv(File f) throws IOException {
            reader = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"), 65536);
            String line = reader.readLine();
            while (line != null && line.trim().length() == 0) line = reader.readLine();
            if (line != null && line.length() > 0 && line.charAt(0) == '\uFEFF') line = line.substring(1);
            if (line != null && line.toLowerCase(Locale.ITALY).startsWith("estrazione")) {
                firstLine = line;
                line = reader.readLine();
            }
            if (line == null) throw new IOException("File vuoto");
            delim = line.indexOf('|') >= 0 ? '|' : line.indexOf(';') >= 0 ? ';' : ',';
            header = split(line, delim);
            for (int i = 0; i < header.length; i++) header[i] = header[i].trim().toLowerCase(Locale.ITALY);
        }

        int col(String key) throws IOException {
            for (int i = 0; i < header.length; i++) if (header[i].equals(key)) return i;
            for (int i = 0; i < header.length; i++) if (header[i].contains(key)) return i;
            throw new IOException("Colonna mancante: " + key);
        }

        String next() throws IOException {
            return reader.readLine();
        }

        void close() {
            try {
                reader.close();
            } catch (IOException ignored) {
            }
        }
    }

    static String[] split(String line, char d) {
        List<String> out = new ArrayList<String>();
        int start = 0;
        for (int i = 0; i <= line.length(); i++) {
            if (i == line.length() || line.charAt(i) == d) {
                out.add(line.substring(start, i));
                start = i + 1;
            }
        }
        return out.toArray(new String[out.size()]);
    }

    interface StationFilter {boolean accept(double lat,double lng);}
    static Dataset parse(File anag,File prezzi,final double lat,final double lng)throws IOException{
        return parseFiltered(anag,prezzi,lat,lng,new StationFilter(){public boolean accept(double la,double lo){
            return Math.abs(la-lat)<=.3&&Math.abs(lo-lng)<=.45&&haversine(lat,lng,la,lo)<=LOAD_KM;
        }});
    }
    static Dataset parseFiltered(File anag, File prezzi, double lat, double lng,StationFilter filter) throws IOException {
        Dataset d = new Dataset();
        Map<String, Station> byId = new HashMap<String, Station>();

        Csv a = new Csv(anag);
        try {
            int cId = a.col("idimpianto");
            int cBrand = a.col("bandiera");
            int cName = a.col("nome impianto");
            int cAddr = a.col("indirizzo");
            int cTown = a.col("comune");
            int cLat = a.col("latitudine");
            int cLng = a.col("longitudine");
            int max = Math.max(Math.max(cId, cBrand), Math.max(Math.max(cName, cAddr), Math.max(cTown, Math.max(cLat, cLng))));
            String line;
            while ((line = a.next()) != null) {
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Lettura annullata");
                String[] f = split(line, a.delim);
                if (f.length <= max) continue;
                double la = num(f[cLat]);
                double lo = num(f[cLng]);
                if (Double.isNaN(la) || Double.isNaN(lo)) continue;
                if (la < 35 || la > 48 || lo < 6 || lo > 19) continue;
                if(!filter.accept(la,lo))continue;
                double km = haversine(lat, lng, la, lo);
                Station s = new Station();
                s.id = f[cId].trim();
                String brand = tidy(f[cBrand]);
                String name = tidy(f[cName]);
                boolean noBrand = brand.length() == 0 || brand.toLowerCase(Locale.ITALY).startsWith("pompe bianche");
                s.title = noBrand ? (name.length() > 0 ? name : "Distributore") : brand;
                String addr = tidy(f[cAddr]);
                String town = tidy(f[cTown]);
                s.address = addr.length() > 0 && town.length() > 0 ? addr + ", " + town : addr + town;
                s.lat = la;
                s.lng = lo;
                s.air = km;
                byId.put(s.id, s);
            }
        } finally {
            a.close();
        }

        Csv p = new Csv(prezzi);
        try {
            d.date = niceDate(p.firstLine);
            int cId = p.col("idimpianto");
            int cDesc = p.col("desccarburante");
            int cPrice = p.col("prezzo");
            int cSelf = p.col("isself");
            int cDate=-1;try{cDate=p.col("dtcomu");}catch(IOException ignored){}
            int max = Math.max(Math.max(cId, cDesc), Math.max(cPrice, cSelf));
            String line;
            while ((line = p.next()) != null) {
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Lettura annullata");
                String[] f = split(line, p.delim);
                if (f.length <= max) continue;
                Station s = byId.get(f[cId].trim());
                if (s == null) continue;
                int fuel = fuelIndex(f[cDesc]);
                if (fuel < 0) continue;
                double price = num(f[cPrice]);
                if (Double.isNaN(price) || price < 0.3 || price > 5) continue;
                String self = f[cSelf].trim();
                int mode = self.equals("1") || self.equalsIgnoreCase("true") ? SELF : FULL;
                double old = s.price[fuel][mode];
                long stamp=cDate>=0&&cDate<f.length?communicationTime(f[cDate]):0;
                if(Double.isNaN(old)||stamp>s.communicated[fuel][mode]||(stamp==s.communicated[fuel][mode]&&price<old)){s.price[fuel][mode]=price;s.communicated[fuel][mode]=stamp;}
            }
        } finally {
            p.close();
        }

        for (Station s : byId.values()) {
            boolean any = false;
            for (int f = 0; f < 4; f++) {
                if (!Double.isNaN(s.price[f][0]) || !Double.isNaN(s.price[f][1])) any = true;
            }
            if (any) d.stations.add(s);
        }
        return d;
    }

    private static int fuelIndex(String desc) {
        String s = desc.trim().toLowerCase(Locale.ITALY);
        if (s.equals("benzina")) return 0;
        if (s.equals("gasolio")) return 1;
        if (s.equals("gpl")) return 2;
        if (s.equals("metano")) return 3;
        return -1;
    }

    private static double num(String s) {
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    static long communicationTime(String value){
        if(value==null)return 0;
        String s=value.trim();
        if(s.isEmpty())return 0;
        try{return java.time.Instant.parse(s).toEpochMilli();}catch(Exception ignored){}
        try{return java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli();}catch(Exception ignored){}
        java.time.ZoneId zone=java.time.ZoneId.of("Europe/Rome");
        for(String pattern:new String[]{"dd/MM/uuuu HH:mm:ss","dd/MM/uuuu HH:mm","uuuu-MM-dd HH:mm:ss","uuuu-MM-dd'T'HH:mm:ss","uuuu-MM-dd'T'HH:mm:ss.SSS"}){
            try{return java.time.LocalDateTime.parse(s,java.time.format.DateTimeFormatter.ofPattern(pattern,Locale.ITALY).withResolverStyle(java.time.format.ResolverStyle.STRICT)).atZone(zone).toInstant().toEpochMilli();}catch(Exception ignored){}
        }
        try{return java.time.LocalDate.parse(s).atStartOfDay(zone).toInstant().toEpochMilli();}catch(Exception ignored){}
        return 0;
    }
    static boolean mergeLivePrice(Station s,int fuel,int mode,double price,long stamp,boolean stationDate){
        if(fuel<0||fuel>=4||mode<0||mode>=2||!(price>=.3&&price<=5)||stamp<=0)return false;
        long old=s.communicated[fuel][mode];
        if(old>stamp||(!Double.isNaN(s.price[fuel][mode])&&old==stamp&&stationDate&&!s.stationDate[fuel][mode]))return false;
        s.price[fuel][mode]=price;s.communicated[fuel][mode]=stamp;s.live[fuel][mode]=true;s.stationDate[fuel][mode]=stationDate;
        return true;
    }
    static int priceMode(Station s,int fuel,int mode){
        if(fuel<2&&mode!=AUTO&&mode>=0)return mode;
        return Double.isNaN(s.price[fuel][SELF])||(!Double.isNaN(s.price[fuel][FULL])&&s.price[fuel][FULL]<s.price[fuel][SELF])?FULL:SELF;
    }
    private static String niceDate(String firstLine) {
        Matcher m = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})").matcher(firstLine);
        if (m.find()) return m.group(3) + "/" + m.group(2);
        return "";
    }

    static double haversine(double la1, double lo1, double la2, double lo2) {
        double r = 6371.0;
        double dLa = Math.toRadians(la2 - la1);
        double dLo = Math.toRadians(lo2 - lo1);
        double h = Math.sin(dLa / 2) * Math.sin(dLa / 2)
                + Math.cos(Math.toRadians(la1)) * Math.cos(Math.toRadians(la2)) * Math.sin(dLo / 2) * Math.sin(dLo / 2);
        return 2 * r * Math.asin(Math.min(1, Math.sqrt(h)));
    }

    /** I nomi sono quasi sempre TUTTI MAIUSCOLI: li porto a Iniziali Maiuscole. */
    static String tidy(String raw) {
        String s = raw.trim();
        if (s.length() == 0) return s;
        for (int i = 0; i < s.length(); i++) if (Character.isLowerCase(s.charAt(i))) return s;
        StringBuilder b = new StringBuilder();
        boolean start = true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(start ? Character.toUpperCase(c) : Character.toLowerCase(c));
            start = c == ' ' || c == '-' || c == '.' || c == '\'' || c == '/';
        }
        return b.toString();
    }

    // ---------- Calcoli ----------

    /** Media e minimo nella zona (ZONE_KM): {media, minimo, quanti}. */
    static double[] zoneStats(Dataset d, int fuel, int mode) {
        double sum = 0;
        double min = Double.MAX_VALUE;
        int n = 0;
        for (Station s : d.stations) {
            if (s.air > ZONE_KM) continue;
            double p = s.priceFor(fuel, mode);
            if (Double.isNaN(p)) continue;
            sum += p;
            n++;
            if (p < min) min = p;
        }
        return n == 0 ? new double[]{0, 0, 0} : new double[]{sum / n, min, n};
    }

    static int stationsInZone(Dataset d) {
        int n = 0;
        for (Station s : d.stations) if (s.air <= ZONE_KM) n++;
        return n;
    }

    /**
     * Costo per fare il pieno da ogni distributore: litri x prezzo + carburante per andare e tornare.
     * Ordinato dal più vicino.
     */
    static List<Option> options(Dataset d, int fuel, int mode, double litres, double consumption) {
        List<Option> list = new ArrayList<Option>();
        for (Station s : d.stations) {
            if(s.air>LOAD_KM)continue;
            double p = s.priceFor(fuel, mode);
            if (Double.isNaN(p)) continue;
            Option o = new Option();
            o.s = s;
            o.price = p;
            o.mode = fuel>=2 ? -1 : mode==AUTO ? (Double.isNaN(s.price[fuel][SELF]) || (!Double.isNaN(s.price[fuel][FULL]) && s.price[fuel][FULL]<s.price[fuel][SELF]) ? FULL : SELF) : mode;
            o.km = s.air * ROAD_FACTOR;
            o.total = litres * p + 2 * o.km * consumption / 100.0 * p;
            list.add(o);
        }
        Collections.sort(list, new Comparator<Option>() {
            public int compare(Option a, Option b) {
                return Double.compare(a.km, b.km);
            }
        });
        return list;
    }

    /** Browsing prices never requires free tank capacity or a known vehicle consumption. */
    static boolean priceOnlyRequired(double quantity,double consumption){
        return !(quantity>.001)||!(consumption>0);
    }
    /** Sorted by unit price, then distance. Total cost isn't applicable to a generic search. */
    static List<Option> priceOptions(Dataset d,int fuel,int mode){
        List<Option> result=options(d,fuel,mode,0,0);
        result.removeIf(o->!Double.isFinite(o.price)||o.price<=0||!Double.isFinite(o.km)||o.km<0);
        for(Option o:result)o.total=Double.NaN;
        result.sort((a,b)->{
            int price=Double.compare(a.price,b.price);
            return price!=0?price:Double.compare(a.km,b.km);
        });
        return result;
    }

    /** Filter the price-sorted results by the same estimated distance the UI displays. Zero means all loaded. */
    static List<Option> priceOptionsWithin(List<Option> all,int radiusKm){
        List<Option> nearby=new ArrayList<>();
        for(Option o:all)if(radiusKm<=0||o.km<=radiusKm+1e-8)nearby.add(o);
        return nearby;
    }
    static Option nearestPrice(List<Option> all){
        Option nearest=null;
        for(Option o:all)if(nearest==null||o.km<nearest.km-1e-9||(Math.abs(o.km-nearest.km)<=1e-9&&o.price<nearest.price))nearest=o;
        return nearest;
    }
    /** If the radius is empty, prefer the nearest available priced station, not the distant cheapest. */
    static Option priceSuggestion(List<Option> all,int radiusKm){
        List<Option> local=priceOptionsWithin(all,radiusKm);
        return local.isEmpty()?nearestPrice(all):local.get(0);
    }

    // Local round trip: selected fuel first, secondary fuel only if needed. Purchase occurs at the station.
    // Unknown range contributes zero; never recommend a station whose estimated legs cannot be covered.
    static List<Option> bifuelOptions(Dataset d,int fuel,int mode,double qty,double cons,int primaryRange,int otherRange,double otherCons,double otherPrice){
        List<Option> out=new ArrayList<Option>();
        if(!(cons>0)||!(qty>0))return out;
        for(Option o:options(d,fuel,mode,qty,cons)){
            double primary=Math.max(0,primaryRange),other=Math.max(0,otherRange),km=o.km;
            double first=Math.min(km,primary),secondary=km-first;
            if(secondary>other+1e-8)continue;
            primary-=first;other-=secondary;primary+=qty*100/cons;
            double second=Math.min(km,primary),remaining=km-second;
            if(remaining>other+1e-8)continue;
            double secondaryKm=secondary+remaining;
            if(secondaryKm>1e-8&&(!(otherCons>0)||!Double.isFinite(otherPrice)||otherPrice<=0))continue;
            o.total=qty*o.price+(first+second)*cons/100*o.price+(secondaryKm>1e-8?secondaryKm*otherCons/100*otherPrice:0);
            out.add(o);
        }
        return out;
    }
    /** Prezzo di riferimento indipendente dal filtro Self/Servito. */
    static double referencePrice(Dataset d,int fuel){
        double[] a=zoneStats(d,fuel,SELF);
        if(a[2]>0)return a[0];
        a=zoneStats(d,fuel,FULL);
        if(a[2]>0)return a[0];
        double sum=0;int count=0;
        for(Station s:d.stations)if(s.air<=LOAD_KM){
            double p=s.priceFor(fuel,AUTO);if(!Double.isNaN(p)){sum+=p;count++;}
        }
        return count>0?sum/count:1.8;
    }

    static Option cheapest(List<Option> list){
        Option best=null;
        for(Option o:list)if(best==null||o.total<best.total-1e-9||(Math.abs(o.total-best.total)<1e-9&&o.km<best.km))best=o;
        return best;
    }

    static int rangeKm(double capacity,int level,double consumption){
        if(!(capacity>0)||level<0||level>100||!(consumption>0))return -1;
        return (int)Math.floor(capacity*level/consumption+1e-8);
    }
    static double maxPumpBudget(double capacity,int level,double price){
        if(!(capacity>0)||level<0||level>100||!(price>0))return -1;
        return spaceRemaining(capacity,level)*price;
    }
    static double spaceRemaining(double capacity,int percent){
        return capacity>0&&percent>=0&&percent<=100?capacity*(100-percent)/100.0:0;
    }
    static double comparisonQuantity(double budget,double reference,double capacity,int percent,boolean full){
        if(reference<=0||budget<=0)return 0;
        double q=budget/reference;
        if(capacity<=0)return q;
        double limit=percent>=0?spaceRemaining(capacity,percent):capacity;
        return full&&percent>=0?limit:Math.min(q,limit);
    }
    static double dynamicThreshold(double budget){
        return Math.round(Math.max(0,budget)*1.0)/100.0;
    }

    static final double DEFAULT_DETOUR_WEIGHT=.20;
    static double detourPenalty(Option option,Option nearest,double weight){
        return weight*Math.max(0,2*(option.km-nearest.km));
    }
    static double recommendationScore(Option option,Option nearest,double weight){
        return nearest.total-option.total-detourPenalty(option,nearest,weight);
    }
    static Option recommended(List<Option> list,double minimumSaving){
        return recommended(list,minimumSaving,DEFAULT_DETOUR_WEIGHT);
    }
    static Option recommended(List<Option> list,double minimumSaving,double weight){
        if(list.isEmpty())return null;
        Option nearest=list.get(0),best=nearest;
        double scoreBest=0;
        for(Option o:list){
            double saving=nearest.total-o.total;
            double score=recommendationScore(o,nearest,weight);
            if(saving>=Math.max(.005,minimumSaving)&&(score>scoreBest+1e-9||(Math.abs(score-scoreBest)<=1e-9&&score>0&&o.km<best.km))){scoreBest=score;best=o;}
        }
        return best;
    }

    static String modeName(int mode){return mode==SELF?"Self":mode==FULL?"Servito":"Automatico";}

    private static final String[] SHORT = {"Benzina", "Gasolio", "GPL", "Metano"};

    /** Tutti i prezzi del distributore su una riga, per la modalità scelta. */
    static String pricesLine(Station s, int mode) {
        StringBuilder b = new StringBuilder();
        for (int f = 0; f < 4; f++) {
            double p = s.priceFor(f, mode);
            if (Double.isNaN(p)) continue;
            if (b.length() > 0) b.append("  ·  ");
            b.append(SHORT[f]).append(' ').append(p3(p));
        }
        return b.length() == 0 ? "Nessun prezzo" : b.toString();
    }

    // ---------- Formati ----------

    static String p3(double v) {
        return String.format(Locale.ITALY, "%.3f", v);
    }

    static String e2(double v) {
        return String.format(Locale.ITALY, "%.2f", v);
    }

    static String n1(double v) {
        return String.format(Locale.ITALY, "%.1f", v);
    }
}
