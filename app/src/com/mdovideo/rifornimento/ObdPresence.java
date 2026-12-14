package com.mdovideo.rifornimento;
import android.companion.*;
import android.content.Context;
import android.os.Build;
import java.util.*;
/** Optional system-managed wake-up from a separate car Bluetooth device.
 * Classic presence means an existing Bluetooth link, not radio proximity.
 */
final class ObdPresence {
    private static final Set<String> present=new HashSet<>();
    static String trigger(Context c,String id){return ObdAutoService.links(c).getString("trigger:"+id,"");}
    static boolean configured(Context c,String id){return !trigger(c,id).isEmpty();}
    static boolean present(Context c,String id){return present.contains(trigger(c,id));}
    static boolean supported(Context c){return Build.VERSION.SDK_INT>=31&&c.getPackageManager().hasSystemFeature("android.software.companion_device_setup");}
    static CompanionDeviceManager manager(Context c){return c.getSystemService(CompanionDeviceManager.class);}
    static boolean associated(Context c,String address){
        CompanionDeviceManager m=manager(c);if(m==null)return false;
        for(String a:m.getAssociations())if(address.equalsIgnoreCase(a))return true;
        return false;
    }
    static void observe(Context c,String address,boolean enable)throws Exception{
        CompanionDeviceManager m=manager(c);if(m==null)throw new IllegalStateException("Companion Device Manager non disponibile");
        if(Build.VERSION.SDK_INT>=36){
            for(AssociationInfo a:m.getMyAssociations()){
                if(a.getDeviceMacAddress()!=null&&address.equalsIgnoreCase(a.getDeviceMacAddress().toString())){
                    ObservingDevicePresenceRequest request=new ObservingDevicePresenceRequest.Builder().setAssociationId(a.getId()).build();
                    if(enable)m.startObservingDevicePresence(request);else m.stopObservingDevicePresence(request);
                    return;
                }
            }
            throw new IllegalStateException("Associazione non trovata");
        }else if(Build.VERSION.SDK_INT>=31){
            if(enable)m.startObservingDevicePresence(address);else m.stopObservingDevicePresence(address);
        }else throw new IllegalStateException("Richiede Android 12");
    }
    static void configure(Context c,String id,String address)throws Exception{
        String old=trigger(c,id);
        if(!address.isEmpty()&&!associated(c,address))throw new IllegalStateException("Autorizzazione dispositivo mancante");
        if(!address.isEmpty())observe(c,address,true);
        ObdAutoService.links(c).edit().putString("trigger:"+id,address).apply();
        if(!old.isEmpty()&&!old.equals(address)){
            boolean used=false;for(String v:Garage.ids(c))if(old.equals(trigger(c,v)))used=true;
            if(!used){try{observe(c,old,false);}catch(Exception ignored){}present.remove(old);}
        }
    }
    static void event(Context c,String address,boolean here){
        if(address==null)return;address=address.toUpperCase(Locale.ROOT);
        if(here)present.add(address);else present.remove(address);
        String id=Garage.active(c);
        if(!address.equals(trigger(c,id))||!ObdAutoService.AUTO.equals(ObdAutoService.mode(c,id)))return;
        ObdAutoService.presenceChanged(c,here);
    }
}
