package com.mdovideo.rifornimento;
import android.content.Context;
import java.io.*;
import java.util.*;
import java.util.regex.*;
final class TankCatalog {
    static final String CREDIT="vehicle-makes-models / autoevolution.com · ODbL 1.0; schede ufficiali Lancia, Fiat, Dacia e Toyota (fonti in TANK-DATA.md)";
    static String canonical(String name){
        String s=VehicleCatalog.norm(name==null?"":name).replaceAll("\\s+"," ");
        return s.replaceFirst("^vw ","volkswagen ").replaceFirst("^mercedes(?: benz)? ","mercedes benz ").replaceFirst("^alfa romeo ","alfaromeo ").replaceFirst("^land rover ","landrover ").replaceFirst("^ssang yong ","ssangyong ").replaceFirst("^skoda auto ","skoda ");
    }
    static boolean sameFamily(String a,String b){
        String[] x=a.split(" "),y=b.split(" ");
        return x.length>=2&&y.length>=2&&x[0].equals(y[0])&&x[1].equals(y[1]);
    }
    static int candidateScore(String query,Candidate c,Spec spec){
        Set<String> words=new HashSet<String>(Arrays.asList(query.split(" ")));int score=0;
        for(String word:canonical(c.name).split(" "))if(words.contains(word))score+=2;
        if(spec!=null){if(c.cc==spec.cc)score+=8;if(c.hp==spec.hp)score+=6;if(c.start<=spec.start&&c.end>=spec.end)score+=8;}
        return score;
    }
    static final class Spec{
        int cc,start,end,hp;
        static Spec parse(String details){
            Matcher m=Pattern.compile("^(\\d+)\\s*/\\s*((?:19|20)\\d{2})(?:\\s*[-–]\\s*((?:19|20)\\d{2})?)?(?:\\s*·\\s*(\\d+|—)\\s*CV)?\\s*$").matcher(details==null?"":details.trim());
            if(!m.matches())return null;
            try{Spec s=new Spec();s.cc=Integer.parseInt(m.group(1));s.start=Integer.parseInt(m.group(2));s.end=m.group(3)==null?s.start:Integer.parseInt(m.group(3));s.hp=m.group(4)==null||"—".equals(m.group(4))?0:Integer.parseInt(m.group(4));return s;}catch(Exception e){return null;}
        }
    }
    static final class Candidate{
        String name,source="";int start,end,cc,hp,fuel;double capacity;
        String description(){return start+"–"+end+" · "+cc+" cm³ · "+hp+" CV · "+String.format(Locale.ITALY,"%.1f",capacity)+(fuel==3?" kg":" L")+(source.isEmpty()?"":" · "+source);}
    }
    // Curated factory bifuel facts. Do not equate LPG gross volume or CNG water volume with usable fuel.
    static boolean bifuelName(String name){
        String n=canonical(name);return n.matches(".*\\b(?:gpl|lpg|cng|metano|natural power|easypower|ecochic|eco g|bifuel|bi fuel)\\b.*");
    }
    static boolean quboNaturalPower(String name,String details){
        Spec s=Spec.parse(details);
        return s!=null&&canonical(name).equals("fiat qubo 1.4l natural power 5mt fwd 70 hp")&&(s.cc==1368||s.cc==1360)&&(s.hp==70||s.hp==77)&&s.start>=2008&&s.end<=2019;
    }
    // Normalize only equivalent spelling/units and redundant power suffix.
    // Keep engine, body, transmission, drivetrain and fuel qualifiers intact.
    static String variantKey(String name){
        return canonical(name).replaceAll("\\b(\\d[.,]\\d+)l\\b","$1")
            .replaceAll("\\be cvt\\b","ecvt")
            .replaceAll("\\btwin air\\b","twinair")
            .replaceAll("\\blpg\\b","gpl").replaceAll("\\bcng\\b","metano")
            .replaceFirst("\\s+\\d{2,4}\\s*(?:hp|cv|ps)\\s*$","").trim();
    }
    static boolean yarisHybrid(String name,String details){
        Spec s=Spec.parse(details);
        String n=variantKey(name);
        return s!=null&&s.cc==1490&&s.start>=2020&&s.end<=2023&&
            (Math.abs(s.hp-91)<=1||Math.abs(s.hp-116)<=1)&&
            n.matches("toyota yaris 1\\.5(?: (?:hybrid|ibrida|vvt i|vvt ie|ecvt|fwd))*")&&
            n.matches(".*\\b(?:hybrid|ibrida|ecvt)\\b.*");
    }
    static Candidate manufacturerCandidate(String name,String details,int fuel){
        return manufacturerCandidate(name,details,fuel,false);
    }
    static Candidate manufacturerSuggestion(String name,String details,int fuel){return manufacturerCandidate(name,details,fuel,true);}
    private static boolean validCapacity(double n,int fuel){return fuel>=0&&fuel<=3&&n>=(fuel==3?1:fuel==2?5:10)&&n<=(fuel==3?100:250);}
    private static Candidate manufacturerCandidate(String name,String details,int fuel,boolean suggestion){
        String n=canonical(name);Spec s=Spec.parse(details);
        if(s==null)return null;
        int from=0,to=0,cc=0,hp=0;double cap=0;String label="",source="";
        // Explicit factory equipment for automatic use; generic 1.2 Ypsilon can only be suggested.
        if(yarisHybrid(name,details)&&fuel==0){
            from=2020;to=2023;cc=1490;hp=s.hp;cap=36;
            label="Toyota Yaris 1.5 Hybrid XP210";source="Toyota · scheda tecnica Yaris 2020 / gamma 2023";
        }else if(quboNaturalPower(name,details)){
            from=2008;to=2019;cc=1368;hp=s.hp;cap=fuel==0?45:fuel==3?13:0;
            label="Fiat Qubo 1.4 Natural Power 77/70 CV";source="Fiat · scheda tecnica 2009 / libretto 2017 (metano circa 13 kg)";
        }else if(n.startsWith("lancia ypsilon ")&&s.cc==1242&&n.matches(".*\\b1\\.2l?\\b.*")&&(n.matches(".*\\b(?:lpg|gpl|ecochic)\\b.*")||suggestion&&fuel==0&&!bifuelName(n))){
            from=2012;to=2023;cc=1242;hp=69;cap=fuel==0?40:fuel==2?30.5:0;
            label="Lancia Ypsilon 1.2 69 CV Ecochic GPL";source="Lancia · scheda tecnica 2012 / libretto 2023";
        }else if(n.startsWith("fiat panda ")&&s.cc==1242&&n.matches(".*\\b1\\.2l?\\b.*")&&n.matches(".*\\b(?:lpg|gpl|easypower)\\b.*")){
            from=2012;to=2012;cc=1242;hp=69;cap=fuel==0?37:fuel==2?30.5:0;
            label="Fiat Panda 1.2 69 CV EasyPower";source="Fiat · scheda tecnica 2012";
        }else if(n.startsWith("fiat panda ")&&s.cc==875&&n.matches(".*\\b(?:cng|metano|natural power)\\b.*")){
            from=2012;to=2012;cc=875;hp=80;cap=fuel==0?35:fuel==3?12:0;
            label="Fiat Panda 0.9 TwinAir 80 CV Natural Power";source="Fiat · scheda tecnica 2012";
        }
        else if(fuel==2&&(n.startsWith("dacia sandero ")||n.startsWith("dacia jogger "))&&n.matches(".*\\beco g\\b.*")&&s.cc>=1190&&s.cc<=1205&&s.hp>=119&&s.hp<=121){
            from=2026;to=2026;cc=s.cc;hp=120;cap=n.startsWith("dacia sandero ")?49.6:48.8;
            label=n.startsWith("dacia sandero ")?"Dacia Sandero / Stepway Eco-G 120":"Dacia Jogger Eco-G 120";source="Dacia · gamma 2026";
        }
        if(!(cap>0)||s.start<from||s.end>to||s.hp>0&&Math.abs(s.hp-hp)>1||!suggestion&&s.hp<=0)return null;
        Candidate c=new Candidate();c.name=label;c.start=from;c.end=to;c.cc=cc;c.hp=hp;c.capacity=cap;c.fuel=fuel;c.source=source;return c;
    }
    static double officialCapacity(String name,String details,int fuel){
        Candidate m=manufacturerCandidate(name,details,fuel);if(m==null)return 0;
        // The catalog's open-ended year is a variant generation, not a confirmed build year.
        // Narrow exception: the explicitly identified 2021 Ypsilon variant, documented to MY23.
        boolean open=details.matches(".*[-–]\\s*·.*");
        Spec spec=Spec.parse(details);
        if(open&&!(canonical(name).equals("lancia ypsilon 1.2l 5mt lpg fwd 69 hp")&&spec.start==2021))return 0;
        return m.capacity;
    }
    static double lookup(Context c,String name,String details,int fuel){
        double official=officialCapacity(name,details,fuel);if(official>0)return official;
        if(fuel<0||fuel>3||name==null)return 0;
        Spec s=Spec.parse(details);if(s==null||s.hp<=0||details.matches(".*[-–]\\s*·.*"))return 0;
        try{return lookup(CatalogFiles.open(c,CatalogFiles.TANKS),name,s.start,s.end,s.cc,s.hp,fuel);}catch(Exception e){return 0;}
    }
    static double lookup(InputStream in,String name,int start,int end,int cc,int hp,int fuel)throws IOException{
        double result=0;
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(in,"UTF-8"))){
            String line;String key=variantKey(name);
            while((line=reader.readLine())!=null){
                String[] a=line.split("\t",-1);
                if(a.length!=7||!variantKey(a[0]).equals(key))continue;
                try{
                    // Auto-fill only if matching rows cover the requested interval and agree.
                    int ys=Integer.parseInt(a[1]),ye=Integer.parseInt(a[2]);
                    if(ys>start||ye<end||Integer.parseInt(a[3])!=cc||Math.abs(Integer.parseInt(a[4])-hp)>1||Integer.parseInt(a[5])!=fuel)continue;
                    double n=Double.parseDouble(a[6]);
                    if(!validCapacity(n,fuel))continue;
                    if(result>0&&Math.abs(result-n)>.01)return 0;result=n;
                }catch(NumberFormatException ignored){}
            }
        }
        return result;
    }
    static List<Candidate> candidates(Context c,String name,String details,int fuel){
        Candidate m=manufacturerCandidate(name,details,fuel,true);
        if(fuel<0||fuel>3)return Collections.emptyList();
        List<Candidate> list=new ArrayList<Candidate>();if(m!=null)list.add(m);
        try{list.addAll(candidates(CatalogFiles.open(c,CatalogFiles.TANKS),name,details,fuel));}catch(Exception ignored){}return list;
    }
    static List<Candidate> candidates(InputStream in,String name,String details,int fuel)throws IOException{
        List<Candidate> result=new ArrayList<Candidate>();Set<String> seen=new HashSet<String>();
        Spec spec=Spec.parse(details);String query=canonical(name);String[] q=query.split(" +");
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(in,"UTF-8"))){
            if(q.length<2||fuel<0||fuel>3)return result;
            String line;while((line=reader.readLine())!=null){
                String[] a=line.split("\t",-1);if(a.length!=7)continue;
                String key=canonical(a[0]);if(fuel==0&&bifuelName(name)&&!key.equals(query))continue;if(!(key.equals(query)||key.startsWith(query+" ")||query.startsWith(key+" ")||sameFamily(query,key)))continue;
                try{
                    Candidate c=new Candidate();c.name=a[0];c.start=Integer.parseInt(a[1]);c.end=Integer.parseInt(a[2]);c.cc=Integer.parseInt(a[3]);c.hp=Integer.parseInt(a[4]);c.capacity=Double.parseDouble(a[6]);c.fuel=fuel;
                    if(Integer.parseInt(a[5])!=fuel||!validCapacity(c.capacity,fuel))continue;
                    if(spec!=null&&(c.start>spec.end||c.end<spec.start||spec.cc>0&&c.cc!=spec.cc||(spec.hp>0&&Math.abs(c.hp-spec.hp)>2)))continue;
                    if(seen.add(c.name+"|"+c.description()))result.add(c);
                }catch(NumberFormatException ignored){}
            }
        }
        final String exact=query;Collections.sort(result,new Comparator<Candidate>(){public int compare(Candidate a,Candidate b){boolean x=canonical(a.name).equals(exact),y=canonical(b.name).equals(exact);if(x!=y)return x?-1:1;int rank=Integer.compare(candidateScore(exact,b,spec),candidateScore(exact,a,spec));return rank!=0?rank:a.name.compareTo(b.name);}});
        return result.size()>30?new ArrayList<Candidate>(result.subList(0,30)):result;
    }
}
