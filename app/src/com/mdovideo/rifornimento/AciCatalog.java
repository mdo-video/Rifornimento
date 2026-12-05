package com.mdovideo.rifornimento;
import android.content.Context;
import java.io.*;
import java.util.*;
import java.text.Normalizer;
final class AciCatalog {
    static final int YEAR=2026;
    static final class Entry{String name;double rate;int score;boolean exact;public String toString(){return name;}}
    static String norm(String x){return Normalizer.normalize(x==null?"":x,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT).replace(',','.').replaceAll("[^a-z0-9.]+"," ").trim().replaceAll(" +"," ");}
    private static String compact(String s){return norm(s).replace(" ","");}
    private static String brand(String s){return s.equals("mercedes")?"mercedesbenz":s.equals("vw")?"volkswagen":s;}
    static List<Entry> match(Context c){
        try{return match(CatalogFiles.open(c,CatalogFiles.ACI),Prefs.carModel(c),Prefs.carDetails(c),Prefs.factoryFuel(c));}catch(Exception e){return new ArrayList<Entry>();}
    }
    static List<Entry> match(InputStream input,String model,String details,int fuel)throws IOException{
        List<Entry> found=new ArrayList<Entry>();Set<String> seen=new HashSet<String>();
        String query=norm(model),info=norm(model+" "+details);String[] q=makeForm(query).split(" ");
        if(q.length<2){input.close();return found;}
        Set<String> tokens=new HashSet<String>(Arrays.asList(info.split(" ")));
        try(BufferedReader br=new BufferedReader(new InputStreamReader(input,"UTF-8"))){
            String line;while((line=br.readLine())!=null){
                String[] row=line.split("\t",-1);if(row.length!=3)continue;
                int f;double rate;try{f=Integer.parseInt(row[0]);rate=Double.parseDouble(row[2]);}catch(Exception e){continue;}
                if(f!=fuel||!(rate>0&&rate<20))continue;
                String name=norm(row[1]);Set<String> words=new HashSet<String>(Arrays.asList(name.split(" ")));
                String normalizedName=makeForm(name);String[] parts=normalizedName.split(" ");
                if(parts.length<2||!parts[0].equals(q[0])||!familyMatches(q,parts))continue;
                if(fuel<3){int wanted=power(info),actual=power(name);if(wanted>0&&actual>0&&Math.abs(wanted-actual)>3)continue;}
                int score=0;for(String word:words)if(tokens.contains(word))score+=word.matches("[0-9]+(\\.[0-9]+)?")?4:2;
                for(String word:words)if(word.matches("[0-9]+(cv|hp)")){String hp=word.replaceAll("(cv|hp)$","");if(tokens.contains(hp+"cv")||tokens.contains(hp+"hp")||info.contains(hp+" cv")||info.contains(hp+" hp"))score+=5;}
                for(String word:words)if(word.matches("[0-9]+\\.[0-9]+")&&info.contains(word+"l"))score+=5;
                score+=technicalScore(info,name);
                boolean exact=name.equals(query)||verifiedAlias(query,info,name,fuel);
                if(seen.add(name+"|"+rate)){Entry e=new Entry();e.name=row[1];e.rate=rate;e.score=score;e.exact=exact;found.add(e);}
            }
        }
        Collections.sort(found,new Comparator<Entry>(){public int compare(Entry a,Entry b){if(a.exact!=b.exact)return a.exact?-1:1;int n=Integer.compare(b.score,a.score);return n!=0?n:a.name.compareTo(b.name);}});
        int limit=12;while(limit<found.size()&&found.get(limit).exact)limit++;return found.size()>limit?new ArrayList<Entry>(found.subList(0,limit)):found;
    }
    private static String makeForm(String s){
        return s.replaceFirst("^vw ","volkswagen ").replaceFirst("^mercedes(?: benz)? ","mercedesbenz ").replaceFirst("^alfa romeo ","alfaromeo ").replaceFirst("^land rover ","landrover ").replaceFirst("^ssang yong ","ssangyong ").replaceFirst("^skoda auto ","skoda ");
    }
    private static boolean familyMatches(String[] q,String[] p){
        if(q[1].equals(p[1]))return true;
        // A 3 / A3, C 220 / C220, CX 5 / CX5; suggestions only.
        if(q.length>2&&(q[1]+q[2]).equals(p[1]))return true;
        return p.length>2&&(p[1]+p[2]).equals(q[1]);
    }
    private static int number(String s){try{return Integer.parseInt(s);}catch(Exception e){return 0;}}
    private static int power(String s){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\\b(\\d{2,3})\\s*(?:cv|hp)\\b").matcher(s);
        int n=0;while(m.find())n=number(m.group(1));return n;
    }
    private static int technicalScore(String info,String name){
        int a=power(info),b=power(name),score=0;
        if(a>0&&b>0)score+=Math.abs(a-b)<=1?12:Math.abs(a-b)<=3?5:-12;
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\\b(\\d\\.\\d{1,2})\\s*l?\\b").matcher(info);
        java.util.regex.Matcher n=java.util.regex.Pattern.compile("\\b(\\d\\.\\d{1,2})\\s*l?\\b").matcher(name);
        if(m.find()&&n.find())score+=Math.abs(Double.parseDouble(m.group(1))-Double.parseDouble(n.group(1)))<.06?10:-10;
        return score;
    }
    static boolean verifiedAlias(String query,String info,String name,int fuel){
        // Explicit cross-catalog mapping; never infer exactness from model family alone.
        return fuel==2 && query.equals("lancia ypsilon 1.2l 5mt lpg fwd 69 hp") && name.equals("lancia ypsilon 1.2 69cv 5p benz gpl") ||
               fuel==3 && query.equals("fiat qubo 1.4l natural power 5mt fwd 70 hp") && name.equals("fiat qubo 1.4 70cv benz met");
    }
    static Entry exact(List<Entry> matches){if(matches.isEmpty()||!matches.get(0).exact)return null;Entry first=matches.get(0);for(Entry e:matches)if(e!=first&&e.exact&&Math.abs(e.rate-first.rate)>.00001)return null;return first;}
}
