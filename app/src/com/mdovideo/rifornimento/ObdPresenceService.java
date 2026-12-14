package com.mdovideo.rifornimento;
import android.companion.*;
import android.os.Build;
/** Android starts this bound service when the authorized companion connects. */
public final class ObdPresenceService extends CompanionDeviceService {
    @Override public void onDeviceAppeared(String address){ObdPresence.event(this,address,true);}
    @Override public void onDeviceDisappeared(String address){ObdPresence.event(this,address,false);}
    @Override public void onDeviceAppeared(AssociationInfo info){if(info.getDeviceMacAddress()!=null)ObdPresence.event(this,info.getDeviceMacAddress().toString(),true);}
    @Override public void onDeviceDisappeared(AssociationInfo info){if(info.getDeviceMacAddress()!=null)ObdPresence.event(this,info.getDeviceMacAddress().toString(),false);}
    @Override public void onDevicePresenceEvent(DevicePresenceEvent event){
        if(Build.VERSION.SDK_INT<36)return;
        boolean here;
        switch(event.getEvent()){
            case DevicePresenceEvent.EVENT_BT_CONNECTED:case DevicePresenceEvent.EVENT_BLE_APPEARED:here=true;break;
            case DevicePresenceEvent.EVENT_BT_DISCONNECTED:case DevicePresenceEvent.EVENT_BLE_DISAPPEARED:here=false;break;
            default:return;
        }
        CompanionDeviceManager m=getSystemService(CompanionDeviceManager.class);if(m==null)return;
        for(AssociationInfo a:m.getMyAssociations())if(a.getId()==event.getAssociationId()&&a.getDeviceMacAddress()!=null)ObdPresence.event(this,a.getDeviceMacAddress().toString(),here);
    }
}
