package com.mdovideo.rifornimento;
import android.content.Context;
import java.io.*;
import java.util.*;
import java.util.zip.*;

final class CatalogFiles {
    static final String TANKS="tanks.tsv",ACI="aci2026.tsv";
    static final long MAX_BYTES=24L*1024*1024;
    static File installed(Context c){return new File(c.getFilesDir(),"vehicle-catalogs-v2.zip");}
    static InputStream open(Context c,String name)throws IOException{
        if(!TANKS.equals(name)&&!ACI.equals(name))throw new IOException("Archivio sconosciuto");
        File file=installed(c);
        if(file.isFile()){
            ZipFile zip=null;
            try{
                zip=new ZipFile(file);ZipEntry e=zip.getEntry(name);
                if(e!=null&&e.getSize()>0&&e.getSize()<=MAX_BYTES){
                    final ZipFile owned=zip;InputStream in=zip.getInputStream(e);
                    return new FilterInputStream(in){@Override public void close()throws IOException{try{super.close();}finally{owned.close();}}};
                }
            }catch(IOException ignored){}
            if(zip!=null)zip.close();
        }
        return c.getAssets().open(name);
    }
    static int[] counts(InputStream input,String name)throws IOException{
        int[] counts=new int[4];int lines=0;
        try(BufferedReader br=new BufferedReader(new InputStreamReader(input,"UTF-8"))){
            String line;while((line=br.readLine())!=null){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Annullato");
                if(++lines>250000||line.length()>2000)throw new IOException("Archivio troppo grande");
                String[] a=line.split("\\t",-1);
                try{
                    int fuel;double value;
                    if(TANKS.equals(name)){
                        if(a.length!=7||a[0].trim().isEmpty())throw new Exception();
                        int start=Integer.parseInt(a[1]),end=Integer.parseInt(a[2]),cc=Integer.parseInt(a[3]),hp=Integer.parseInt(a[4]);
                        fuel=Integer.parseInt(a[5]);value=Double.parseDouble(a[6]);
                        if(start<1880||end<start||end>2200||cc<=0||hp<=0||fuel<0||fuel>3||!(value>=(fuel==3?1:fuel==2?5:10)&&value<=(fuel==3?100:250)))throw new Exception();
                    }else{
                        if(a.length!=3||a[1].trim().isEmpty())throw new Exception();
                        fuel=Integer.parseInt(a[0]);value=Double.parseDouble(a[2]);
                        if(fuel<0||fuel>3||!(value>0&&value<20))throw new Exception();
                    }
                    counts[fuel]++;
                }catch(Exception e){throw new IOException("Riga catalogo non valida: "+name+" "+lines);}
            }
        }
        return counts;
    }
    static int[] validate(File file,String name)throws IOException{
        try(ZipFile zip=new ZipFile(file)){
            ZipEntry e=zip.getEntry(name);
            if(e==null||e.getSize()<=0||e.getSize()>MAX_BYTES)throw new IOException("Catalogo mancante: "+name);
            return counts(zip.getInputStream(e),name);
        }
    }
    static int total(int[] n){int sum=0;for(int x:n)sum+=x;return sum;}
    static void validateUpdate(Context c,File candidate)throws IOException{
        try(ZipFile zip=new ZipFile(candidate)){
            Set<String> names=new HashSet<String>();long size=0;
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()){
                ZipEntry e=entries.nextElement();String name=e.getName();
                if(!Arrays.asList(TANKS,ACI,"tanks-license.txt","aci2026-coverage.txt").contains(name)||!names.add(name)||e.isDirectory()||e.getSize()<0||e.getSize()>MAX_BYTES)throw new IOException("Pacchetto non valido");
                size+=e.getSize();if(size>MAX_BYTES)throw new IOException("Pacchetto troppo grande");
            }
            if(!names.contains(TANKS)||!names.contains(ACI)||!names.contains("tanks-license.txt")||!names.contains("aci2026-coverage.txt"))throw new IOException("Pacchetto incompleto");
            if(zip.getEntry("tanks-license.txt").getSize()<=0||zip.getEntry("aci2026-coverage.txt").getSize()<=0)throw new IOException("Fonti mancanti");
        }
        for(String name:new String[]{TANKS,ACI}){
            int[] next=validate(candidate,name);if(total(next)<(TANKS.equals(name)?1000:1))throw new IOException("Catalogo incompleto");
            int[] before=null;try{before=counts(open(c,name),name);}catch(FileNotFoundException ignored){}
            if(before!=null)for(int i=0;i<4;i++)if(next[i]<before[i])throw new IOException("Aggiornamento con copertura inferiore: "+name);
        }
    }
}
