package android.content;
import java.util.*;
public interface SharedPreferences{
 java.util.Map<String,?> getAll();
 String getString(String k,String d);int getInt(String k,int d);long getLong(String k,long d);float getFloat(String k,float d);boolean getBoolean(String k,boolean d);boolean contains(String k);Editor edit();
 interface Editor{Editor putString(String k,String v);Editor putInt(String k,int v);Editor putLong(String k,long v);Editor putFloat(String k,float v);Editor putBoolean(String k,boolean v);Editor remove(String k);Editor clear();boolean commit();void apply();}
}
