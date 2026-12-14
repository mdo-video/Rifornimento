package com.mdovideo.rifornimento;
import java.util.*;
/** One bounded snapshot, no sample history. Times are Unix milliseconds, never elapsedRealtime. */
final class ObdSnapshot {
    static final int MAX_CHARS=48000;
    final long at;
    final Set<Integer> supported=new LinkedHashSet<>();
    final Map<Integer,Double> values=new LinkedHashMap<>();
    final Map<Integer,String> raw=new LinkedHashMap<>();
    final Map<Integer,Long> sampled=new LinkedHashMap<>();
    ObdSnapshot(long at){this.at=at;}
    private static boolean pid(int p){return p>0&&p<=255&&(p%32)!=0;}
    private static boolean hex(String s){return s!=null&&s.length()>=2&&s.length()<=128&&s.length()%2==0&&s.matches("[0-9A-F]+");}
    boolean usable(){return at>0&&(!values.isEmpty()||!raw.isEmpty());}
    String encode(){
        StringBuilder b=new StringBuilder("1|").append(at).append('\n');
        for(int p:supported){
            if(!pid(p))continue;
            Double v=values.get(p);String r=raw.get(p);Long time=sampled.get(p);
            b.append(p).append('|');
            if(v!=null&&Double.isFinite(v)&&time!=null&&time>0&&time<=at)b.append("N|").append(time).append('|').append(v);
            else if(hex(r)&&time!=null&&time>0&&time<=at)b.append("H|").append(time).append('|').append(r);
            else b.append("-|0|");
            b.append('\n');
        }
        String s=b.toString();return s.length()<=MAX_CHARS?s:"";
    }
    static ObdSnapshot decode(String s){
        if(s==null||s.isEmpty()||s.length()>MAX_CHARS)return null;
        try{
            String[] lines=s.split("\n");
            if(lines.length<2||lines.length>256||!lines[0].startsWith("1|"))return null;
            long at=Long.parseLong(lines[0].substring(2));if(at<=0)return null;
            ObdSnapshot out=new ObdSnapshot(at);
            for(int i=1;i<lines.length;i++){
                String[] x=lines[i].split("\\|",-1);if(x.length!=4)return null;
                int p=Integer.parseInt(x[0]);long time=Long.parseLong(x[2]);
                if(!pid(p)||!out.supported.add(p))return null;
                if("-".equals(x[1])){if(time!=0||!x[3].isEmpty())return null;continue;}
                if(time<=0||time>at)return null;
                if("N".equals(x[1])){
                    double v=Double.parseDouble(x[3]);if(!Double.isFinite(v))return null;out.values.put(p,v);
                }else if("H".equals(x[1])&&hex(x[3]))out.raw.put(p,x[3]);
                else return null;
                out.sampled.put(p,time);
            }
            return out.usable()?out:null;
        }catch(RuntimeException e){return null;}
    }
    /** Keep each last valid PID within the same connection only; new session passes null. */
    static ObdSnapshot merge(ObdSnapshot previous,ObdSnapshot next){
        if(next==null||!next.usable())return previous;
        ObdSnapshot out=new ObdSnapshot(next.at);out.supported.addAll(next.supported);
        for(int p:out.supported){
            Long time=next.sampled.get(p),old=previous==null?null:previous.sampled.get(p);
            ObdSnapshot source=time!=null?next:old!=null?previous:null;
            if(source==null)continue;
            Long t=source.sampled.get(p);if(t==null||t>out.at)continue;
            if(source.values.containsKey(p))out.values.put(p,source.values.get(p));
            else if(source.raw.containsKey(p))out.raw.put(p,source.raw.get(p));
            else continue;
            out.sampled.put(p,t);
        }
        return out;
    }
}
