package com.mdovideo.rifornimento;
import android.content.Context;
import java.io.*;
import java.util.*;
import java.util.regex.*;
final class TankCatalog {
    static final String CREDIT="vehicle-makes-models / autoevolution.com · ODbL 1.0; dati Lancia da documentazione del costruttore";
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
        String name;int start,end,cc,hp;double capacity;
        String description(){return start+"–"+end+" · "+cc+" cm³ · "+hp+" CV · "+String.format(Locale.ITALY,"%.1f",capacity)+" L";}
    }
    // Factory LPG, not the petrol tank; no automatic estimate for conversions.
    static Candidate manufacturerCandidate(String name,String details,int fuel){
        if(fuel!=2||name==null||!VehicleCatalog.norm(name).equals("lancia ypsilon 1.2l 5mt lpg fwd 69 hp"))return null;
        Spec s=Spec.parse(details);if(s==null||s.cc!=1242||s.start<2012||s.start>2023||(s.hp!=69&&s.hp!=70))return null;
        Candidate c=new Candidate();c.name="Lancia Ypsilon 1.2 69 CV GPL Ecochic (fonte Lancia)";c.start=2012;c.end=2023;c.cc=1242;c.hp=69;c.capacity=30.5;return c;
    }
    static double lookup(Context c,String name,String details,int fuel){
        Candidate m=manufacturerCandidate(name,details,fuel);Spec ms=Spec.parse(details);if(m!=null&&ms.end<=m.end&&!details.matches(".*[-–]\\s*·.*"))return m.capacity;
        if(fuel<0||fuel>1||name==null)return 0;
        Spec s=Spec.parse(details);if(s==null||s.hp<=0||details.matches(".*[-–]\\s*·.*"))return 0;
        try{return lookup(CatalogFiles.open(c,CatalogFiles.TANKS),name,s.start,s.end,s.cc,s.hp,fuel);}catch(Exception e){return 0;}
    }
    static double lookup(InputStream in,String name,int start,int end,int cc,int hp,int fuel)throws IOException{
        double result=0;
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(in,"UTF-8"))){
            String line;String key=canonical(name);
            while((line=reader.readLine())!=null){
                String[] a=line.split("\t",-1);
                if(a.length!=7||!canonical(a[0]).equals(key))continue;
                try{
                    // Auto-fill only if matching rows cover the requested interval and agree.
                    int ys=Integer.parseInt(a[1]),ye=Integer.parseInt(a[2]);
                    if(ys>start||ye<end||Integer.parseInt(a[3])!=cc||Math.abs(Integer.parseInt(a[4])-hp)>1||Integer.parseInt(a[5])!=fuel)continue;
                    double n=Double.parseDouble(a[6]);
                    if(!(n>=10&&n<=250))continue;
                    if(result>0&&Math.abs(result-n)>.01)return 0;result=n;
                }catch(NumberFormatException ignored){}
            }
        }
        return result;
    }
    static List<Candidate> candidates(Context c,String name,String details,int fuel){
        Candidate m=manufacturerCandidate(name,details,fuel);if(m!=null)return Collections.singletonList(m);
        if(fuel<0||fuel>1)return Collections.emptyList();
        try{return candidates(CatalogFiles.open(c,CatalogFiles.TANKS),name,details,fuel);}catch(Exception e){return Collections.emptyList();}
    }
    static List<Candidate> candidates(InputStream in,String name,String details,int fuel)throws IOException{
        List<Candidate> result=new ArrayList<Candidate>();Set<String> seen=new HashSet<String>();
        Spec spec=Spec.parse(details);String query=canonical(name);String[] q=query.split(" +");
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(in,"UTF-8"))){
            if(q.length<2||fuel<0||fuel>1)return result;
            String line;while((line=reader.readLine())!=null){
                String[] a=line.split("\t",-1);if(a.length!=7)continue;
                String key=canonical(a[0]);if(!(key.equals(query)||key.startsWith(query+" ")||query.startsWith(key+" ")||sameFamily(query,key)))continue;
                try{
                    Candidate c=new Candidate();c.name=a[0];c.start=Integer.parseInt(a[1]);c.end=Integer.parseInt(a[2]);c.cc=Integer.parseInt(a[3]);c.hp=Integer.parseInt(a[4]);c.capacity=Double.parseDouble(a[6]);
                    if(Integer.parseInt(a[5])!=fuel||!(c.capacity>=10&&c.capacity<=250))continue;
                    if(spec!=null&&(c.start>spec.end||c.end<spec.start||spec.cc>0&&c.cc!=spec.cc||(spec.hp>0&&Math.abs(c.hp-spec.hp)>2)))continue;
                    if(seen.add(c.name+"|"+c.description()))result.add(c);
                }catch(NumberFormatException ignored){}
            }
        }
        final String exact=query;Collections.sort(result,new Comparator<Candidate>(){public int compare(Candidate a,Candidate b){boolean x=canonical(a.name).equals(exact),y=canonical(b.name).equals(exact);if(x!=y)return x?-1:1;int rank=Integer.compare(candidateScore(exact,b,spec),candidateScore(exact,a,spec));return rank!=0?rank:a.name.compareTo(b.name);}});
        return result.size()>30?new ArrayList<Candidate>(result.subList(0,30)):result;
    }
}
