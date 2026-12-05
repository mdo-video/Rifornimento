package com.mdovideo.rifornimento;
import android.content.Context;
import java.io.*;
import java.util.regex.*;
final class TankCatalog {
    static final String CREDIT="vehicle-makes-models / autoevolution.com · ODbL 1.0";
    static double lookup(Context c,String name,String details,int fuel){
        if(fuel<0||fuel>1||name==null||details==null)return 0;
        Matcher m=Pattern.compile("^(\\d+)\\s*/\\s*((?:19|20)\\d{2})(?:\\s*[-–]\\s*((?:19|20)\\d{2}))?\\s*·\\s*(\\d+)\\s*CV\\s*$").matcher(details);
        if(!m.matches())return 0;
        try{
            int cc=Integer.parseInt(m.group(1)),start=Integer.parseInt(m.group(2)),end=m.group(3)==null?start:Integer.parseInt(m.group(3)),hp=Integer.parseInt(m.group(4));
            return lookup(c.getAssets().open("tanks.tsv"),name,start,end,cc,hp,fuel);
        }catch(Exception e){return 0;}
    }
    static double lookup(InputStream in,String name,int start,int end,int cc,int hp,int fuel)throws IOException{
        double result=0;
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(in,"UTF-8"))){
            String line;String key=VehicleCatalog.norm(name);
            while((line=reader.readLine())!=null){
                String[] a=line.split("\t",-1);
                if(a.length!=7||!VehicleCatalog.norm(a[0]).equals(key))continue;
                try{
                    if(Integer.parseInt(a[1])>start||Integer.parseInt(a[2])<end||Integer.parseInt(a[3])!=cc||Integer.parseInt(a[4])!=hp||Integer.parseInt(a[5])!=fuel)continue;
                    double n=Double.parseDouble(a[6]);
                    if(!(n>=10&&n<=250))continue;
                    if(result>0&&Math.abs(result-n)>.01)return 0;
                    result=n;
                }catch(NumberFormatException ignored){}
            }
        }
        return result;
    }
}
