package com.mdovideo.rifornimento;
import java.util.*;
import java.util.regex.*;

/** Extract only explicitly labelled total mileage or integer km values. */
final class OdometerReader {
    private static final String NUM="(?:\\d{1,3}(?:[ .\\u00a0]\\d{3}){1,2}|\\d{1,7})";
    private static final Pattern TOTAL=Pattern.compile("(?i)\\b(?:odo(?:meter|metro)?|odometro|contachilometri(?:\\s+totale)?|chilometraggio(?:\\s+totale)?|km\\s+totali|totale\\s+km)\\b\\s*[:=]?\\s*("+NUM+")(?![\\d.,:])(?:\\s*km\\b)?");
    private static final Pattern KM=Pattern.compile("(?i)(?<![\\d.,:])("+NUM+")\\s*km\\b(?!\\s*[/])");
    private static final Pattern EXCLUDED=Pattern.compile("(?i)\\b(?:trip|parziale|autonomia|range|distance|distanza|service|tagliando|manutenzione|residui|rimanenti|average|media|velocit[àa]|consumo|reset)\\b");
    private static final Pattern LABEL=Pattern.compile("(?i)^(?:odo(?:meter|metro)?|odometro|contachilometri(?:\\s+totale)?|chilometraggio(?:\\s+totale)?|km\\s+totali|totale\\s+km)\\s*[:=]?$");
    private static final Pattern JUST=Pattern.compile("(?i)^("+NUM+")(?:\\s*km)?$");
    static final class Result {
        final List<Integer> candidates;
        final boolean explicit;
        Result(Set<Integer> values,boolean labelled){candidates=Collections.unmodifiableList(new ArrayList<>(values));explicit=labelled;}
        int unique(){return candidates.size()==1?candidates.get(0):-1;}
    }
    /** Only explicit range labels; unlabelled km never become a range. */
    static int range(String raw){
        if(raw==null)return -1;
        Set<Integer> values=new LinkedHashSet<>();
        Pattern pattern=Pattern.compile("(?i)\\b(?:autonomia|range|distance\\s+to\\s+empty|dte)\\s*[:=]?\\s*(\\d{1,4})\\s*km\\b");
        Matcher matcher=pattern.matcher(raw.substring(0,Math.min(raw.length(),20000)));
        while(matcher.find()){int n=Integer.parseInt(matcher.group(1));if(n<=3000)values.add(n);}
        return values.size()==1?values.iterator().next():-1;
    }
    private static void add(Set<Integer> out,String number){
        try{int n=Integer.parseInt(number.replace(" ","").replace(".","").replace("\u00a0",""));if(n>=0&&n<=3000000)out.add(n);}catch(NumberFormatException ignored){}
    }
    static Result parse(String raw){
        Set<Integer> strong=new LinkedHashSet<>(),weak=new LinkedHashSet<>();
        if(raw==null)return new Result(strong,false);
        String[] lines=raw.substring(0,Math.min(raw.length(),20000)).replace('\r','\n').split("\\n");
        for(int i=0;i<lines.length;i++){
            String line=lines[i].trim();if(line.isEmpty())continue;
            // Do not guess which value on a mixed trip/range/service line is the odometer.
            if(EXCLUDED.matcher(line).find())continue;
            Matcher explicit=TOTAL.matcher(line);while(explicit.find())add(strong,explicit.group(1));
            if(LABEL.matcher(line).matches()&&i+1<lines.length){Matcher next=JUST.matcher(lines[i+1].trim());if(next.matches())add(strong,next.group(1));}
            // A heading on the preceding line can identify a trip or range value.
            if(i>0&&EXCLUDED.matcher(lines[i-1].trim()).find()&&!lines[i-1].matches(".*\\d.*"))continue;
            Matcher km=KM.matcher(line);while(km.find())add(weak,km.group(1));
        }
        // Keep ambiguity visible instead of silently choosing a number.
        if(!strong.isEmpty())return new Result(strong,true);
        return new Result(weak,false);
    }
}
