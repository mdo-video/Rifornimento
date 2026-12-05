package android.content;
import java.io.*;
import java.util.*;
public class Context{
 public static final int MODE_PRIVATE=0;
 private final Map<String,SharedPreferences> data=new HashMap<String,SharedPreferences>();
 public SharedPreferences getSharedPreferences(String name,int mode){if(!data.containsKey(name))data.put(name,new Mem());return data.get(name);}
 public File getFilesDir(){return new File(".");}
 public Assets getAssets(){return new Assets();}
 public static class Assets{public InputStream open(String name)throws IOException{throw new FileNotFoundException(name);}}
 static class Mem implements SharedPreferences{
  final Map<String,Object> values=new HashMap<String,Object>();
  public Map<String,?> getAll(){return new HashMap<String,Object>(values);}
  public String getString(String k,String d){return (String)values.getOrDefault(k,d);}
  public int getInt(String k,int d){return (Integer)values.getOrDefault(k,d);}
  public long getLong(String k,long d){return (Long)values.getOrDefault(k,d);}
  public float getFloat(String k,float d){return (Float)values.getOrDefault(k,d);}
  public boolean getBoolean(String k,boolean d){return (Boolean)values.getOrDefault(k,d);}
  public boolean contains(String k){return values.containsKey(k);}
  public Editor edit(){return new Editor(){
   final Map<String,Object> changes=new HashMap<String,Object>();boolean clear=false;
   public Editor putString(String k,String v){changes.put(k,v);return this;}
   public Editor putInt(String k,int v){changes.put(k,v);return this;}
   public Editor putLong(String k,long v){changes.put(k,v);return this;}
   public Editor putFloat(String k,float v){changes.put(k,v);return this;}
   public Editor putBoolean(String k,boolean v){changes.put(k,v);return this;}
   public Editor remove(String k){changes.put(k,null);return this;}
   public Editor clear(){clear=true;return this;}
   public boolean commit(){apply();return true;}
   public void apply(){if(clear)values.clear();for(Map.Entry<String,Object> e:changes.entrySet())if(e.getValue()==null)values.remove(e.getKey());else values.put(e.getKey(),e.getValue());}
  };}
 }
}
