package com.mdovideo.rifornimento;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends ThemedActivity {

    private static final int REQ_LOCATION = 1;
    private static final long REFRESH_AFTER = 10L * 60 * 1000;
    // Colori della scelta migliore (verde) e delle etichette risparmio/costo.

    private final Handler ui = new Handler(Looper.getMainLooper());
    private LocationManager lm;
    private LocationListener listener;
    private LocationListener liveListener;
    private boolean foreground;
    private Location lastPosition, loadedCenter, pendingPosition;
    private android.widget.ScrollView dashboardScroll;
    private long lastAreaAttempt;
    private long lastPriceAttempt,lastLiveAttempt;
    private boolean liveWanted,liveAttempted;
    private String liveStatus="";
    private boolean pricesRefreshing;
    private String priceStatus="";
    private Location latestFix;
    private final Runnable priceTick=new Runnable(){public void run(){if(!foreground||isDestroyed())return;checkPriceCache();if(System.currentTimeMillis()-UpdateJob.prefs(MainActivity.this).getLong("last_attempt",0)>60L*60*1000)checkUpdate(false);ui.postDelayed(this,60000L);}};
    private static final long LIVE_INTERVAL = 15000L;
    private static final float MOVE_METRES = 200f;
    private static final float AREA_METRES = 5000f;
    private Runnable timeout;
    private boolean gotFix;
    private boolean loading;
    private boolean locating;
    private boolean denied;
    private long lastLoad;
    private String status = "";
    private Fuel.Dataset data;
    private Updater.Info update;
    private boolean updating;
    private boolean checkingUpdate, manualUpdateFeedback;
    private String appCheckStatus="";
    private boolean detailsExpanded;
    private boolean comparisonPage=false;
    // Search filters for other people's vehicles do not write to the Garage or the OBD profile.
    private boolean browsePrices=false,browseNearest=false;
    private int browseFuel=-1,browseMode=-1,browseRadius=Fuel.PRICE_RADIUS_DEFAULT_KM;
    private void openComparison(){openComparison(false);}
    private void openComparison(boolean pricesOnly){comparisonPage=true;browsePrices=pricesOnly;browseFuel=-1;browseMode=-1;browseRadius=Fuel.PRICE_RADIUS_DEFAULT_KM;browseNearest=false;visibleOthers=20;visibleMissing=10;dashboardScroll=null;render();}
    private void chooseBrowseFuel(int f){browsePrices=true;browseFuel=f;visibleOthers=20;visibleMissing=10;render();}
    @Override public void onBackPressed(){if(comparisonPage){comparisonPage=false;dashboardScroll=null;render();}else super.onBackPressed();}
    private boolean vehicleExpanded, statusExpanded, averagesExpanded;
    private boolean fullTank;
    private static final int GAUGE_CAMERA=14001, GAUGE_GALLERY=14002;
    private boolean gaugeFull;
    private FuelEditor fuelEditor;
    private Bundle restoredFuelDraft;
    private String gaugeProfile="";
    private String fullTankProfile="";
    private android.app.Dialog refreshDialog;
    private LinearLayout pullPill;
    private ImageView pullIcon;
    private TextView pullLabel;
    private float pullFraction;
    private boolean pullArmed;
    private float pullX,pullY;
    private boolean pullEligible,pullTriggered;
    private boolean comparisonExpanded;
    private int sortOrder=0;
    private int visibleOthers=20, visibleMissing=10;
    private String updateStatus = "";
    private String obdUiKey="";
    private final Runnable obdUiTick=new Runnable(){public void run(){if(!foreground)return;String id=Garage.active(MainActivity.this);ObdStatus.Dashboard dashboard=ObdAutoService.dashboardStatus(MainActivity.this,id);String key=id+"|"+Prefs.fillLevel(MainActivity.this)+"|"+Prefs.rangeKm(MainActivity.this)+"|"+Prefs.rangeSource(MainActivity.this,Prefs.fuel(MainActivity.this))+"|"+dashboard;if(!key.equals(obdUiKey)){obdUiKey=key;if(Prefs.setupDone(MainActivity.this))render();}ui.postDelayed(this,1500L);}};

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if(state!=null){gaugeFull=state.getBoolean("gaugeFull");gaugeProfile=state.getString("gaugeProfile","");fullTank=state.getBoolean("fullTank");fullTankProfile=state.getString("fullTankProfile","");restoredFuelDraft=state.getBundle("fuelDraft");}
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        foreground = true;
        ui.removeCallbacks(obdUiTick);ui.post(obdUiTick);
        UpdateJob.ensureChannel(this);
        UpdateJob.schedule(this);
        PriceJob.schedule(this);
        if (!Prefs.setupDone(this)) return;
        VehicleParameters.fillKnown(this);
        final String vehicleId=Garage.active(this);
        VehicleParameters.completeAutomatically(this,vehicleId,()->{if(foreground&&vehicleId.equals(Garage.active(this)))render();});
        if (android.os.Build.VERSION.SDK_INT>=33 && !UpdateJob.permissionGranted(this) && !UpdateJob.prefs(this).getBoolean("asked_v135",false)) {
            UpdateJob.prefs(this).edit().putBoolean("asked_v135",true).apply();
            requestPermissions(new String[]{UpdateJob.PERMISSION}, 2);
            return;
        }
        handleUpdateIntent();
        handleWidgetIntent();
        beginTracking();
        if(latestFix==null||System.currentTimeMillis()-latestFix.getTime()>REFRESH_AFTER)start(false);else render();
        checkPriceCache();ui.removeCallbacks(priceTick);ui.postDelayed(priceTick,60000L);
        if(System.currentTimeMillis()-UpdateJob.prefs(this).getLong("last_attempt",0)>60L*60*1000)checkUpdate(false);
        else new Thread(new Runnable(){public void run(){UpdateJob.notifyCached(getApplicationContext());}}).start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        pullTriggered=false;pullEligible=false;settlePull();
        foreground = false;
        ui.removeCallbacks(priceTick);ui.removeCallbacks(obdUiTick);
        stopTracking();
        pendingPosition = null;
        stopLocation();
        locating=false;
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        comparisonPage=false;dashboardScroll=null;render();
        handleUpdateIntent();
        if(Prefs.setupDone(this))handleWidgetIntent();
    }

    private void handleWidgetIntent(){
        String action=getIntent().getStringExtra("widget_action");if(action==null)return;getIntent().removeExtra("widget_action");
        if("level".equals(action))budgetDialog();else if("refuel".equals(action))recordRefuel();else if("refresh".equals(action))showRefreshMenu();
    }

    private void handleUpdateIntent() {
        Intent intent=getIntent();
        if(intent==null || !intent.getBooleanExtra(UpdateJob.OPEN_READY,false))return;
        intent.removeExtra(UpdateJob.OPEN_READY);
        if(updating)return;
        updating=true;
        new Thread(new Runnable(){public void run(){
            String problem=null;
            try{Updater.installReady(MainActivity.this);}catch(Exception e){problem=e.getMessage();}
            final String error=problem;
            ui.post(new Runnable(){public void run(){
                updating=false;
                if(!isDestroyed()){
                    if(error!=null)Toast.makeText(MainActivity.this,error,Toast.LENGTH_LONG).show();
                    render();
                }
            }});
        }}).start();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if(code==2){beginTracking();if(latestFix==null)start(false);checkPriceCache();ui.removeCallbacks(priceTick);ui.postDelayed(priceTick,60000L);checkUpdate(false);return;}
        if (code != REQ_LOCATION) return;
        boolean ok = false;
        for (int r : results) if (r == PackageManager.PERMISSION_GRANTED) ok = true;
        denied = !ok;
        if (ok) {
            start(false);
        } else {
            status = "Senza il permesso di posizione non posso cercare i distributori.";
            render();
        }
    }

    // ---------- Posizione e dati ----------

    private boolean hasPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void askPermission() {
        requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
    }

    private void start(boolean force) {
        if (locating) return;
        if(lm==null){fail("Servizio di localizzazione non disponibile.");return;}
        if (!hasPermission()) {
            status = "Serve il permesso di posizione per trovare i distributori vicini.";
            if (!denied) askPermission();
            render();
            return;
        }
        beginTracking();
        locating = true;
        status = "Cerco la tua posizione…";
        render();
        locate(force);
    }

    private Location lastKnown() {
        Location best = null;
        String[] providers = {LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER};
        for (String p : providers) {
            try {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            } catch (SecurityException ignored) {
            } catch (IllegalArgumentException ignored) {
            }
        }
        return best;
    }

    private void locate(final boolean force) {
        final Location known = lastKnown();
        if (!force && known != null && System.currentTimeMillis() - known.getTime() < 2 * 60 * 1000) {
            gotLocation(known, force);
            return;
        }
        gotFix = false;
        listener = new LocationListener() {
            public void onLocationChanged(Location l) {
                if (gotFix || !foreground || !locating) return;
                gotFix = true;
                stopLocation();
                gotLocation(l, force);
            }

            public void onStatusChanged(String provider, int s, Bundle extras) { }

            public void onProviderEnabled(String provider) { }

            public void onProviderDisabled(String provider) { }
        };
        boolean any = false;
        String[] providers = {LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER};
        for (String p : providers) {
            try {
                if (lm.isProviderEnabled(p)) {
                    lm.requestLocationUpdates(p, 0, 0, listener, Looper.getMainLooper());
                    any = true;
                }
            } catch (SecurityException ignored) {
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (!any) {
            stopLocation();
            if (known != null) {
                gotLocation(known, force);
            } else {
                fail("Attiva la posizione del telefono e riprova.");
            }
            return;
        }
        timeout = new Runnable() {
            public void run() {
                if (gotFix) return;
                gotFix = true;
                stopLocation();
                if (known != null) gotLocation(known, force);
                else fail("Non riesco a ottenere la posizione. Riprova all'aperto o attiva il GPS.");
            }
        };
        ui.postDelayed(timeout, 20000);
    }

    void attachTripLocation(Intent intent){
        if(latestFix!=null&&System.currentTimeMillis()-latestFix.getTime()<5L*60*1000){
            intent.putExtra("tripLat",latestFix.getLatitude());intent.putExtra("tripLng",latestFix.getLongitude());intent.putExtra("tripFixTime",latestFix.getTime());
        }
    }

    private void beginTracking() {
        if (lm==null || !foreground || !hasPermission() || liveListener != null || !Prefs.setupDone(this)) return;
        liveListener = new LocationListener() {
            public void onLocationChanged(Location l) {
                if (!foreground || l == null) return;
                long age = System.currentTimeMillis() - l.getTime();
                if (age > 60000L || age < -5000L) return;
                boolean precise = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
                if (l.hasAccuracy() && l.getAccuracy() > (precise ? 200f : 1000f)) return;
                if(!locating)applyMovement(l);
            }
            public void onStatusChanged(String p, int s, Bundle e) { }
            public void onProviderEnabled(String p) { }
            public void onProviderDisabled(String p) { }
        };
        boolean registered = false;
        String[] providers = {LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER};
        for (String provider : providers) {
            try {
                if (lm.isProviderEnabled(provider)) {
                    lm.requestLocationUpdates(provider, LIVE_INTERVAL, 0f, liveListener, Looper.getMainLooper());
                    registered = true;
                }
            } catch (SecurityException ignored) {
            } catch (IllegalArgumentException ignored) { }
        }
        if (!registered) liveListener = null;
    }

    private void stopTracking() {
        if (liveListener != null) {
            try { lm.removeUpdates(liveListener); } catch (SecurityException ignored) { }
            liveListener = null;
        }
    }

    private void applyMovement(Location l){
        if(!foreground||l==null)return;
        if(latestFix!=null&&l.getTime()<latestFix.getTime())return;
        latestFix=new Location(l);
        if(loading){pendingPosition=new Location(l);return;}
        if(data==null){if(Fuel.hasCache(getFilesDir()))loadLocal(l);return;}
        if(lastPosition!=null&&lastPosition.distanceTo(l)<MOVE_METRES)return;
        if(loadedCenter==null||loadedCenter.distanceTo(l)>=AREA_METRES){
            if(System.currentTimeMillis()-lastAreaAttempt<60000L)return;
            lastAreaAttempt=System.currentTimeMillis();loadLocal(l);return;
        }
        recalculate(l);
    }

    private void recalculate(Location l){
        if(data==null)return;
        for(Fuel.Station station:data.stations)
            station.air=Fuel.haversine(l.getLatitude(),l.getLongitude(),station.lat,station.lng);
        lastPosition=new Location(l);status="";render();
    }

    private boolean cacheChanged(File dir){
        return data==null||data.priceStamp!=Fuel.priceStamp(dir)||data.registryStamp!=Fuel.registryStamp(dir)||(Prefs.livePrices(this)?data.liveStamp!=0&&System.currentTimeMillis()-data.liveStamp>LivePrices.MAX_AGE:data.liveStamp!=0);
    }

    private void checkPriceCache(){
        File dir=getFilesDir();
        if(latestFix!=null&&!loading&&Fuel.hasCache(dir)&&cacheChanged(dir))loadLocal(latestFix);
        long now=System.currentTimeMillis();
        boolean dueLive=Prefs.livePrices(this)&&latestFix!=null&&now-lastLiveAttempt>=LivePrices.INTERVAL&&LivePrices.due(dir,latestFix.getLatitude(),latestFix.getLongitude(),now);
        if(dueLive||(Fuel.cacheDue(dir,now)&&now-lastPriceAttempt>=600000L))refreshPrices(false);
    }

    private void refreshPrices(final boolean force){
        if(pricesRefreshing)return;
        pricesRefreshing=true;lastPriceAttempt=System.currentTimeMillis();priceStatus="";
        final File dir=getFilesDir();final Location fix=latestFix==null?null:new Location(latestFix);
        final boolean attemptLive=Prefs.livePrices(this)&&fix!=null&&(force||System.currentTimeMillis()-lastLiveAttempt>=LivePrices.INTERVAL)&&(!force||System.currentTimeMillis()-lastLiveAttempt>=60000L);
        if(attemptLive){lastLiveAttempt=System.currentTimeMillis();liveAttempted=true;liveStatus="";}
        else if(force&&Prefs.livePrices(this)&&fix==null)liveWanted=true;
        render();
        new Thread(new Runnable(){public void run(){
            boolean success=false,portal=false;
            if(attemptLive)try{LivePrices.fetch(getApplicationContext(),fix.getLatitude(),fix.getLongitude());portal=true;}catch(Exception e){android.util.Log.w("Rifornimento","Osservaprezzi non disponibile",e);}
            try{success=Fuel.refreshCache(dir,force&&!portal);}catch(Exception e){android.util.Log.w("Rifornimento","Aggiornamento prezzi",e);}
            final boolean ok=success,liveOk=portal;
            ui.post(new Runnable(){public void run(){
                if(isDestroyed())return;
                pricesRefreshing=false;priceStatus=ok?"":"CSV non aggiornato; "+(Fuel.hasCache(dir)?"uso i prezzi salvati":"prezzi non disponibili");
                if(attemptLive)liveStatus=liveOk?"":"Portale non disponibile · uso i dati salvati";
                if(foreground){
                    if(latestFix!=null&&Fuel.hasCache(dir)&&!loading&&(attemptLive||cacheChanged(dir)))loadLocal(latestFix);
                    else {if(loading&&latestFix!=null&&attemptLive)pendingPosition=new Location(latestFix);render();}
                    if(liveWanted&&latestFix!=null&&!pricesRefreshing){liveWanted=false;refreshPrices(true);}
                }
            }});
        }}).start();
    }

    private void stopLocation() {
        if (timeout != null) {
            ui.removeCallbacks(timeout);
            timeout = null;
        }
        if (listener != null) {
            try {
                lm.removeUpdates(listener);
            } catch (SecurityException ignored) {
            }
            listener = null;
        }
    }

    private void fail(String message){locating=false;status=message;render();}

    private void gotLocation(Location l,boolean force){
        locating=false;status="";latestFix=new Location(l);
        if(liveWanted&&!pricesRefreshing){liveWanted=false;refreshPrices(true);}
        if(loading){pendingPosition=new Location(l);render();return;}
        if(!Fuel.hasCache(getFilesDir())){render();return;}
        if(data==null||loadedCenter==null||loadedCenter.distanceTo(l)>=AREA_METRES||cacheChanged(getFilesDir()))loadLocal(l);
        else recalculate(l);
    }

    private void loadLocal(Location l){
        if(loading||l==null||!Fuel.hasCache(getFilesDir()))return;
        loading=true;final Location fix=new Location(l);final File dir=getFilesDir();render();
        new Thread(new Runnable(){public void run(){
            Fuel.Dataset d=null;
            try{d=Fuel.loadCached(dir,fix.getLatitude(),fix.getLongitude());if(Prefs.livePrices(MainActivity.this))LivePrices.overlay(d,dir,fix.getLatitude(),fix.getLongitude());}
            catch(Exception e){android.util.Log.w("Rifornimento","Lettura prezzi locali",e);}
            final Fuel.Dataset result=d;
            ui.post(new Runnable(){public void run(){
                if(isDestroyed())return;
                loading=false;
                if(result!=null){data=result;loadedCenter=new Location(fix);lastPosition=new Location(fix);lastLoad=System.currentTimeMillis();}
                else priceStatus="Impossibile leggere i prezzi salvati. Riprova.";
                Location next=pendingPosition;pendingPosition=null;
                if(foreground){
                    if(result!=null&&cacheChanged(dir)){loadLocal(latestFix!=null?latestFix:fix);return;}
                    render();
                    if(next!=null&&result!=null){
                        if(Prefs.livePrices(MainActivity.this)&&LivePrices.stamp(dir)>result.liveStamp&&System.currentTimeMillis()-LivePrices.stamp(dir)<60000L&&Fuel.haversine(next.getLatitude(),next.getLongitude(),fix.getLatitude(),fix.getLongitude())<5)loadLocal(next);
                        else if(loadedCenter.distanceTo(next)>=AREA_METRES)loadLocal(next);
                        else if(lastPosition.distanceTo(next)>=MOVE_METRES)recalculate(next);
                    }
                }
            }});
        }}).start();
    }

    // ---------- Schermata ----------

    private void requestPriceRefresh(){
        if(Prefs.liveChoiceMade(this)){refreshPrices(true);return;}
        Ui.choiceSheet(this,"Fonte prezzi","Per cercare sul portale MIMIT invio solo le coordinate arrotondate della zona. Puoi cambiare scelta nelle Impostazioni.",
            new String[]{"Osservaprezzi + CSV","Solo CSV giornaliero"},
            new String[]{"Prezzi comunicati dagli esercenti · aggiornamenti in primo piano","Non invia la posizione al portale"},
            new int[]{R.drawable.i_trend,R.drawable.i_fuel},0,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                Prefs.setLivePrices(MainActivity.this,w==0);if(w==0&&latestFix==null&&!locating)start(false);refreshPrices(true);
            }});
    }
    private void showRefreshMenu(){
        if(isFinishing()||isDestroyed()||(refreshDialog!=null&&refreshDialog.isShowing()))return;
        refreshDialog=Ui.choiceSheet(this,"Aggiorna dati","Scegli cosa aggiornare",
            new String[]{"Aggiorna tutto","Solo posizione","Solo prezzi MIMIT","Solo aggiornamenti app"},
            new String[]{"Posizione, prezzi e verifica nuova versione","Rileva la posizione e ricalcola le distanze","Scarica i prezzi ufficiali aggiornati","Controlla se è disponibile una nuova versione"},
            new int[]{R.drawable.i_refresh,R.drawable.i_location,R.drawable.i_trend,R.drawable.i_update},0,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                if(w==0||w==1){denied=false;start(true);}
                if(w==0||w==2)requestPriceRefresh();
                if(w==0||w==3)checkUpdate(true);
            }});
    }

    private void installPullIndicator(Ui.Page page){
        pullPill=Ui.row(this);pullPill.setGravity(Gravity.CENTER_VERTICAL);
        pullPill.setPadding(Ui.dp(this,14),Ui.dp(this,9),Ui.dp(this,16),Ui.dp(this,9));
        pullPill.setBackground(Ui.shape(this,Ui.SECONDARY_CONTAINER,24));pullPill.setElevation(Ui.dp(this,6));
        pullIcon=new ImageView(this);pullIcon.setImageResource(R.drawable.i_refresh);pullIcon.setColorFilter(Ui.ON_SECONDARY_CONTAINER);
        pullPill.addView(pullIcon,new LinearLayout.LayoutParams(Ui.dp(this,22),Ui.dp(this,22)));
        pullLabel=Ui.text(this,"Trascina per aggiornare",13,Ui.ON_SECONDARY_CONTAINER);pullLabel.setPadding(Ui.dp(this,8),0,0,0);pullPill.addView(pullLabel);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);lp.topMargin=Ui.dp(this,54);page.root.addView(pullPill,lp);
        pullPill.setVisibility(View.GONE);pullPill.setAlpha(0);
        if(pullTriggered)drawPull(pullFraction);
    }
    private void drawPull(float fraction){
        pullFraction=Math.max(0,Math.min(1.3f,fraction));
        if(pullPill==null||dashboardScroll==null)return;
        float amount=Math.min(1,pullFraction);
        pullPill.animate().cancel();dashboardScroll.animate().cancel();
        pullPill.setVisibility(View.VISIBLE);pullPill.setAlpha(Math.min(1,amount*2.5f));
        pullPill.setTranslationY(Ui.dp(this,12)*amount-Ui.dp(this,18)*(1-amount));
        dashboardScroll.setTranslationY(Ui.dp(this,52)*amount);
        pullIcon.setRotation(270*amount);
        pullLabel.setText(amount>=1?"Rilascia per aggiornare":"Trascina per aggiornare");
    }
    private void settlePull(){
        pullFraction=0;pullArmed=false;
        if(dashboardScroll!=null)dashboardScroll.animate().translationY(0).setDuration(180).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        if(pullPill!=null){final View pill=pullPill;pill.animate().alpha(0).translationY(-Ui.dp(this,16)).setDuration(150).withEndAction(new Runnable(){public void run(){if(pullFraction==0)pill.setVisibility(View.GONE);}}).start();}
    }
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e){
        int action=e.getActionMasked();
        if(action==android.view.MotionEvent.ACTION_DOWN){
            pullTriggered=false;pullEligible=false;pullArmed=false;pullFraction=0;
            if(dashboardScroll!=null&&Prefs.setupDone(this)&&dashboardScroll.getScrollY()==0){
                int[] xy=new int[2];dashboardScroll.getLocationOnScreen(xy);
                pullX=e.getRawX();pullY=e.getRawY();
                pullEligible=pullY>=xy[1]&&pullY<xy[1]+dashboardScroll.getHeight()&&pullX>=xy[0]&&pullX<xy[0]+dashboardScroll.getWidth();
            }
        }else if(action==android.view.MotionEvent.ACTION_POINTER_DOWN){
            pullEligible=false;if(pullTriggered){pullArmed=false;settlePull();return true;}
        }else if(action==android.view.MotionEvent.ACTION_MOVE&&pullEligible&&!pullTriggered){
            float dx=e.getRawX()-pullX,dy=e.getRawY()-pullY;
            if(dy<-Ui.dp(this,10)||Math.abs(dx)>Math.max(Ui.dp(this,22),dy))pullEligible=false;
            else if(dy>Ui.dp(this,16)&&dy>Math.abs(dx)*1.5f&&dashboardScroll!=null&&dashboardScroll.getScrollY()==0){
                pullTriggered=true;
                android.view.MotionEvent cancel=android.view.MotionEvent.obtain(e);cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);cancel.recycle();
            }
        }
        if(pullTriggered){
            if(action==android.view.MotionEvent.ACTION_MOVE&&pullEligible&&e.getPointerCount()==1){
                float fraction=(e.getRawY()-pullY)/Ui.dp(this,96);boolean ready=fraction>=1;
                if(ready&&!pullArmed&&pullPill!=null)pullPill.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                pullArmed=ready;drawPull(fraction);
            }else if(action==android.view.MotionEvent.ACTION_UP||action==android.view.MotionEvent.ACTION_CANCEL){
                boolean open=action==android.view.MotionEvent.ACTION_UP&&pullArmed&&pullEligible;
                pullTriggered=false;pullEligible=false;settlePull();if(open)showRefreshMenu();
            }
            return true;
        }
        if(action==android.view.MotionEvent.ACTION_UP||action==android.view.MotionEvent.ACTION_CANCEL)pullEligible=false;
        return super.dispatchTouchEvent(e);
    }

    private String fillProfile(){return Garage.active(this)+"|"+Prefs.carModel(this)+"|"+Prefs.carDetails(this)+"|"+Prefs.fuel(this);}
    private boolean isFullTank(){return fullTank&&fullTankProfile.equals(fillProfile())&&Prefs.tankCapacity(this)>0&&Prefs.fillLevel(this)>=0;}
    private String fuelUnit(){return Prefs.fuel(this)==3?"kg":"L";}
    private void budgetDialog(){showFuelEditor(null);}
    private void levelDialog(){
        Bundle draft=new Bundle();draft.putBoolean("levelOnly",true);draft.putBoolean("full",false);
        draft.putInt("level",Prefs.fillLevel(this));draft.putString("amount",Fuel.e2(Prefs.budget(this)));
        draft.putString("capacity",Prefs.tankCapacity(this)>0?Fuel.n1(Prefs.tankCapacity(this)):"");
        draft.putString("range",Prefs.manualRange(this)>=0?String.valueOf(Prefs.manualRange(this)):"");
        showFuelEditor(draft);
    }
    private void showFuelEditor(Bundle draft){
        if(isFinishing()||isDestroyed())return;
        if(fuelEditor!=null&&fuelEditor.dialog.isShowing())return;
        fuelEditor=new FuelEditor(draft);fuelEditor.show();
    }

    private final class FuelEditor {
        final android.app.Dialog dialog;
        final String profile=fillProfile();
        final LinearLayout body,photoPanel,modeRow;
        final android.widget.ScrollView scroll;
        final EditText amount,capacity,range;
        final TextView rangeHint,limitHint;
        final TextView levelLabel,summary,photoMessage;
        final android.widget.SeekBar slider;
        final Button confirm,eurosMode,fullMode,rotate;
        final boolean levelOnly;
        boolean full,changing,reading,photoPending;
        int level,scanGeneration;
        GaugeCalibration pendingRegion;
        android.widget.CheckBox rememberRegion,odoCheck;
        EditText odoValue;
        TextView odoStatus;
        LinearLayout textCard;
        Button usePhotoRange;
        boolean ocrReading;
        boolean dualPhoto;
        int otherFuel=-1,otherLevel=-1;
        android.widget.CheckBox primaryCheck,otherCheck;
        TextView otherValue;
        android.widget.SeekBar otherSlider;
        android.graphics.Bitmap picture;
        Thread scan;
        FuelEditor(Bundle draft){
            levelOnly=draft!=null&&draft.getBoolean("levelOnly",false);
            full=draft!=null?draft.getBoolean("full"):isFullTank();
            level=draft!=null?draft.getInt("level",-1):Prefs.fillLevel(MainActivity.this);
            dialog=new android.app.Dialog(MainActivity.this,Appearance.isLight(MainActivity.this)?R.style.AppThemeLight:R.style.AppTheme);
            LinearLayout root=Ui.column(MainActivity.this);root.setBackgroundColor(Ui.SURFACE);root.setPadding(Ui.dp(MainActivity.this,16),Ui.dp(MainActivity.this,8),Ui.dp(MainActivity.this,16),Ui.dp(MainActivity.this,8));
            LinearLayout top=Ui.row(MainActivity.this);
            TextView title=Ui.text(MainActivity.this,levelOnly?"Livello e autonomia · "+Fuel.NAMES[Prefs.fuel(MainActivity.this)]:"Rifornimento",23,Ui.TEXT);title.setTypeface(Ui.medium());title.setGravity(Gravity.CENTER_VERTICAL);top.addView(title,new LinearLayout.LayoutParams(0,-1,1));
            Button close=Ui.button(MainActivity.this,"Chiudi",Ui.TEXT_ONLY);close.setOnClickListener(new View.OnClickListener(){public void onClick(View w){dialog.dismiss();}});top.addView(close);root.addView(top);
            scroll=new android.widget.ScrollView(MainActivity.this);scroll.setFillViewport(false);
            body=Ui.column(MainActivity.this);body.setFocusableInTouchMode(true);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            modeRow=Ui.row(MainActivity.this);
            eurosMode=Ui.button(MainActivity.this,"Importo €",Ui.OUTLINED);fullMode=Ui.button(MainActivity.this,"Pieno",Ui.OUTLINED);
            modeRow.addView(eurosMode,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,-2,1);right.leftMargin=Ui.dp(MainActivity.this,6);modeRow.addView(fullMode,right);body.addView(modeRow,Ui.wide(MainActivity.this,4));if(levelOnly)modeRow.setVisibility(View.GONE);
            amount=numberField(draft!=null?draft.getString("amount",""):Fuel.e2(Prefs.budget(MainActivity.this)));
            capacity=numberField(draft!=null?draft.getString("capacity",""):Prefs.tankCapacity(MainActivity.this)>0?Fuel.n1(Prefs.tankCapacity(MainActivity.this)):"");
            if(capacity.getText().length()==0&&draft==null){
                double suggestion=TankCatalog.lookup(MainActivity.this,Prefs.carModel(MainActivity.this),Prefs.carDetails(MainActivity.this),Prefs.fuel(MainActivity.this));
                if(suggestion>0){capacity.setText(Fuel.n1(suggestion));body.addView(Ui.text(MainActivity.this,"Capacità suggerita dal catalogo: verifica il manuale.",12,Ui.MUTED),Ui.wide(MainActivity.this,4));}
            }
            final LinearLayout amountField=Ui.field(MainActivity.this,"Budget (€)",amount,null);body.addView(amountField,Ui.wide(MainActivity.this,6));
            body.addView(Ui.field(MainActivity.this,"Capacità serbatoio ("+fuelUnit()+")",capacity,null),Ui.wide(MainActivity.this,6));
            LinearLayout levelRow=Ui.row(MainActivity.this);TextView levelTitle=Ui.text(MainActivity.this,"Livello residuo",16,Ui.TEXT);levelTitle.setGravity(Gravity.CENTER_VERTICAL);levelRow.addView(levelTitle,new LinearLayout.LayoutParams(0,-1,1));
            levelLabel=Ui.text(MainActivity.this,"",20,Ui.TEXT);levelLabel.setTypeface(Ui.medium());levelLabel.setGravity(Gravity.CENTER_VERTICAL);levelRow.addView(levelLabel);body.addView(levelRow,Ui.wide(MainActivity.this,10));
            slider=new android.widget.SeekBar(MainActivity.this);slider.setMax(100);slider.setProgress(level<0?50:level);body.addView(slider,Ui.wide(MainActivity.this,0));
            LinearLayout photoActions=Ui.row(MainActivity.this);
            Button camera=Ui.button(MainActivity.this,"Scatta foto",Ui.OUTLINED),gallery=Ui.button(MainActivity.this,"Galleria",Ui.OUTLINED),unknown=Ui.button(MainActivity.this,"Non so",Ui.TEXT_ONLY);
            photoActions.addView(camera,new LinearLayout.LayoutParams(0,-2,1));photoActions.addView(gallery,new LinearLayout.LayoutParams(0,-2,1));photoActions.addView(unknown,new LinearLayout.LayoutParams(0,-2,1));body.addView(photoActions,Ui.wide(MainActivity.this,2));
            photoPanel=Ui.column(MainActivity.this);photoPanel.setVisibility(View.GONE);body.addView(photoPanel,Ui.wide(MainActivity.this,4));
            photoMessage=Ui.text(MainActivity.this,"",13,Ui.MUTED);body.addView(photoMessage,Ui.wide(MainActivity.this,4));photoMessage.setVisibility(View.GONE);
            rotate=Ui.button(MainActivity.this,"Ruota foto",Ui.TEXT_ONLY);body.addView(rotate);rotate.setVisibility(View.GONE);
            range=numberField(draft!=null?draft.getString("range",""):Prefs.manualRange(MainActivity.this)>=0?String.valueOf(Prefs.manualRange(MainActivity.this)):"");
            range.setInputType(InputType.TYPE_CLASS_NUMBER);range.setHint("Automatico");
            body.addView(Ui.field(MainActivity.this,"Autonomia cruscotto (km)",range,null),Ui.wide(MainActivity.this,6));
            rangeHint=Ui.text(MainActivity.this,"",12,Ui.MUTED);body.addView(rangeHint,Ui.wide(MainActivity.this,2));
            limitHint=Ui.text(MainActivity.this,"",13,Ui.WARNING);body.addView(limitHint,Ui.wide(MainActivity.this,8));
            summary=Ui.text(MainActivity.this,"",15,Ui.TEXT);summary.setTypeface(Ui.medium());body.addView(summary,Ui.wide(MainActivity.this,8));
            confirm=Ui.button(MainActivity.this,"Conferma",Ui.FILLED);root.addView(confirm,Ui.wide(MainActivity.this,8));
            eurosMode.setOnClickListener(new View.OnClickListener(){public void onClick(View w){full=false;amountField.setVisibility(View.VISIBLE);update();}});
            fullMode.setOnClickListener(new View.OnClickListener(){public void onClick(View w){full=true;amountField.setVisibility(View.GONE);update();}});
            amountField.setVisibility(full||levelOnly?View.GONE:View.VISIBLE);
            slider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(android.widget.SeekBar b,int n,boolean user){if(user&&!changing){if(level!=n){level=n;range.setText("");}if(dualPhoto&&primaryCheck!=null)primaryCheck.setChecked(true);update();}}
                public void onStartTrackingTouch(android.widget.SeekBar b){if(level<0){level=b.getProgress();range.setText("");update();}}
                public void onStopTrackingTouch(android.widget.SeekBar b){}
            });
            android.text.TextWatcher watch=new android.text.TextWatcher(){
                public void beforeTextChanged(CharSequence s,int st,int c,int a){}
                public void onTextChanged(CharSequence s,int st,int before,int count){update();}
                public void afterTextChanged(android.text.Editable e){}
            };amount.addTextChangedListener(watch);capacity.addTextChangedListener(watch);range.addTextChangedListener(watch);
            unknown.setOnClickListener(new View.OnClickListener(){public void onClick(View w){level=-1;range.setText("");if(dualPhoto&&primaryCheck!=null)primaryCheck.setChecked(false);update();}});
            camera.setOnClickListener(new View.OnClickListener(){public void onClick(View w){photoPending=true;openGaugePhoto(full,false);}});
            gallery.setOnClickListener(new View.OnClickListener(){public void onClick(View w){photoPending=true;openGaugePhoto(full,true);}});
            rotate.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(picture==null)return;android.graphics.Matrix matrix=new android.graphics.Matrix();matrix.postRotate(90);showPhoto(android.graphics.Bitmap.createBitmap(picture,0,0,picture.getWidth(),picture.getHeight(),matrix,true));}});
            confirm.setOnClickListener(new View.OnClickListener(){public void onClick(View w){save();}});
            dialog.setContentView(root);dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            dialog.setOnDismissListener(new DialogInterface.OnDismissListener(){public void onDismiss(DialogInterface d){if(scan!=null)scan.interrupt();scanGeneration++;if(fuelEditor==FuelEditor.this)fuelEditor=null;}});
            update();
        }
        EditText numberField(String value){
            EditText e=new EditText(MainActivity.this);e.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);e.setSingleLine(true);e.setText(value);return e;
        }
        double number(EditText e){try{return Double.parseDouble(e.getText().toString().trim().replace(',','.'));}catch(Exception ex){return 0;}}
        void show(){dialog.show();dialog.getWindow().setLayout(-1,-1);body.requestFocus();}
        Bundle draft(){
            Bundle b=new Bundle();b.putBoolean("levelOnly",levelOnly);b.putBoolean("full",full);b.putInt("level",level);b.putString("amount",amount.getText().toString());b.putString("capacity",capacity.getText().toString());b.putString("range",range.getText().toString());return b;
        }
        void update(){
            levelLabel.setText(level<0?"—":level+"%");
            eurosMode.setText(full?"Importo €":"✓ Importo €");fullMode.setText(full?"✓ Pieno":"Pieno");
            double c=number(capacity),a=number(amount);
            String unit=fuelUnit();double ref=data==null?0:Fuel.referencePrice(data,Prefs.fuel(MainActivity.this));
            int automatic=Fuel.rangeKm(c,level,Prefs.consumption(MainActivity.this));
            rangeHint.setText(range.getText().toString().trim().isEmpty()?(automatic>=0?"Stima automatica: "+automatic+" km. Inserisci il valore del cruscotto per correggerla.":"Inserisci i km del cruscotto, oppure indica capacità e livello."):"Valore manuale. Aggiornalo quando cambia il livello del carburante.");
            double max=Fuel.maxPumpBudget(c,level,ref);
            if(c>0&&level>=0){
                String msg="Spazio disponibile: "+Fuel.n1(Fuel.spaceRemaining(c,level))+" "+unit+(max>=0?" · ≈ "+Fuel.e2(max)+" € alla pompa":"");
                if(!full&&max>=0&&a>max+.005)msg="Budget oltre il pieno stimato. "+msg+". La quantità sarà limitata.";
                limitHint.setText(msg);limitHint.setTextColor(!full&&max>=0&&a>max+.005?Ui.WARNING:Ui.MUTED);limitHint.setVisibility(View.VISIBLE);
            }else limitHint.setVisibility(View.GONE);
            if(full){
                if(c>0&&level>=0){double q=Fuel.spaceRemaining(c,level);summary.setText("Per il pieno: "+Fuel.n1(q)+" "+unit+(ref>0?" · ≈ "+Fuel.e2(q*ref)+" €":""));}
                else summary.setText("Indica capacità e livello per calcolare il pieno.");
            }else if(a>0&&ref>0){
                double q=Fuel.comparisonQuantity(a,ref,c,level,false);summary.setText("Rifornimento stimato: "+Fuel.n1(q)+" "+unit+(q+.001<a/ref?" · limitato al serbatoio":""));
            }else summary.setText("Inserisci il budget previsto.");
            if(levelOnly){summary.setVisibility(View.GONE);limitHint.setVisibility(View.GONE);}
            confirm.setEnabled(!reading&&!photoPending&&(!dualPhoto||(primaryCheck!=null&&primaryCheck.isChecked()&&level>=0)||(otherCheck!=null&&otherCheck.isChecked()&&otherLevel>=0)||(odoCheck!=null&&odoCheck.isChecked())));
        }
        void save(){
            if(!fillProfile().equals(profile)){dialog.dismiss();return;}
            int confirmedOdo=validatePhotoOdo();if(confirmedOdo==-2)return;
            if(dualPhoto){
                if(!levelOnly||!Prefs.supportsFuel(MainActivity.this,otherFuel))return;
                boolean primary=primaryCheck!=null&&primaryCheck.isChecked()&&level>=0;
                boolean other=otherCheck!=null&&otherCheck.isChecked()&&otherLevel>=0;
                if(!primary&&!other&&confirmedOdo<0)return;
                if(primary){
                    double cap=number(capacity);if(capacity.getText().toString().trim().length()>0&&!(cap>0&&cap<=250)){capacity.setError("Capacità non valida");return;}
                    int km=-1;String raw=range.getText().toString().trim();if(!raw.isEmpty()){try{km=Integer.parseInt(raw);}catch(Exception e){km=-1;}if(km<0||km>3000){range.setError("Inserisci da 0 a 3000 km");return;}}
                    if(cap>0)Prefs.setTankCapacity(MainActivity.this,cap);
                    Prefs.setFillLevel(MainActivity.this,level);Prefs.setManualRange(MainActivity.this,km);
                }
                if(other)Prefs.setFillLevelFor(MainActivity.this,otherFuel,otherLevel);
                if(confirmedOdo>=0)DashboardMemory.save(MainActivity.this,confirmedOdo);
                dialog.dismiss();render();return;
            }
            double c=number(capacity),a=number(amount);
            if(capacity.getText().toString().trim().length()>0&&!(c>0&&c<=250)){capacity.setError("Capacità non valida");return;}
            if(full&&(!(c>0)||level<0)){Toast.makeText(MainActivity.this,"Indica capacità e livello residuo.",Toast.LENGTH_SHORT).show();return;}
            if(!levelOnly&&!full&&!(a>0&&a<=500)){amount.setError("Importo non valido");return;}
            int km=-1;String rawRange=range.getText().toString().trim();
            if(!rawRange.isEmpty()){try{km=Integer.parseInt(rawRange);}catch(Exception e){km=-1;}if(km<0||km>3000){range.setError("Inserisci da 0 a 3000 km");return;}}
            if(c>0)Prefs.setTankCapacity(MainActivity.this,c);
            Prefs.setFillLevel(MainActivity.this,level);Prefs.setManualRange(MainActivity.this,km);
            if(levelOnly){if(confirmedOdo>=0)DashboardMemory.save(MainActivity.this,confirmedOdo);if(rememberRegion!=null&&rememberRegion.isChecked()&&pendingRegion!=null)DashboardMemory.saveCalibration(MainActivity.this,Prefs.fuel(MainActivity.this),pendingRegion);dialog.dismiss();render();return;}
            if(!full&&Math.abs(a-Prefs.budget(MainActivity.this))>.005){Prefs.setManualEuros(MainActivity.this,a);Prefs.setAuto(MainActivity.this,false);}
            fullTank=full;fullTankProfile=full?profile:"";
            dialog.dismiss();render();
        }
        void failure(String reason){photoPending=false;reading=false;photoMessage.setVisibility(View.VISIBLE);photoMessage.setText(reason+" Riprova con Fotocamera o Galleria, oppure usa il cursore.");update();}
        void choose(int percent){if(level!=percent){level=percent;range.setText("");}changing=true;slider.setProgress(percent);changing=false;photoMessage.setText("Stima "+percent+"% · verifica e correggi se necessario.");update();}
        void showPhoto(android.graphics.Bitmap original){
            photoPending=false;if(scan!=null)scan.interrupt();final int generation=++scanGeneration;
            pendingRegion=null;rememberRegion=null;odoCheck=null;odoValue=null;odoStatus=null;textCard=null;usePhotoRange=null;ocrReading=false;slider.setEnabled(true);
            float ratio=Math.min(1f,1200f/Math.max(original.getWidth(),original.getHeight()));
            picture=ratio<1?android.graphics.Bitmap.createScaledBitmap(original,Math.max(1,Math.round(original.getWidth()*ratio)),Math.max(1,Math.round(original.getHeight()*ratio)),true):original;
            final android.graphics.Bitmap image=picture;
            photoPanel.removeAllViews();photoPanel.setVisibility(View.VISIBLE);photoMessage.setVisibility(View.VISIBLE);photoMessage.setText("Analisi della foto…");rotate.setVisibility(View.VISIBLE);
            final int selectedFuel=Prefs.fuel(MainActivity.this);
            final String selectedModel=Prefs.carModel(MainActivity.this);
            dualPhoto=levelOnly&&selectedModel.toLowerCase(java.util.Locale.ROOT).contains("qubo")&&Prefs.supportsFuel(MainActivity.this,0)&&Prefs.supportsFuel(MainActivity.this,3);
            if(dualPhoto){showDualPhoto(image,original,generation,selectedFuel);return;}
            final DashboardVision.Kind kind=DashboardVision.kind(selectedModel,selectedFuel);
            final GaugeSelection preview=new GaugeSelection(MainActivity.this,image,kind,new GaugeSelection.Listener(){public void onEstimate(int percent){choose(percent);if(kind==DashboardVision.Kind.CNG_STEPS)photoMessage.setText("CNG: "+(percent/25)+"/4 tacche · stima indicativa. "+(percent<=25?"Possibile riserva: verifica prima di confermare.":"Verifica prima di confermare."));}public void onHint(String text){photoMessage.setText(text);}public void onRegion(GaugeReader.Hit hit){if(kind==DashboardVision.Kind.HORIZONTAL&&levelOnly)rememberHit(hit,image);}});
            photoPanel.addView(preview,new LinearLayout.LayoutParams(-1,Ui.dp(MainActivity.this,230)));
            final Button aiGauge=Ui.button(MainActivity.this,"Visione avanzata offline · leggi indicatore",Ui.OUTLINED);
            aiGauge.setVisibility(com.mdovideo.localai.LocalAi.ready(MainActivity.this)?android.view.View.VISIBLE:android.view.View.GONE);
            aiGauge.setEnabled(false);
            aiGauge.setOnClickListener(v->{
                if(!com.mdovideo.localai.LocalAi.ready(MainActivity.this)){photoMessage.setText("Visione avanzata non installata. Usa la lettura locale o seleziona manualmente il livello. Nessun download necessario.");return;}
                aiGauge.setEnabled(false);photoMessage.setText("AI Vision: analisi locale in corso…");
                final String model=selectedModel;
                final String fuelName=Fuel.NAMES[selectedFuel];
                new Thread(()->{
                    String answer;
                    try{
                        answer=com.mdovideo.localai.LocalAi.ask(MainActivity.this,"Analizza SOLO l'indicatore carburante "+fuelName+" del veicolo "+model+". Non confonderlo con temperatura, autonomia o altro carburante. Se leggibile rispondi soltanto con un intero da 0 a 100 per la percentuale approssimativa. Se incerto rispondi NON_LEGGIBILE. Non inventare.",image);
                    }catch(Exception|LinkageError e){answer="NON_LEGGIBILE";}
                    final String result=answer.trim();
                    ui.post(()->{
                        if(!dialog.isShowing()||isDestroyed()||generation!=scanGeneration)return;
                        aiGauge.setEnabled(true);
                        if(result.matches("(?:100|[0-9]{1,2})")){
                            int value=Integer.parseInt(result);
                            if(kind==DashboardVision.Kind.CNG_STEPS&&value%25!=0){photoMessage.setText("Stima AI non coerente con le quattro tacche CNG. Indica manualmente.");return;}
                            choose(value);photoMessage.setText("AI Vision: stima "+value+"%. Controlla la foto e conferma manualmente.");
                        }else photoMessage.setText("AI Vision: indicatore non leggibile. Nessun valore salvato.");
                    });
                },"gauge-local-ai").start();
            });photoPanel.addView(aiGauge,Ui.wide(MainActivity.this,6));
            final Button manual=Ui.button(MainActivity.this,kind==DashboardVision.Kind.CNG_STEPS?"Indica tacche CNG":kind==DashboardVision.Kind.ANALOG?"Leggi lancetta sulla foto":"Seleziona barra nella foto",Ui.OUTLINED);
            manual.setEnabled(false);manual.setOnClickListener(v->{
                if(kind==DashboardVision.Kind.CNG_STEPS)new AlertDialog.Builder(MainActivity.this).setTitle("Tacche CNG accese").setItems(new String[]{"0 di 4","1 di 4 · possibile riserva","2 di 4","3 di 4","4 di 4"},(d,n)->{choose(n*25);photoMessage.setText("CNG: "+n+"/4 tacche · stima indicativa. "+(n<=1?"Possibile riserva: verifica prima di confermare.":"Verifica prima di confermare."));}).setNegativeButton("Annulla",null).show();
                else{pendingRegion=null;if(rememberRegion!=null){rememberRegion.setChecked(false);rememberRegion.setEnabled(false);}preview.startManual();}
            });photoPanel.addView(manual,Ui.wide(MainActivity.this,6));
            final GaugeCalibration learned=levelOnly&&kind==DashboardVision.Kind.HORIZONTAL?DashboardMemory.load(MainActivity.this,selectedFuel):null;
            if(levelOnly&&kind==DashboardVision.Kind.HORIZONTAL){
                rememberRegion=new android.widget.CheckBox(MainActivity.this);rememberRegion.setText("Ricorda posizione indicatore per questa auto");rememberRegion.setTextColor(Ui.TEXT);rememberRegion.setEnabled(false);photoPanel.addView(rememberRegion,Ui.wide(MainActivity.this,4));
                if(learned!=null){Button reset=Ui.button(MainActivity.this,"Dimentica calibrazione",Ui.TEXT_ONLY);reset.setOnClickListener(v->{DashboardMemory.clearCalibration(MainActivity.this,selectedFuel);pendingRegion=null;rememberRegion.setChecked(false);rememberRegion.setEnabled(false);reset.setVisibility(View.GONE);});photoPanel.addView(reset);}
            }
            if(levelOnly)preparePhotoText();
            reading=true;update();
            final boolean panda=selectedFuel==0&&selectedModel.toLowerCase(java.util.Locale.ROOT).contains("fiat panda");
            scan=new Thread(new Runnable(){public void run(){
                java.util.List<GaugeReader.Hit> found;boolean paired=false;
                try{int w=image.getWidth(),h=image.getHeight();int[] rgb=new int[w*h];image.getPixels(rgb,0,w,0,0,w,h);
                    if(kind==DashboardVision.Kind.CNG_STEPS){
                        DashboardVision.Reading result=DashboardVision.cng(rgb,w,h);
                        found=new java.util.ArrayList<GaugeReader.Hit>();
                        if(result!=null)found.add(new GaugeReader.Hit(result.left,result.top,result.right,result.bottom,result.percent,0,result.quality));
                    }else if(kind==DashboardVision.Kind.ANALOG){
                        NeedleVision.Result result=DashboardVision.petrol(rgb,w,h);found=new java.util.ArrayList<GaugeReader.Hit>();
                        if(result!=null)found.add(new GaugeReader.Hit(result.left,result.top,result.right,result.bottom,result.percent,0,result.quality));
                    }
                    else{found=GaugeReader.warmPair(rgb,w,h);paired=!found.isEmpty();if(!paired)found=GaugeReader.detect(rgb,w,h);}
                }
                catch(RuntimeException e){found=new java.util.ArrayList<GaugeReader.Hit>();paired=false;}
                final java.util.List<GaugeReader.Hit> hits=found;
                final boolean suggestLower=paired&&panda;
                final GaugeReader.Hit remembered=learned==null?null:learned.match(hits,image.getWidth(),image.getHeight());
                ui.post(new Runnable(){public void run(){
                    if(!dialog.isShowing()||isDestroyed()||generation!=scanGeneration)return;
                    reading=false;preview.setHits(hits);manual.setEnabled(true);aiGauge.setEnabled(com.mdovideo.localai.LocalAi.ready(MainActivity.this));
                    if(kind==DashboardVision.Kind.CNG_STEPS){
                        if(hits.isEmpty()){photoMessage.setText("Lettura CNG non riuscita: il valore precedente non è stato aggiornato. Fotografa più da vicino il display originale oppure indica le tacche accese.");update();}
                        else{int percent=hits.get(0).percent;choose(percent);photoMessage.setText("CNG: "+(percent/25)+"/4 tacche · stima indicativa. "+(percent<=25?"Possibile riserva: verifica prima di confermare.":"Verifica prima di confermare."));}
                    }else if(hits.isEmpty()){preview.startManual();update();}
                    else if(kind==DashboardVision.Kind.ANALOG){choose(hits.get(0).percent);photoMessage.setText("Benzina: stima dalla lancetta. Verifica prima di confermare.");}
                    else if(remembered!=null){choose(remembered.percent);rememberHit(remembered,image);photoMessage.setText("Indicatore compatibile con la posizione ricordata: "+remembered.percent+"%. Verifica prima di confermare.");}
                    else if(suggestLower){choose(hits.get(0).percent);rememberHit(hits.get(0),image);photoMessage.setText("Stima provvisoria "+hits.get(0).percent+"% dalla barra inferiore. Verifica che sia il carburante prima di confermare.");}
                    else{photoMessage.setText("Tocca la barra del carburante, non quella della temperatura. Usa due dita per lo zoom.");update();}
                }});
                if(levelOnly)readPhotoText(original,generation);
            }});scan.start();
        }
        void applyDual(int fuel,int value,int selected,TextView status,String source){
            if(value<0||value>100)return;
            if(fuel==selected){choose(value);primaryCheck.setChecked(true);}
            else{otherLevel=value;otherSlider.setProgress(value);otherValue.setText(value+"%");otherCheck.setChecked(true);}
            status.setText(source);update();
        }
        void showDualPhoto(final android.graphics.Bitmap image,final android.graphics.Bitmap original,final int generation,final int selected){
            otherFuel=selected==0?3:0;otherLevel=Prefs.fillLevelFor(MainActivity.this,otherFuel);
            final TextView petrolState=Ui.text(MainActivity.this,"In analisi…",13,Ui.MUTED),cngState=Ui.text(MainActivity.this,"In analisi…",13,Ui.MUTED);
            final GaugeSelection preview=new GaugeSelection(MainActivity.this,image,DashboardVision.Kind.ANALOG,new GaugeSelection.Listener(){
                public void onEstimate(int percent){applyDual(0,percent,selected,petrolState,"Stima guidata · "+percent+"%");photoMessage.setText("Verifica i due livelli prima di confermare.");}
                public void onHint(String text){photoMessage.setText(text);}
            });
            photoPanel.addView(preview,new LinearLayout.LayoutParams(-1,Ui.dp(MainActivity.this,250)));
            primaryCheck=new android.widget.CheckBox(MainActivity.this);primaryCheck.setText("Aggiorna "+Fuel.NAMES[selected]+" (cursore sopra la foto)");primaryCheck.setTextColor(Ui.TEXT);
            otherCheck=new android.widget.CheckBox(MainActivity.this);otherCheck.setText("Aggiorna "+Fuel.NAMES[otherFuel]);otherCheck.setTextColor(Ui.TEXT);
            LinearLayout primaryCard=Ui.card(MainActivity.this);primaryCard.addView(primaryCheck);primaryCard.addView(selected==0?petrolState:cngState);photoPanel.addView(primaryCard,Ui.wide(MainActivity.this,8));
            LinearLayout otherCard=Ui.card(MainActivity.this);otherCard.addView(otherCheck);otherCard.addView(selected==0?cngState:petrolState);
            otherValue=Ui.heading(MainActivity.this,otherLevel<0?"—":otherLevel+"%",18);otherCard.addView(otherValue,Ui.wide(MainActivity.this,4));
            otherSlider=new android.widget.SeekBar(MainActivity.this);otherSlider.setMax(100);otherSlider.setProgress(otherLevel<0?50:otherLevel);otherCard.addView(otherSlider);photoPanel.addView(otherCard,Ui.wide(MainActivity.this,8));
            primaryCheck.setOnCheckedChangeListener((b,checked)->update());otherCheck.setOnCheckedChangeListener((b,checked)->update());
            otherSlider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(android.widget.SeekBar b,int n,boolean user){if(user){otherLevel=n;otherValue.setText(n+"%");otherCheck.setChecked(true);(otherFuel==0?petrolState:cngState).setText("Valore manuale");update();}}
                public void onStartTrackingTouch(android.widget.SeekBar b){} public void onStopTrackingTouch(android.widget.SeekBar b){}
            });
            Button needle=Ui.button(MainActivity.this,"Correggi lancetta benzina",Ui.OUTLINED),gas=Ui.button(MainActivity.this,"Indica tacche CNG",Ui.OUTLINED);
            needle.setOnClickListener(v->preview.startManual());
            gas.setOnClickListener(v->new AlertDialog.Builder(MainActivity.this).setTitle("Tacche CNG accese").setItems(new String[]{"0 di 4","1 di 4 · possibile riserva","2 di 4","3 di 4","4 di 4"},(d,n)->applyDual(3,n*25,selected,cngState,n+"/4 tacche · "+(n<=1?"possibile riserva":"valore indicativo"))).setNegativeButton("Annulla",null).show());
            photoPanel.addView(needle,Ui.wide(MainActivity.this,8));photoPanel.addView(gas,Ui.wide(MainActivity.this,4));
            preparePhotoText();
            reading=true;primaryCheck.setEnabled(false);otherCheck.setEnabled(false);otherSlider.setEnabled(false);slider.setEnabled(false);needle.setEnabled(false);gas.setEnabled(false);update();
            scan=new Thread(()->{
                NeedleVision.Result p=null;DashboardVision.Reading c=null;
                try{int w=image.getWidth(),h=image.getHeight();int[] rgb=new int[w*h];image.getPixels(rgb,0,w,0,0,w,h);p=DashboardVision.petrol(rgb,w,h);c=DashboardVision.cng(rgb,w,h);}catch(RuntimeException e){android.util.Log.w("Rifornimento","Lettura doppia",e);}
                final NeedleVision.Result petrol=p;final DashboardVision.Reading cng=c;
                ui.post(()->{
                    if(!dialog.isShowing()||isDestroyed()||generation!=scanGeneration)return;
                    reading=false;primaryCheck.setEnabled(true);otherCheck.setEnabled(true);otherSlider.setEnabled(true);slider.setEnabled(true);needle.setEnabled(true);gas.setEnabled(true);
                    java.util.List<GaugeReader.Hit> hits=new java.util.ArrayList<>();java.util.List<String> labels=new java.util.ArrayList<>();
                    if(petrol!=null){hits.add(new GaugeReader.Hit(petrol.left,petrol.top,petrol.right,petrol.bottom,petrol.percent,0,petrol.quality));labels.add("Benzina");applyDual(0,petrol.percent,selected,petrolState,"Lancetta · stima "+petrol.percent+"%");}else petrolState.setText("Non riconosciuta · livello precedente conservato");
                    if(cng!=null){hits.add(new GaugeReader.Hit(cng.left,cng.top,cng.right,cng.bottom,cng.percent,0,cng.quality));labels.add("Metano");applyDual(3,cng.percent,selected,cngState,cng.segments+"/4 tacche · "+(cng.segments<=1?"possibile riserva":"stima indicativa"));}else cngState.setText("Non riconosciuto · livello precedente conservato");
                    preview.setNamedHits(hits,labels);photoMessage.setText("Controlla le stime. Verranno salvati solo i dati selezionati.");update();
                });
                readPhotoText(original,generation);
            });scan.start();
        }
        void rememberHit(GaugeReader.Hit hit,android.graphics.Bitmap image){
            if(rememberRegion==null)return;
            GaugeCalibration c=GaugeCalibration.from(hit,image.getWidth(),image.getHeight());
            if(c==null||!c.valid())return;pendingRegion=c;rememberRegion.setEnabled(true);rememberRegion.setChecked(true);
        }
        void preparePhotoText(){
            ocrReading=true;
            textCard=Ui.card(MainActivity.this);textCard.addView(Ui.heading(MainActivity.this,"Dati del cruscotto",17));
            odoStatus=Ui.text(MainActivity.this,"Lettura chilometraggio e autonomia in corso…",13,Ui.MUTED);textCard.addView(odoStatus,Ui.wide(MainActivity.this,6));
            odoValue=new EditText(MainActivity.this);odoValue.setInputType(InputType.TYPE_CLASS_NUMBER);odoValue.setSingleLine(true);odoValue.setHint("Km totali");
            textCard.addView(Ui.field(MainActivity.this,"Contachilometri totale",odoValue,null),Ui.wide(MainActivity.this,8));
            odoCheck=new android.widget.CheckBox(MainActivity.this);odoCheck.setText("Salva come chilometraggio attuale");odoCheck.setTextColor(Ui.TEXT);odoCheck.setEnabled(false);odoValue.setEnabled(false);textCard.addView(odoCheck);
            odoCheck.setOnCheckedChangeListener((b,checked)->update());
            usePhotoRange=Ui.button(MainActivity.this,"Usa autonomia letta",Ui.OUTLINED);usePhotoRange.setVisibility(View.GONE);textCard.addView(usePhotoRange,Ui.wide(MainActivity.this,4));
            photoPanel.addView(textCard,Ui.wide(MainActivity.this,10));
        }
        int validatePhotoOdo(){
            if(odoCheck==null||!odoCheck.isChecked())return -1;
            try{int n=Integer.parseInt(odoValue.getText().toString().trim());if(n<0||n>3000000)throw new NumberFormatException();
                if(n<DashboardMemory.minimum(MainActivity.this)){odoValue.setError("Inferiore all'ultima lettura nota. Correggi o deseleziona.");return -2;}return n;
            }catch(NumberFormatException ex){odoValue.setError("Inserisci un chilometraggio valido");return -2;}
        }
        void readPhotoText(android.graphics.Bitmap image,int generation){
            String raw="";
            try{if(!Thread.currentThread().isInterrupted()){raw=ReceiptOcr.read(MainActivity.this,image,11);if(OdometerReader.parse(raw).candidates.isEmpty()&&!Thread.currentThread().isInterrupted()){String retry=ReceiptOcr.read(MainActivity.this,image,6);if(!OdometerReader.parse(retry).candidates.isEmpty()||OdometerReader.range(retry)>=0)raw=retry;}}}catch(Exception|LinkageError ex){android.util.Log.w("Rifornimento","Dashboard OCR",ex);}
            if(!Thread.currentThread().isInterrupted()&&OdometerReader.parse(raw).candidates.isEmpty()&&com.mdovideo.localai.LocalAi.ready(MainActivity.this)){try{String ai=com.mdovideo.localai.LocalAi.ask(MainActivity.this,"Trascrivi solo contachilometri totale e autonomia visibili nella foto: contachilometri: numero km; autonomia: numero km. Non confondere parziale e totale, non inventare.",image);if(!OdometerReader.parse(ai).candidates.isEmpty())raw=ai;}catch(Exception|LinkageError ignored){}}
            final OdometerReader.Result od=OdometerReader.parse(raw);final int autonomy=OdometerReader.range(raw);
            ui.post(()->{
                if(!dialog.isShowing()||isDestroyed()||generation!=scanGeneration||!fillProfile().equals(profile)||textCard==null)return;
                ocrReading=false;odoValue.setEnabled(true);odoCheck.setEnabled(true);
                if(od.unique()>=0){odoValue.setText(Integer.toString(od.unique()));odoStatus.setText(od.explicit?"Km totali rilevati. Controlla la foto e conferma.":"Valore in km rilevato. Verifica che sia il totale, non autonomia o parziale.");}
                else odoStatus.setText(od.candidates.isEmpty()?"Chilometraggio non riconosciuto. Puoi inserirlo a mano.":"Più valori in km: "+od.candidates+". Inserisci il totale corretto.");
                if(autonomy>=0){if(Prefs.supportedFuels(MainActivity.this).length==1){usePhotoRange.setText("Usa autonomia letta · "+autonomy+" km");usePhotoRange.setVisibility(View.VISIBLE);usePhotoRange.setOnClickListener(v->{range.setText(Integer.toString(autonomy));if(dualPhoto&&primaryCheck!=null)primaryCheck.setChecked(true);});}else odoStatus.append("\nAutonomia rilevata: "+autonomy+" km (carburante non identificato; non applicata).");}
                update();
            });
        }
    }

    private void openGaugePhoto(final boolean full,final boolean gallery){
        gaugeFull=full;gaugeProfile=fillProfile();
        try{
            Intent intent;
            if(gallery){intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);intent.setType("image/*");intent.addCategory(Intent.CATEGORY_OPENABLE);}
            else{
                GaugePhotoProvider.file(this).delete();
                intent=new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
                intent.putExtra(android.provider.MediaStore.EXTRA_OUTPUT,GaugePhotoProvider.URI);
                intent.setClipData(android.content.ClipData.newRawUri("Foto indicatore",GaugePhotoProvider.URI));
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            }
            startActivityForResult(intent,gallery?GAUGE_GALLERY:GAUGE_CAMERA);
        }catch(Exception e){if(fuelEditor!=null)fuelEditor.failure("Fotocamera o galleria non disponibile.");}
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);out.putBoolean("gaugeFull",gaugeFull);out.putString("gaugeProfile",gaugeProfile);out.putBoolean("fullTank",fullTank);out.putString("fullTankProfile",fullTankProfile);if(fuelEditor!=null)out.putBundle("fuelDraft",fuelEditor.draft());
    }
    @Override protected void onActivityResult(int request,int result,Intent intent){
        super.onActivityResult(request,result,intent);
        if(request!=GAUGE_CAMERA&&request!=GAUGE_GALLERY)return;
        final boolean full=gaugeFull;
        if(request==GAUGE_CAMERA)revokeUriPermission(GaugePhotoProvider.URI,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if(!fillProfile().equals(gaugeProfile)){GaugePhotoProvider.file(this).delete();return;}
        if(fuelEditor==null){showFuelEditor(restoredFuelDraft);restoredFuelDraft=null;}
        if(result!=RESULT_OK){GaugePhotoProvider.file(this).delete();if(fuelEditor!=null){fuelEditor.photoPending=false;fuelEditor.update();}return;}
        final FuelEditor target=fuelEditor;
        if(target==null){GaugePhotoProvider.file(this).delete();return;}
        final Uri uri=request==GAUGE_CAMERA?GaugePhotoProvider.URI:intent==null?null:intent.getData();
        final boolean camera=request==GAUGE_CAMERA;
        new Thread(new Runnable(){public void run(){
            android.graphics.Bitmap decoded=null;
            try{
                if(uri!=null){
                    android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();o.inJustDecodeBounds=true;
                    java.io.InputStream in=getContentResolver().openInputStream(uri);
                    try{android.graphics.BitmapFactory.decodeStream(in,null,o);}finally{if(in!=null)in.close();}
                    o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>2200)o.inSampleSize*=2;
                    o.inJustDecodeBounds=false;in=getContentResolver().openInputStream(uri);
                    try{decoded=android.graphics.BitmapFactory.decodeStream(in,null,o);}finally{if(in!=null)in.close();}
                }
                if(decoded!=null&&camera){
                    android.media.ExifInterface exif=new android.media.ExifInterface(GaugePhotoProvider.file(MainActivity.this).getAbsolutePath());
                    int orientation=exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1);
                    int angle=orientation==6?90:orientation==3?180:orientation==8?270:0;
                    if(angle!=0){android.graphics.Matrix matrix=new android.graphics.Matrix();matrix.postRotate(angle);decoded=android.graphics.Bitmap.createBitmap(decoded,0,0,decoded.getWidth(),decoded.getHeight(),matrix,true);}
                }
            }catch(Exception ignored){}
            finally{if(camera)GaugePhotoProvider.file(MainActivity.this).delete();}
            final android.graphics.Bitmap photo=decoded;
            ui.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed()||fuelEditor!=target||!target.dialog.isShowing())return;if(photo==null)target.failure("Non riesco ad aprire la fotografia.");else target.showPhoto(photo);}});
        }}).start();
    }
    private void changeFuel(int fuel){VehicleParameters.changeFuel(this,fuel,()->{visibleOthers=20;visibleMissing=10;render();});}
    private void render() {
        FuelWidgets.redraw(this);
        if (!Prefs.setupDone(this)) {
            welcome();
            return;
        }
        final int oldScroll = dashboardScroll == null ? 0 : dashboardScroll.getScrollY();
        Ui.Page page = Ui.page(this, comparisonPage?"Distributori":"Rifornimento", comparisonPage);
        final android.widget.ScrollView scroll = (android.widget.ScrollView) page.content.getParent();
        dashboardScroll = scroll;
        installPullIndicator(page);
        if (oldScroll > 0) scroll.post(new Runnable(){public void run(){if(dashboardScroll == scroll) scroll.scrollTo(0,oldScroll);}});
        if(!comparisonPage){renderDashboard(page);return;}
        LinearLayout[] panes=Ui.split(page.content,.42f);
        LinearLayout col=panes[0],resultPane=panes[1];
        final int carFuel=Math.max(0,Math.min(Fuel.NAMES.length-1,Prefs.fuel(this))),carMode=Prefs.mode(this);
        addRefreshStatus(col);

        Updater.Info available=UpdateJob.available(this);if(available!=null)update=available;
        if(update!=null&&!Updater.newer(update.version,Updater.installed(this)))update=null;
        if (update != null) {
            LinearLayout.LayoutParams ulp = Ui.wide(this, 0);
            ulp.bottomMargin = Ui.dp(this, 12);
            col.addView(updateCard(), ulp);
        }

        if (data == null) {
            if (!loading&&!locating&&!pricesRefreshing) {
                Button retry = Ui.button(this, denied ? "Apri impostazioni app" : latestFix==null?"Riprova posizione":"Riprova prezzi", Ui.FILLED);
                retry.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        if (denied) {
                            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:" + getPackageName())));
                        }else if(latestFix==null)start(true);
                        else refreshPrices(true);
                    }
                });
                col.addView(retry, Ui.wide(this, 16));
            }
            addRefuelButton(page);
            return;
        }

        final double budget=Prefs.budget(this);
        final double carReference=Fuel.referencePrice(data,carFuel);
        final double personalQty=Fuel.comparisonQuantity(budget,carReference,Prefs.tankCapacity(this),Prefs.fillLevel(this),isFullTank());
        final double cons=Prefs.consumption(this);
        final boolean personalAvailable=!Fuel.priceOnlyRequired(personalQty,cons);
        final boolean priceOnly=browsePrices||!personalAvailable;
        final int fuel=priceOnly&&browseFuel>=0?browseFuel:carFuel;
        final int mode=priceOnly&&browseMode>=0?browseMode:carMode;
        if(lastPosition!=null)FuelWidgets.snapshot(this,data,lastPosition,personalQty,cons,isFullTank());

        LinearLayout browseTabs=Ui.row(this);
        TextView mine=Ui.chip(this,"Per la mia auto",!priceOnly);
        mine.setEnabled(personalAvailable);mine.setAlpha(personalAvailable?1f:.55f);
        mine.setOnClickListener(v->{browsePrices=false;visibleOthers=20;visibleMissing=10;render();});
        browseTabs.addView(mine,new LinearLayout.LayoutParams(0,-2,1));
        TextView prices=Ui.chip(this,"Solo prezzi",priceOnly);
        prices.setOnClickListener(v->{browsePrices=true;visibleOthers=20;visibleMissing=10;render();});
        LinearLayout.LayoutParams priceTab=new LinearLayout.LayoutParams(0,-2,1);priceTab.leftMargin=Ui.dp(this,6);browseTabs.addView(prices,priceTab);
        col.addView(browseTabs,Ui.wide(this,4));
        if(priceOnly){
            String reason=Prefs.fillLevel(this)==100?"Serbatoio pieno. ":"";
            col.addView(Ui.text(this,reason+"Consulta i prezzi anche per un'altra auto, senza modificare il Garage.",13,Ui.MUTED),Ui.wide(this,4));
        }else col.addView(Ui.text(this,Ui.shortVehicle(Prefs.carModel(this)),14,Ui.MUTED),Ui.wide(this,4));
        LinearLayout filters=Ui.row(this);
        double[] stats=Fuel.zoneStats(data,fuel,mode);
        TextView fuelSelect=Ui.chip(this,Fuel.NAMES[fuel]+" ▾",true);
        fuelSelect.setPadding(Ui.dp(this,4),0,Ui.dp(this,4),0);
        fuelSelect.setOnClickListener(new View.OnClickListener(){public void onClick(View w){
            if(priceOnly)Ui.choiceSheet(MainActivity.this,"Carburante da cercare",null,Fuel.NAMES,null,null,fuel,(d,n)->{if(n>=0&&n<Fuel.NAMES.length)chooseBrowseFuel(n);});
            else VehicleParameters.chooseFuel(MainActivity.this,()->{visibleOthers=20;visibleMissing=10;render();});
        }});
        fuelSelect.setMinHeight(Ui.dp(this,48));fuelSelect.setPadding(Ui.dp(this,14),0,Ui.dp(this,14),0);
        filters.addView(fuelSelect,new LinearLayout.LayoutParams(-2,-2));
        if(fuel<2){
            TextView modeSelect=Ui.chip(this,Fuel.modeName(mode)+" ▾",false);
            modeSelect.setPadding(Ui.dp(this,4),0,Ui.dp(this,4),0);
            modeSelect.setOnClickListener(new View.OnClickListener(){public void onClick(View w){
                final int[] choices={Fuel.AUTO,Fuel.SELF,Fuel.FULL};
                Ui.choiceSheet(MainActivity.this,"Modalità di rifornimento",null,new String[]{"Automatico","Self","Servito"},null,null,mode==Fuel.AUTO?0:mode==Fuel.SELF?1:2,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){if(n>=0&&n<choices.length){if(priceOnly){browsePrices=true;browseMode=choices[n];}else Prefs.setMode(MainActivity.this,choices[n]);visibleOthers=20;visibleMissing=10;render();}}});
            }});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.leftMargin=Ui.dp(this,6);filters.addView(modeSelect,lp);
        }
        col.addView(filters,Ui.wide(this,4));
        TextView averages=Ui.text(this,"Media zona: "+(stats[2]>0?Fuel.p3(stats[0])+" "+Fuel.UNITS[fuel]:"—")+(averagesExpanded?" ▴":" ▾"),12,Ui.MUTED);
        averages.setMinHeight(Ui.dp(this,32));averages.setGravity(Gravity.CENTER_VERTICAL);averages.setFocusable(true);
        averages.setOnClickListener(new View.OnClickListener(){public void onClick(View w){averagesExpanded=!averagesExpanded;render();}});
        col.addView(averages);
        if(averagesExpanded){
            LinearLayout row=Ui.row(this);
            for(int f=0;f<4;f++){
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(f>0)lp.leftMargin=Ui.dp(this,3);
                row.addView(fuelCard(f,f==fuel,Fuel.zoneStats(data,f,mode),priceOnly),lp);
            }
            col.addView(row,Ui.wide(this,2));
            col.addView(Ui.text(this,"€/L · Metano €/kg",11,Ui.MUTED));
        }

        if(priceOnly){
            if(!(cons>0)){Button configure=Ui.button(this,"Imposta consumo per confrontare i costi della mia auto",Ui.TEXT_ONLY);configure.setOnClickListener(v->VehicleParameters.consumption(this,()->render()));col.addView(configure,Ui.wide(this,4));}
            addPriceResults(resultPane,fuel,mode);
            addRefuelButton(page);
            return;
        }
        double reference=carReference;
        double litres=personalQty;
        LinearLayout controls=Ui.row(this);
        TextView basis=Ui.text(this,isFullTank()?"Fai il pieno ▾":"Budget "+Fuel.e2(budget)+" €  ▾",13,Ui.ON_SECONDARY_CONTAINER);
        basis.setGravity(Gravity.CENTER);basis.setMinHeight(Ui.dp(this,44));
        basis.setPadding(Ui.dp(this,8),0,Ui.dp(this,8),0);
        basis.setBackground(Ui.ripple(Ui.shape(this,Ui.SECONDARY_CONTAINER,14),Ui.shape(this,Color.WHITE,14)));
        basis.setOnClickListener(new View.OnClickListener(){public void onClick(View w){budgetDialog();}});
        controls.addView(basis,new LinearLayout.LayoutParams(-2,-2));
        LinearLayout quantity=Ui.column(this);
        quantity.setGravity(Gravity.CENTER);
        quantity.setMinimumHeight(Ui.dp(this,44));
        TextView amount=Ui.text(this,"≈ "+litresText(litres)+(fuel==3?" kg":" L"),15,Ui.TEXT);
        amount.setGravity(Gravity.CENTER);amount.setTypeface(Ui.medium());
        quantity.addView(amount,new LinearLayout.LayoutParams(-1,-2));
        TextView quantityLabel=Ui.text(this,isFullTank()?"Pieno stimato · "+Fuel.e2(litres*reference)+" €":Prefs.tankCapacity(this)>0&&litres+0.001<budget/reference?"Limitato al serbatoio":"Quantità di confronto",11,Ui.MUTED);
        quantityLabel.setGravity(Gravity.CENTER);quantity.addView(quantityLabel,new LinearLayout.LayoutParams(-1,-2));
        controls.addView(quantity,new LinearLayout.LayoutParams(0,-2,1));
        col.addView(controls,Ui.wide(this,4));
        double maxBudget=Fuel.maxPumpBudget(Prefs.tankCapacity(this),Prefs.fillLevel(this),reference);
        if(!isFullTank()&&maxBudget>=0&&budget>maxBudget+.005){
            TextView limit=Ui.text(this,"Budget oltre il pieno · max stimato "+Fuel.e2(maxBudget)+" € ("+litresText(litres)+(fuel==3?" kg":" L")+") ▾",12,Ui.WARNING);
            limit.setMinHeight(Ui.dp(this,32));limit.setGravity(Gravity.CENTER_VERTICAL);limit.setOnClickListener(new View.OnClickListener(){public void onClick(View w){budgetDialog();}});col.addView(limit,Ui.wide(this,2));
        }
        addResults(resultPane,fuel,mode,litres,cons);
        addRefuelButton(page);
    }

    private boolean dashboardWide;
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);
        if(!comparisonPage&&Prefs.setupDone(this)&&dashboardWide!=Ui.wideTablet(this))render();
    }
    private LinearLayout obdStatusLine(String id){
        ObdStatus.Dashboard status=ObdAutoService.dashboardStatus(this,id);
        LinearLayout line=Ui.row(this);
        line.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        line.addView(Ui.text(this,"OBD "+status.label,12,Ui.MUTED),new LinearLayout.LayoutParams(-2,-2));
        View dot=new View(this);
        GradientDrawable circle=new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        int color;
        switch(status){
            case CONNECTED:color=Color.parseColor(Ui.light?"#238344":"#43D66B");break;
            case DISCONNECTED:color=Color.parseColor(Ui.light?"#C62828":"#FF5252");break;
            case CONNECTING:color=Color.parseColor(Ui.light?"#A45D00":"#FFB74D");break;
            default:color=Color.parseColor(Ui.light?"#68716B":"#909994");break;
        }
        circle.setColor(color);dot.setBackground(circle);
        dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams dotParams=new LinearLayout.LayoutParams(Ui.dp(this,8),Ui.dp(this,8));
        dotParams.setMarginStart(Ui.dp(this,6));line.addView(dot,dotParams);
        if(status==ObdStatus.Dashboard.CONNECTING){
            android.animation.ObjectAnimator pulse=android.animation.ObjectAnimator.ofFloat(dot,View.ALPHA,1f,.35f);
            pulse.setDuration(650);pulse.setRepeatMode(android.animation.ValueAnimator.REVERSE);
            pulse.setRepeatCount(android.animation.ValueAnimator.INFINITE);
            dot.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                public void onViewAttachedToWindow(View v){pulse.start();}
                public void onViewDetachedFromWindow(View v){pulse.cancel();v.setAlpha(1f);}
            });
        }
        line.setFocusable(true);line.setContentDescription("OBD "+status.label);
        line.setOnClickListener(v->startActivity(new Intent(this,ObdActivity.class)));
        return line;
    }
    private void renderDashboard(Ui.Page page){
        dashboardWide=Ui.wideTablet(this);
        if(dashboardWide){renderWideDashboard(page);return;}
        LinearLayout c=page.content;
        int fuel=Prefs.fuel(this),mode=Prefs.mode(this);
        int[] fuels=Prefs.supportedFuels(this);
        boolean dual=fuels.length>1;
        int range=dual?Prefs.combinedRange(this):Prefs.rangeKm(this);
        int[] levels=new int[fuels.length],ranges=new int[fuels.length];String[] labels=new String[fuels.length];
        for(int i=0;i<fuels.length;i++){levels[i]=Prefs.fillLevelFor(this,fuels[i]);ranges[i]=Prefs.rangeFor(this,fuels[i]);labels[i]=Fuel.NAMES[fuels[i]];}
        String display=range<0?"— km":(dual&&!Prefs.completeRange(this)?"≥ ":"")+range+" km";
        c.addView(FluidCompose.hero(this,display,labels,levels,ranges,()->levelDialog(),index->{
            if(fuels[index]==Prefs.fuel(this))levelDialog();else VehicleParameters.pickLevel(this,fuels[index],()->render());
        }),Ui.wide(this,0));
        c.addView(obdStatusLine(Garage.active(this)),Ui.wide(this,6));
        if(!dual&&!ObdAutoService.address(this,Garage.active(this)).isEmpty())c.addView(Ui.text(this,Prefs.rangeSource(this,fuel),12,Ui.MUTED),Ui.wide(this,3));
        if(dual&&!Prefs.completeRange(this))c.addView(Ui.text(this,"Autonomia parziale: verifica i serbatoi nel Garage.",12,Ui.WARNING),Ui.wide(this,4));
        if(range==0)c.addView(Ui.text(this,"Autonomia esaurita secondo i livelli indicati.",13,Ui.DANGER),Ui.wide(this,4));
        c.addView(FluidCompose.actions(this,()->{Intent i=new Intent(this,TripActivity.class);attachTripLocation(i);startActivity(i);},()->startActivity(new Intent(this,HistoryActivity.class)),()->startActivity(new Intent(this,GarageActivity.class))),Ui.wide(this,12));
        double budget=Prefs.budget(this);
        if(data!=null){
            double ref=Fuel.referencePrice(data,fuel),qty=Fuel.comparisonQuantity(budget,ref,Prefs.tankCapacity(this),Prefs.fillLevel(this),isFullTank()),cons=Prefs.consumption(this);
            if(lastPosition!=null)FuelWidgets.snapshot(this,data,lastPosition,qty,cons,isFullTank());
            if(!Fuel.priceOnlyRequired(qty,cons)){
                List<Fuel.Option> opts=Prefs.homeOptions(this,data,fuel,mode,qty,cons);
                if(!opts.isEmpty()){
                    Fuel.Option near=opts.get(0),best=Fuel.recommended(opts,Prefs.dynamicSaving(this)?Fuel.dynamicThreshold(qty*ref):Prefs.manualSaving(this),Prefs.detourWeight(this));
                    LinearLayout card=Ui.card(this);
                    LinearLayout details=Ui.column(this);details.setVisibility(View.GONE);
                    details.addView(dashboardStation(best,near,Fuel.cheapest(opts),fuel,qty));
                    double saving=Math.max(0,near.total-best.total);
                    LinearLayout row=Ui.settingRow(this,R.drawable.i_fuel,"Distributore consigliato",null,0,Ui.text(this,"›",24,Ui.ACCENT),v->details.setVisibility(details.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
                    LinearLayout text=(LinearLayout)row.getChildAt(1);
                    ((TextView)text.getChildAt(0)).setTextSize(12);((TextView)text.getChildAt(0)).setTextColor(Ui.MUTED);
                    text.addView(Ui.heading(this,best.s.title,16),Ui.wide(this,2));
                    text.addView(Ui.text(this,Fuel.p3(best.price)+" "+Fuel.UNITS[fuel]+" · risparmio "+Fuel.e2(saving)+" €",12,Ui.ACCENT),Ui.wide(this,3));
                    card.addView(row);c.addView(card,Ui.wide(this,12));c.addView(details,Ui.wide(this,4));
                }else addHomePrices(c,fuel,mode);
            }else addHomePrices(c,fuel,mode);
        }else c.addView(Ui.text(this,loading||locating||pricesRefreshing?"Ricerca distributori in corso…":"Prezzi o posizione non disponibili.",13,Ui.MUTED),Ui.wide(this,12));
        LinearLayout priceLine=Ui.row(this);
        boolean fresh=data!=null&&!pricesRefreshing&&!Fuel.cacheDue(getFilesDir(),System.currentTimeMillis());
        TextView priceState=Ui.text(this,"●  "+(fresh?"Prezzi aggiornati":pricesRefreshing?"Aggiornamento prezzi…":"Prezzi da verificare"),13,fresh?Ui.ACCENT:Ui.MUTED);
        priceState.setFocusable(true);priceState.setOnClickListener(v->{statusExpanded=!statusExpanded;render();});priceLine.addView(priceState,new LinearLayout.LayoutParams(0,-2,1));
        Button detail=Ui.button(this,"Dettagli",Ui.TEXT_ONLY);priceLine.addView(detail);
        detail.setOnClickListener(v->openComparison());
        c.addView(priceLine,Ui.wide(this,8));
        if(!fresh||statusExpanded)addRefreshStatus(c);
        if(data==null&&!loading&&!locating&&!pricesRefreshing){Button retry=Ui.button(this,denied?"Apri impostazioni app":"Aggiorna dati",Ui.OUTLINED);retry.setOnClickListener(v->{if(denied)startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));else if(latestFix==null)start(true);else refreshPrices(true);});c.addView(retry);}
        Updater.Info available=UpdateJob.available(this);if(available!=null)update=available;if(update!=null&&!Updater.newer(update.version,Updater.installed(this)))update=null;if(update!=null)c.addView(updateCard(),Ui.wide(this,12));
        addRefuelButton(page);
    }
    private void renderWideDashboard(Ui.Page page){
        final boolean expanded=Ui.wideTablet(this);dashboardWide=expanded;
        LinearLayout vehiclePane=null,statePane=null;
        if(expanded){
            LinearLayout overview=Ui.card(this);
            overview.setPadding(Ui.dp(this,16),Ui.dp(this,16),Ui.dp(this,16),Ui.dp(this,16));
            LinearLayout[] overviewPanes=Ui.split(overview,.44f);
            vehiclePane=overviewPanes[0];statePane=overviewPanes[1];
            page.content.addView(overview,Ui.wide(this,4));
        }
        LinearLayout[] panes=Ui.split(page.content,.43f);
        LinearLayout col=panes[0],right=panes[1];
        if(!expanded){vehiclePane=col;statePane=col;}
        final int fuel=Prefs.fuel(this),mode=Prefs.mode(this);boolean dual=Prefs.supportedFuels(this).length==2;
        String car=Prefs.carModel(this),details=Prefs.carDetails(this);
        if(expanded){
            ImageView photo=new ImageView(this);photo.setImageResource(R.drawable.i_car);photo.setColorFilter(Ui.MUTED);
            photo.setBackground(Ui.shape(this,Ui.CONTAINER_HIGH,12));photo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);photo.setClipToOutline(true);
            vehiclePane.addView(photo,new LinearLayout.LayoutParams(-1,Ui.dp(this,138)));
            if(!car.isEmpty())try{CarPhoto.bind(this,photo,Garage.active(this),car,details);}catch(RuntimeException e){android.util.Log.w("Rifornimento","Vehicle photo unavailable",e);}
            LinearLayout identity=Ui.row(this);
            LinearLayout labels=Ui.column(this);
            labels.addView(Ui.heading(this,car.isEmpty()?"Seleziona automobile":Ui.shortVehicle(car),19));
            labels.addView(Ui.text(this,Prefs.factoryFuelLabel(this)+(details.isEmpty()?"":" · "+details),13,Ui.MUTED),Ui.wide(this,4));
            identity.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            identity.addView(Ui.text(this,"›",24,Ui.ACCENT));identity.setMinimumHeight(Ui.dp(this,48));identity.setFocusable(true);identity.setOnClickListener(v->startActivity(new Intent(this,GarageActivity.class)));
            vehiclePane.addView(identity,Ui.wide(this,8));
        }else{
            LinearLayout hero=Ui.card(this);
            LinearLayout vehicle=Ui.settingRow(this,R.drawable.i_car,car.isEmpty()?"Seleziona automobile":Ui.shortVehicle(car),Prefs.factoryFuelLabel(this),0,Ui.text(this,"›",24,Ui.MUTED),v->startActivity(new Intent(this,GarageActivity.class)));
            Ui.plainRow(vehicle);vehicle.setPadding(0,0,0,0);
            hero.addView(vehicle);
            if(!car.isEmpty())try{CarPhoto.load(this,vehicle,car,details,null);}catch(RuntimeException e){android.util.Log.w("Rifornimento","Vehicle photo unavailable",e);}
            vehiclePane.addView(hero,Ui.wide(this,4));
        }
        int range=dual?Prefs.combinedRange(this):Prefs.rangeKm(this);
        int[] fuels=Prefs.supportedFuels(this);
        int[] levels=new int[fuels.length],ranges=new int[fuels.length];
        String[] labels=new String[fuels.length];
        for(int i=0;i<fuels.length;i++){levels[i]=Prefs.fillLevelFor(this,fuels[i]);ranges[i]=Prefs.rangeFor(this,fuels[i]);labels[i]=Fuel.NAMES[fuels[i]];}
        String display=range<0?"— km":(dual&&!Prefs.completeRange(this)?"≥ ":"")+range+" km";
        statePane.addView(FluidCompose.hero(this,display,labels,levels,ranges,()->levelDialog(),index->{
            int selected=fuels[index];
            if(selected==Prefs.fuel(this))levelDialog();else VehicleParameters.pickLevel(this,selected,()->render());
        }),Ui.wide(this,expanded?2:12));
        String obdId=Garage.active(this);
        statePane.addView(obdStatusLine(obdId),Ui.wide(this,6));
        if(!ObdAutoService.address(this,obdId).isEmpty()&&!dual)
            statePane.addView(Ui.text(this,Prefs.rangeSource(this,fuel),12,Ui.MUTED),Ui.wide(this,4));
        if(dual&&!Prefs.completeRange(this))statePane.addView(Ui.text(this,"Autonomia parziale: completa i dati dei serbatoi nel Garage.",12,Ui.MUTED),Ui.wide(this,4));
        if(range==0)statePane.addView(Ui.text(this,"Autonomia esaurita secondo i livelli indicati.",13,Ui.DANGER),Ui.wide(this,4));
        Button log=Ui.button(this,"Registra rifornimento",Ui.FILLED);Ui.icon(log,R.drawable.i_fuel);log.setOnClickListener(v->recordRefuel());
        if(expanded){
            statePane.addView(log,Ui.wide(this,12));
            col.addView(Ui.heading(this,"Accesso rapido",18),Ui.wide(this,18));
        }else { col.addView(log,Ui.wide(this,12));col.addView(Ui.heading(this,"Accesso rapido",17),Ui.wide(this,16)); }
        col.addView(FluidCompose.actions(this,()->{Intent intent=new Intent(this,TripActivity.class);attachTripLocation(intent);startActivity(intent);},
            ()->{Intent intent=new Intent(this,HistoryActivity.class);intent.putExtra("open_statistics",true);startActivity(intent);},
            ()->startActivity(new Intent(this,GarageActivity.class))),Ui.wide(this,12));
        // Compact secondary content: keep the mockup's vehicle controls as the Home focus.
        LinearLayout expenses=Ui.card(this);
        List<History.Entry> entries=Prefs.history(this);double month=History.month(entries,System.currentTimeMillis(),0);
        LinearLayout summary=Ui.settingRow(this,R.drawable.i_trend,"Spesa questo mese","Apri lo storico",0,
            Ui.heading(this,Fuel.e2(month)+" €",20),v->startActivity(new Intent(this,HistoryActivity.class)));
        expenses.addView(summary);col.addView(expenses,Ui.wide(this,12));
        right.addView(Ui.heading(this,"Dove rifornirti",18),Ui.wide(this,expanded?18:4));
        double budget=Prefs.budget(this);String basis=data!=null&&Fuel.priceOnlyRequired(Fuel.comparisonQuantity(budget,Fuel.referencePrice(data,fuel),Prefs.tankCapacity(this),Prefs.fillLevel(this),isFullTank()),Prefs.consumption(this))?"Solo prezzi":isFullTank()?"Pieno":Fuel.e2(budget)+" € di budget";
        LinearLayout scope=Ui.row(this);scope.addView(Ui.text(this,Fuel.NAMES[fuel]+" · "+basis,14,Ui.MUTED),new LinearLayout.LayoutParams(0,-2,1));Button edit=Ui.button(this,"Modifica",Ui.TEXT_ONLY);edit.setOnClickListener(v->openComparison());scope.addView(edit,new LinearLayout.LayoutParams(-2,-2));right.addView(scope);
        if(data==null){
            right.addView(Ui.text(this,loading||locating||pricesRefreshing?"Ricerca distributori in corso…":"Prezzi o posizione non disponibili.",14,Ui.MUTED),Ui.wide(this,8));
            Button retry=Ui.button(this,denied?"Apri impostazioni app":"Aggiorna dati",Ui.OUTLINED);retry.setOnClickListener(v->{if(denied)startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));else if(latestFix==null)start(true);else refreshPrices(true);});right.addView(retry,Ui.wide(this,8));
        }else{
            double ref=Fuel.referencePrice(data,fuel),qty=Fuel.comparisonQuantity(budget,ref,Prefs.tankCapacity(this),Prefs.fillLevel(this),isFullTank()),cons=Prefs.consumption(this);
            if(lastPosition!=null)FuelWidgets.snapshot(this,data,lastPosition,qty,cons,isFullTank());
            if(Fuel.priceOnlyRequired(qty,cons))addHomePrices(right,fuel,mode);
            else{
                List<Fuel.Option> opts=Prefs.homeOptions(this,data,fuel,mode,qty,cons);
                if(opts.isEmpty())addHomePrices(right,fuel,mode);
                else{
                    Fuel.Option near=opts.get(0),best=Fuel.recommended(opts,Prefs.dynamicSaving(this)?Fuel.dynamicThreshold(qty*ref):Prefs.manualSaving(this),Prefs.detourWeight(this));
                    right.addView(dashboardStation(best,near,Fuel.cheapest(opts),fuel,qty),Ui.wide(this,4));
                }
            }
        }
        Button compare=Ui.button(this,"Confronta tutti i distributori",Ui.OUTLINED);compare.setOnClickListener(v->openComparison());right.addView(compare,Ui.wide(this,10));
        addRefreshStatus(right);
        Updater.Info available=UpdateJob.available(this);if(available!=null)update=available;if(update!=null&&!Updater.newer(update.version,Updater.installed(this)))update=null;if(update!=null)right.addView(updateCard(),Ui.wide(this,12));
        addRefuelButton(page);
    }
    private String readableAddress(String address){return address==null||address.trim().isEmpty()||address.trim().equalsIgnoreCase("null")?"":address.trim();}
    private View dashboardStation(Fuel.Option best,Fuel.Option nearest,Fuel.Option cheapest,int fuel,double qty){
        LinearLayout card=Ui.hero(this);
        TextView recommendation=Ui.text(this,"Consigliato · "+(best==cheapest?"Costo minimo":"Equilibrio costo e distanza"),12,Ui.SUCCESS);
        recommendation.setTypeface(Ui.medium());card.addView(recommendation);
        LinearLayout head=Ui.row(this);head.setGravity(Gravity.TOP);LinearLayout name=Ui.column(this);name.addView(Ui.heading(this,best.s.title,20));String address=readableAddress(best.s.address);if(!address.isEmpty())name.addView(Ui.text(this,address,13,Ui.MUTED),Ui.wide(this,3));name.addView(Ui.text(this,Fuel.n1(best.km)+" km stimati"+(fuel<2?" · "+Fuel.modeName(best.mode):""),13,Ui.MUTED),Ui.wide(this,3));head.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        TextView price=priceView(best.price,Fuel.UNITS[fuel],28,Ui.ACCENT,Ui.MUTED);price.setPadding(Ui.dp(this,8),0,0,0);head.addView(price,new LinearLayout.LayoutParams(-2,-2));card.addView(head,Ui.wide(this,8));Ui.rule(card,12);
        double saving=nearest.total-best.total;
        if(best!=nearest&&saving>=.005)card.addView(Ui.text(this,Fuel.e2(saving)+" € di risparmio netto stimato",16,Ui.SUCCESS),Ui.wide(this,10));else card.addView(Ui.text(this,"Ti conviene restare vicino",16,Ui.TEXT),Ui.wide(this,10));
        card.addView(Ui.text(this,Fuel.e2(best.total)+" € complessivi · "+Fuel.n1(qty)+(fuel==3?" kg":" L")+" · strada A/R inclusa",13,Ui.MUTED),Ui.wide(this,5));
        if(Prefs.supportedFuels(this).length==2)card.addView(Ui.text(this,"Stima con i carburanti disponibili; verifica autonomia e commutazione.",12,Ui.MUTED),Ui.wide(this,5));
        LinearLayout detail=Ui.column(this);detail.setVisibility(View.GONE);
        if(cheapest!=null&&cheapest!=best&&best.total-cheapest.total>=.005)detail.addView(Ui.text(this,alternativeSummary(best,cheapest),13,Ui.MUTED),Ui.wide(this,4));
        detail.addView(Ui.text(this,priceSource(best,fuel),12,Ui.MUTED),Ui.wide(this,4));
        TextView detailToggle=Ui.text(this,"Dettagli della stima ▾",12,Ui.MUTED);detailToggle.setMinHeight(Ui.dp(this,44));detailToggle.setGravity(Gravity.CENTER_VERTICAL);detailToggle.setFocusable(true);
        detailToggle.setOnClickListener(v->{boolean show=detail.getVisibility()!=View.VISIBLE;detail.setVisibility(show?View.VISIBLE:View.GONE);detailToggle.setText(show?"Dettagli della stima ▴":"Dettagli della stima ▾");});
        card.addView(detailToggle);card.addView(detail);
        card.addView(routeActions(best.s,true),Ui.wide(this,4));return card;
    }
    private View updateCard(){
        LinearLayout c=Ui.column(this);c.setPadding(Ui.dp(this,12),Ui.dp(this,10),Ui.dp(this,12),Ui.dp(this,10));
        c.setBackground(Ui.shape(this,Ui.PRIMARY_CONTAINER,16));
        boolean ready=UpdateJob.readyRecorded(this,update);
        TextView title=Ui.text(this,(ready?"Aggiornamento pronto · ":"Nuova versione · ")+update.version.replaceFirst("^v",""),15,Ui.ON_PRIMARY_CONTAINER);title.setTypeface(Ui.medium());c.addView(title);
        c.addView(Ui.text(this,ready?"Già scaricato. Android ti chiederà conferma.":"Disponibile su GitHub. Il download può essere completato dalla schermata aggiornamenti.",12,Ui.ON_PRIMARY_CONTAINER),Ui.wide(this,3));
        Button b=Ui.button(this,"Visualizza aggiornamento",Ui.TONAL);
        b.setEnabled(!updating);
        b.setOnClickListener(new View.OnClickListener(){public void onClick(View v){startActivity(new Intent(MainActivity.this,UpdatesActivity.class));}});
        c.addView(b,Ui.wide(this,6));return c;
    }

    private void checkUpdate(final boolean manual) {
        if(manual){manualUpdateFeedback=true;appCheckStatus="Controllo in corso…";}
        if(checkingUpdate){if(manual)render();return;}
        checkingUpdate=true;
        if(manual)render();
        new Thread(new Runnable() {
            public void run() {
                Updater.Info found = null;
                String error = null;
                try {
                    found = UpdateJob.check(getApplicationContext());
                } catch (Exception e) {
                    error = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                final Updater.Info info = found;
                final String err = error;
                ui.post(new Runnable() {
                    public void run() {
                        checkingUpdate=false;
                        if (isDestroyed()) return;
                        if (err == null) {
                            Prefs.setLastCheck(MainActivity.this, System.currentTimeMillis());
                            boolean isNew = info != null && Updater.newer(info.version, Updater.installed(MainActivity.this));
                            update = isNew ? info : null;
                        }
                        boolean feedback=manualUpdateFeedback;manualUpdateFeedback=false;
                        appCheckStatus=err!=null?"Controllo non riuscito":update!=null?"Disponibile "+update.version:"App aggiornata";
                        if (feedback) {
                            String msg = err != null ? "Controllo non riuscito: " + err
                                    : update != null ? "Disponibile la versione " + update.version
                                    : "Hai già la versione più recente";
                            Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();
                        }
                        render();
                    }
                });
            }
        }).start();
    }

    private void installUpdate() {
        if (updating || update == null) return;
        updating = true;
        updateStatus = "Apro l’installazione…";
        render();
        final Updater.Info info = update;
        new Thread(new Runnable() {
            public void run() {
                String error = null;
                try {
                    Updater.installReady(MainActivity.this);
                } catch (Exception e) {
                    error = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                final String err = error;
                ui.post(new Runnable() {
                    public void run() {
                        updating = false;
                        if (isDestroyed()) return;
                        if (err != null) {
                            Toast.makeText(MainActivity.this, "Aggiornamento non riuscito: " + err,
                                    Toast.LENGTH_LONG).show();
                        }
                        render();
                    }
                });
            }
        }).start();
    }

    private String timeLabel(long stamp,String pattern){
        return new java.text.SimpleDateFormat(pattern,java.util.Locale.ITALY).format(new java.util.Date(stamp));
    }

    private void addRefreshStatus(LinearLayout col){
        LinearLayout info=Ui.column(this);
        info.setPadding(Ui.dp(this,6),Ui.dp(this,6),Ui.dp(this,6),Ui.dp(this,4));
        String gps=locating?"Ricerca in corso…":latestFix==null?"Non disponibile":timeLabel(latestFix.getTime(),"HH:mm:ss");
        boolean stale=latestFix!=null&&System.currentTimeMillis()-latestFix.getTime()>REFRESH_AFTER;
        if(!locating&&status.length()>0)gps=status+(latestFix!=null?" · ultima "+timeLabel(latestFix.getTime(),"HH:mm"):"");
        else if(stale&&!locating)gps+=" · non recente";
        info.addView(statusText("Posizione",gps),new LinearLayout.LayoutParams(-1,-2));
        long stamp=Fuel.priceStamp(getFilesDir());
        String prices=pricesRefreshing?"Aggiornamento in corso…":data!=null&&data.date.length()>0?"Dati del "+data.date:stamp>0?"Dati salvati":"Non ancora scaricati";
        if(!pricesRefreshing&&stamp>0)prices+=" · download "+timeLabel(stamp,"dd/MM HH:mm");
        if(!pricesRefreshing&&priceStatus.length()>0)prices+=" · "+priceStatus;
        else if(!pricesRefreshing&&stamp>0&&Fuel.cacheDue(getFilesDir(),System.currentTimeMillis()))prices+=" · da aggiornare";
        info.addView(statusText("CSV MIMIT",prices),Ui.wide(this,3));
        info.addView(statusText("App",checkingUpdate?"Controllo versione in corso…":appCheckStatus.isEmpty()?"Versione "+Updater.installed(this):appCheckStatus),Ui.wide(this,3));
        if(Prefs.livePrices(this)){
            String liveText=data!=null&&data.livePrices>0?data.livePrices+" prezzi dal portale · "+timeLabel(data.liveStamp,"dd/MM HH:mm"):"Nessun prezzo dal portale in uso";
            if(!liveStatus.isEmpty())liveText+=" · "+liveStatus;
            info.addView(statusText("Osservaprezzi",liveText),Ui.wide(this,3));
        }
        if(data!=null)info.addView(Ui.text(this,Fuel.stationsInZone(data)+" distributori entro "+(int)Fuel.ZONE_KM+" km",11,Ui.MUTED),Ui.wide(this,3));
        boolean warning=locating||pricesRefreshing||latestFix==null||stale||status.length()>0||priceStatus.length()>0||Fuel.cacheDue(getFilesDir(),System.currentTimeMillis());
        String summary=(data==null?"Stato dati":"Prezzi "+(data.date.isEmpty()?"salvati":"del "+data.date))+(warning||!liveStatus.isEmpty()?" · verifica aggiornamento":"");
        TextView toggle=Ui.text(this,summary+(statusExpanded?" ▴":" ▾"),12,warning?Ui.WARNING:Ui.MUTED);
        toggle.setGravity(Gravity.CENTER_VERTICAL);toggle.setMinHeight(Ui.dp(this,32));toggle.setFocusable(true);
        toggle.setOnClickListener(new View.OnClickListener(){public void onClick(View w){statusExpanded=!statusExpanded;render();}});
        if(locating||pricesRefreshing||loading||checkingUpdate&&manualUpdateFeedback){
            LinearLayout busy=Ui.row(this);busy.setPadding(0,Ui.dp(this,2),0,Ui.dp(this,2));
            android.widget.ProgressBar spin=new android.widget.ProgressBar(this);spin.setIndeterminate(true);spin.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            busy.addView(spin,new LinearLayout.LayoutParams(Ui.dp(this,16),Ui.dp(this,16)));
            TextView busyText=Ui.text(this,locating&&pricesRefreshing?"Aggiornamento dati…":locating?"Aggiornamento posizione…":pricesRefreshing?"Aggiornamento prezzi…":loading?"Ricalcolo distributori…":"Controllo aggiornamenti app…",12,Ui.ACCENT);busyText.setPadding(Ui.dp(this,6),0,0,0);busy.addView(busyText);col.addView(busy);
        }
        col.addView(toggle);if(statusExpanded||data==null){col.addView(info,Ui.wide(this,0));Button refresh=Ui.button(this,"Aggiorna dati",Ui.TEXT_ONLY);refresh.setOnClickListener(new View.OnClickListener(){public void onClick(View w){showRefreshMenu();}});col.addView(refresh,Ui.wide(this,0));}
    }

    private TextView statusText(String label,String value){
        SpannableString line=new SpannableString(label+" · "+value);
        line.setSpan(new StyleSpan(Typeface.BOLD),0,label.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        line.setSpan(new ForegroundColorSpan(Ui.TEXT),0,label.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView text=Ui.text(this,"",11,Ui.MUTED);
        text.setText(line);text.setLineSpacing(Ui.dp(this,2),1f);return text;
    }

    private View fuelCard(final int f, boolean selected, double[] stats,boolean priceOnly){
        LinearLayout c=Ui.column(this);
        c.setPadding(Ui.dp(this,3),Ui.dp(this,7),Ui.dp(this,3),Ui.dp(this,7));
        c.setGravity(Gravity.CENTER);
        c.setMinimumHeight(Ui.dp(this,52));
        c.setBackground(Ui.ripple(Ui.shape(this,selected?Ui.PRIMARY_CONTAINER:Ui.CONTAINER,12),Ui.shape(this,Color.WHITE,12)));
        int main=selected?Ui.ON_PRIMARY_CONTAINER:Ui.TEXT,soft=selected?Ui.ON_PRIMARY_CONTAINER:Ui.MUTED;
        TextView name=Ui.text(this,Fuel.NAMES[f],11,soft);
        name.setGravity(Gravity.CENTER);name.setSingleLine(true);
        c.addView(name,new LinearLayout.LayoutParams(-1,-2));
        String number=stats[2]>0?Fuel.p3(stats[0]):"—";
        TextView price=Ui.text(this,number,17,main);price.setTypeface(Ui.medium());price.setGravity(Gravity.CENTER);
        price.setSingleLine(true);price.setPadding(0,Ui.dp(this,3),0,0);
        c.addView(price,new LinearLayout.LayoutParams(-1,-2));
        c.setContentDescription(Fuel.NAMES[f]+", "+number+" "+Fuel.UNITS[f]+(selected?", selezionato":""));
        c.setFocusable(true);
        c.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(priceOnly)chooseBrowseFuel(f);else changeFuel(f);}});
        return c;
    }

    private View modeChip(String label, final int value, int current) {
        TextView t = Ui.chip(this, label, value == current);
        t.setPadding(Ui.dp(this,4),Ui.dp(this,4),Ui.dp(this,4),Ui.dp(this,4));
        t.setTextSize(13);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Prefs.setMode(MainActivity.this, value);
                visibleOthers=20;visibleMissing=10;render();
            }
        });
        return t;
    }

    private View priceRecommendation(Fuel.Option best,int fuel,int radius){
        LinearLayout card=Ui.hero(this);
        boolean outside=radius>0&&best.km>radius+1e-8;
        String heading=outside?"Distributore più vicino disponibile":radius>0?"Prezzo più basso entro "+radius+" km":"Prezzo più basso nell'area caricata";
        TextView label=Ui.text(this,heading,12,outside?Ui.MUTED:Ui.SUCCESS);label.setTypeface(Ui.medium());card.addView(label,Ui.wide(this,4));
        LinearLayout row=Ui.row(this);row.setGravity(Gravity.TOP);
        LinearLayout name=Ui.column(this);name.addView(Ui.heading(this,best.s.title,20));
        String address=readableAddress(best.s.address);if(!address.isEmpty())name.addView(Ui.text(this,address,13,Ui.MUTED),Ui.wide(this,3));
        name.addView(Ui.text(this,Fuel.n1(best.km)+" km stimati"+(fuel<2?" · "+Fuel.modeName(best.mode):"")+" · "+Fuel.NAMES[fuel],13,Ui.MUTED),Ui.wide(this,3));
        row.addView(name,new LinearLayout.LayoutParams(0,-2,1));TextView price=priceView(best.price,Fuel.UNITS[fuel],26,Ui.ACCENT,Ui.MUTED);price.setPadding(Ui.dp(this,8),0,0,0);row.addView(price,new LinearLayout.LayoutParams(-2,-2));card.addView(row,Ui.wide(this,8));
        card.addView(Ui.text(this,priceSource(best,fuel),12,Ui.MUTED),Ui.wide(this,4));
        card.addView(routeActions(best.s,true),Ui.wide(this,4));return card;
    }
    private void addHomePrices(LinearLayout col,int fuel,int mode){
        List<Fuel.Option> opts=Fuel.priceOptions(data,fuel,mode);
        if(opts.isEmpty()){col.addView(Ui.text(this,"Nessun distributore con prezzo "+Fuel.NAMES[fuel]+" disponibile nella zona.",14,Ui.MUTED),Ui.wide(this,8));return;}
        int radius=Fuel.PRICE_RADIUS_DEFAULT_KM;
        Fuel.Option best=Fuel.priceSuggestion(opts,radius);
        col.addView(priceRecommendation(best,fuel,radius),Ui.wide(this,8));
        String note=best.km>radius+1e-8?"Nessun prezzo disponibile entro "+radius+" km. Mostro il più vicino, fuori raggio.":"Solo prezzo alla pompa · indipendente dal tuo serbatoio.";
        col.addView(Ui.text(this,note,12,Ui.MUTED),Ui.wide(this,4));
        Button all=Ui.button(this,"Vedi tutti i distributori",Ui.TEXT_ONLY);all.setOnClickListener(v->openComparison(true));col.addView(all,Ui.wide(this,4));
    }
    private void addPriceResults(LinearLayout col,int fuel,int mode){
        final int[] radii={5,10,15,25,0};
        String[] radiusLabels={"5 km","10 km","15 km","25 km","Tutta l'area caricata"};
        int index=0;for(int i=0;i<radii.length;i++)if(radii[i]==browseRadius)index=i;
        final int selected=index;
        TextView radiusChip=Ui.chip(this,(browseRadius>0?"Entro "+browseRadius+" km":"Tutta l'area")+" ▾",true);
        radiusChip.setMinHeight(Ui.dp(this,44));radiusChip.setOnClickListener(v->Ui.choiceSheet(this,"Distanza massima stimata",null,radiusLabels,null,null,selected,(d,n)->{
            if(n>=0&&n<radii.length){browsePrices=true;browseRadius=radii[n];visibleOthers=20;render();}
        }));
        col.addView(radiusChip,Ui.wide(this,4));
        List<Fuel.Option> all=Fuel.priceOptions(data,fuel,mode);
        if(all.isEmpty()){col.addView(Ui.text(this,"Nessun prezzo "+Fuel.NAMES[fuel]+" disponibile nell'area caricata.",14,Ui.MUTED),Ui.wide(this,8));return;}
        List<Fuel.Option> opts=Fuel.priceOptionsWithin(all,browseRadius);
        Fuel.Option best=Fuel.priceSuggestion(all,browseRadius);
        col.addView(priceRecommendation(best,fuel,browseRadius),Ui.wide(this,4));
        if(opts.isEmpty()){col.addView(Ui.text(this,"Nessun prezzo disponibile entro "+browseRadius+" km. Mostro il più vicino fuori raggio; puoi ampliare la distanza.",13,Ui.MUTED),Ui.wide(this,4));return;}
        col.addView(Ui.text(this,"Prezzi alla pompa, senza stime di consumo o costi di viaggio.",12,Ui.MUTED),Ui.wide(this,4));
        if(browseNearest)opts.sort((a,b)->{int distance=Double.compare(a.km,b.km);return distance!=0?distance:Double.compare(a.price,b.price);});
        LinearLayout filters=Ui.row(this);
        TextView byPrice=Ui.chip(this,fuel==3?"Prezzo/kg":"Prezzo/L",!browseNearest),byDistance=Ui.chip(this,"Distanza",browseNearest);
        byPrice.setOnClickListener(v->{browsePrices=true;browseNearest=false;visibleOthers=20;render();});
        byDistance.setOnClickListener(v->{browsePrices=true;browseNearest=true;visibleOthers=20;render();});
        filters.addView(byPrice,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams distanceParams=new LinearLayout.LayoutParams(0,-2,1);distanceParams.leftMargin=Ui.dp(this,6);filters.addView(byDistance,distanceParams);
        col.addView(Ui.label(this,"Tutti i distributori ("+opts.size()+")"),Ui.wide(this,8));col.addView(filters,Ui.wide(this,4));
        for(int i=0;i<Math.min(visibleOthers,opts.size());i++)col.addView(listCard(opts.get(i),fuel,null),Ui.wide(this,8));
        if(opts.size()>visibleOthers){Button more=Ui.button(this,"Mostra altri distributori ("+(opts.size()-visibleOthers)+")",Ui.OUTLINED);more.setOnClickListener(v->{visibleOthers+=20;render();});col.addView(more,Ui.wide(this,8));}
    }

    private void addResults(LinearLayout col, int fuel, int mode, double litres, double cons) {
        List<Fuel.Option> opts = Prefs.homeOptions(this,data, fuel, mode, litres, cons);
        String fname = Fuel.NAMES[fuel].toLowerCase();
        if (opts.isEmpty()) {
            TextView none = Ui.text(this, Prefs.supportedFuels(this).length==2?"Confronto per la tua auto non disponibile con l’autonomia nota. Qui sotto trovi i prezzi alla pompa, senza vincoli del veicolo.":"Confronto personalizzato non disponibile. Consulta i prezzi alla pompa qui sotto.", 15, Ui.MUTED);
            none.setGravity(Gravity.CENTER);
            col.addView(none, Ui.wide(this, 8));
            addPriceResults(col,fuel,mode);
            return;
        }
        if(Prefs.supportedFuels(this).length==2)col.addView(Ui.text(this,"Stima A/R con entrambi i carburanti, se necessari. Distanze indicative; verifica l'autonomia reale e la possibilità di commutazione.",13,Ui.MUTED),Ui.wide(this,6));
        final Fuel.Option nearest=opts.get(0);
        double minSave=Prefs.dynamicSaving(this)?Fuel.dynamicThreshold(litres*Fuel.referencePrice(data,fuel)):Prefs.manualSaving(this);
        Fuel.Option best=Fuel.recommended(opts,minSave,Prefs.detourWeight(this));
        final Fuel.Option cheapest=Fuel.cheapest(opts);
        double saving=nearest.total-best.total;
        TextView bl=Ui.label(this,mode==Fuel.AUTO&&fuel<2?"Distributore consigliato · Self o Servito":"Distributore consigliato");
        bl.setTextColor(Ui.TEXT);col.addView(bl);
        col.addView(bestCard(best,nearest,cheapest,fuel,litres,saving,minSave),Ui.wide(this,0));
        if(cheapest!=null&&cheapest!=best&&cheapest!=nearest&&best.total-cheapest.total>=.005){
            col.addView(Ui.label(this,"Più economico · costo totale minimo"),Ui.wide(this,8));
            col.addView(economicCard(cheapest,best,nearest,fuel,litres),Ui.wide(this,0));
        }
        if(fuel<2)col.addView(modeComparison(fuel,litres,cons),Ui.wide(this,8));

        // Il riferimento del confronto: il più vicino.
        if (best != nearest) {
            col.addView(Ui.label(this, "Il più vicino · punto di riferimento"), Ui.wide(this, 16));
            TextView full = Ui.text(this, "Rifornimento di " + litresText(litres) + (fuel==3?" kg":" L") + " con la strada: "
                    + Fuel.e2(nearest.total) + " €", 13, Ui.MUTED);
            col.addView(listCard(nearest, fuel, full), Ui.wide(this, 0));
        }

        List<Fuel.Option> others = new ArrayList<Fuel.Option>();
        for (Fuel.Option o : opts) if (o != nearest && o != best && !(o==cheapest&&best.total-o.total>=.005)) others.add(o);
        Collections.sort(others, new Comparator<Fuel.Option>() {
            public int compare(Fuel.Option a, Fuel.Option b) {
                return Double.compare(sortOrder==1?a.km:sortOrder==2?a.price:a.total,sortOrder==1?b.km:sortOrder==2?b.price:b.total);
            }
        });
        if (!others.isEmpty()) {
            col.addView(Ui.label(this,"Altri distributori ("+others.size()+")"),Ui.wide(this,8));
            LinearLayout filters=Ui.row(this);String[] names={"Costo totale","Distanza","Prezzo/L"};
            if(fuel==3)names[2]="Prezzo/kg";
            for(int i=0;i<3;i++){
                final int choice=i;TextView chip=Ui.chip(this,names[i],sortOrder==i);
                chip.setTextSize(12);chip.setPadding(Ui.dp(this,4),Ui.dp(this,4),Ui.dp(this,4),Ui.dp(this,4));
                chip.setOnClickListener(new View.OnClickListener(){public void onClick(View v){sortOrder=choice;visibleOthers=20;render();}});
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)lp.leftMargin=Ui.dp(this,4);filters.addView(chip,lp);
            }
            col.addView(filters,Ui.wide(this,0));
            TextView how = Ui.text(this, "Quanto spendi in meno o in più sul rifornimento rispetto ad "
                    + nearest.s.title + ", strada inclusa.", 13, Ui.MUTED);
            how.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), Ui.dp(this, 4));
            col.addView(how);
            for (int i = 0; i < Math.min(visibleOthers,others.size()); i++) {
                Fuel.Option o = others.get(i);
                double diff = nearest.total - o.total;
                double extraKm = 2 * (o.km - nearest.km);
                double roadExtra = roadCost(o, litres) - roadCost(nearest, litres);
                String label;
                int fg;
                int bg;
                if (Math.abs(diff) < 0.005) {
                    label = "Stesso costo";
                    fg = Ui.MUTED;
                    bg = Ui.CONTAINER_HIGH;
                } else if (diff >= 0.05) {
                    label = Fuel.e2(diff) + " € in meno del più vicino";
                    fg = Ui.SUCCESS;
                    bg = Ui.SUCCESS_BG;
                } else if (diff > 0) {
                    label = Fuel.e2(diff) + " € in meno del più vicino";
                    fg = Ui.MUTED;
                    bg = Ui.CONTAINER_HIGH;
                } else if (diff > -0.05) {
                    label = Fuel.e2(-diff) + " € in più del più vicino";
                    fg = Ui.MUTED;
                    bg = Ui.CONTAINER_HIGH;
                } else {
                    label = Fuel.e2(-diff) + " € in più del più vicino";
                    fg = Ui.WARNING;
                    bg = Ui.WARNING_BG;
                }
                LinearLayout extra = Ui.column(this);
                extra.addView(Ui.text(this,label,14,fg));
                extra.addView(Ui.text(this,"Totale A/R incluso "+Fuel.e2(o.total)+" €",12,Ui.MUTED));
                TextView road = Ui.text(this, "Rispetto al più vicino: +" + Fuel.n1(extraKm) + " km A/R · " + signed(roadExtra) + " di carburante",
                        12, Ui.MUTED);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, -2);
                rlp.topMargin = Ui.dp(this, 3);
                extra.addView(road, rlp);
                col.addView(listCard(o, fuel, extra), Ui.wide(this, i == 0 ? 0 : 8));
            }
            if(others.size()>visibleOthers){
                Button more=Ui.button(this,"Mostra altri distributori ("+(others.size()-visibleOthers)+")",Ui.OUTLINED);
                more.setOnClickListener(new View.OnClickListener(){public void onClick(View v){visibleOthers+=20;render();}});
                col.addView(more,Ui.wide(this,8));
            }
        }

        // Distributori senza il prezzo del carburante scelto: li mostro comunque, con gli altri prezzi.
        List<Fuel.Option> missing = new ArrayList<Fuel.Option>();
        for (Fuel.Station st : data.stations) {
            if(st.air>Fuel.LOAD_KM || !Double.isNaN(st.priceFor(fuel, mode))) continue;
            Fuel.Option o = new Fuel.Option();
            o.s = st;
            o.price = Double.NaN;
            o.km = st.air * Fuel.ROAD_FACTOR;
            missing.add(o);
        }
        Collections.sort(missing, new Comparator<Fuel.Option>() {
            public int compare(Fuel.Option a, Fuel.Option b) {
                return Double.compare(a.km, b.km);
            }
        });
        if (!missing.isEmpty()) {
            col.addView(Ui.label(this, "Senza prezzo " + fname + " (" + missing.size() + ")"));
            for (int i = 0; i < Math.min(visibleMissing,missing.size()); i++) {
                col.addView(stationCard(missing.get(i), fuel, false, null, null), Ui.wide(this, i == 0 ? 0 : 8));
            }
            if(missing.size()>visibleMissing){
                Button more=Ui.button(this,"Mostra altri senza prezzo ("+(missing.size()-visibleMissing)+")",Ui.OUTLINED);
                more.setOnClickListener(new View.OnClickListener(){public void onClick(View v){visibleMissing+=20;render();}});
                col.addView(more,Ui.wide(this,8));
            }
        }
    }

    // ---------- Schede della scelta migliore e della lista ----------

    private static String signed(double v) {
        return (v < 0 ? "−" : "+") + Fuel.e2(Math.abs(v)) + " €";
    }

    private static String litresText(double l) {
        return l == Math.rint(l) ? String.valueOf((int) l) : Fuel.n1(l);
    }

    /** Costo della sola strada (andata e ritorno) per arrivare al distributore. */
    private static double roadCost(Fuel.Option o, double litres) {
        return o.total - litres * o.price;
    }

    private TextView priceView(double price, String unit, int sp, int main, int soft) {
        String num = Double.isNaN(price) ? "—" : Fuel.p3(price);
        SpannableString sp2 = new SpannableString(num + " " + unit);
        sp2.setSpan(new RelativeSizeSpan(0.55f), num.length(), sp2.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sp2.setSpan(new ForegroundColorSpan(soft), num.length(), sp2.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = Ui.text(this, "", sp, main);
        t.setText(sp2);
        t.setSingleLine(true);
        return t;
    }

    private TextView pill(String s, int fg, int bg) {
        TextView t = Ui.text(this, s, 13, fg);
        t.setTypeface(Ui.medium());
        t.setPadding(Ui.dp(this, 12), Ui.dp(this, 5), Ui.dp(this, 12), Ui.dp(this, 5));
        t.setBackground(Ui.shape(this, bg, 16));
        return t;
    }

    private View calcRow(String label, String value, boolean bold) {
        LinearLayout r = Ui.row(this);
        TextView l = Ui.text(this, label, 15, Ui.TEXT);
        TextView v = Ui.text(this, value, 15, Ui.TEXT);
        l.setPadding(0,0,Ui.dp(this,8),0);
        v.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        if (bold) {
            l.setTypeface(Typeface.DEFAULT_BOLD);
            v.setTypeface(Typeface.DEFAULT_BOLD);
        }
        r.addView(l, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(v, new LinearLayout.LayoutParams(-2, -2));
        r.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
        return r;
    }

    /** Scheda verde "Scegli questo" con il calcolo del risparmio. */
    private String alternativeSummary(Fuel.Option best,Fuel.Option cheapest){
        double extra=2*(cheapest.km-best.km);
        return cheapest.s.title+": "+Fuel.e2(best.total-cheapest.total)+" € in meno del consigliato"
            +(extra>=.05?" · "+Fuel.n1(extra)+" km A/R in più":extra<=-.05?" · "+Fuel.n1(-extra)+" km A/R in meno":" · distanza simile");
    }
    private View economicCard(Fuel.Option cheapest,Fuel.Option best,Fuel.Option nearest,int fuel,double litres){
        LinearLayout card=Ui.card(this);
        card.addView(Ui.heading(this,cheapest.s.title,20));
        card.addView(Ui.text(this,Fuel.p3(cheapest.price)+" "+Fuel.UNITS[fuel]+" · "+Fuel.n1(cheapest.km)+" km da te"+(fuel<2?" · "+Fuel.modeName(cheapest.mode):""),14,Ui.MUTED),Ui.wide(this,4));
        String address=readableAddress(cheapest.s.address);
        if(!address.isEmpty())card.addView(Ui.text(this,address,13,Ui.MUTED),Ui.wide(this,3));
        Ui.rule(card,10);
        card.addView(calcRow("Totale con carburante A/R",Fuel.e2(cheapest.total)+" €",true));
        card.addView(calcRow("Risparmio sul più vicino",Fuel.e2(nearest.total-cheapest.total)+" €",false));
        card.addView(Ui.text(this,alternativeSummary(best,cheapest),14,Ui.SUCCESS),Ui.wide(this,8));
        card.addView(Ui.text(this,priceSource(cheapest,fuel),12,Ui.MUTED),Ui.wide(this,6));
        card.addView(routeActions(cheapest.s,false),Ui.wide(this,10));
        return card;
    }

    private View bestCard(final Fuel.Option best, Fuel.Option nearest, Fuel.Option cheapest, int fuel, double litres,
                          double saving, double minSave) {
        boolean same = best == nearest;
        LinearLayout card = Ui.column(this);
        int p = Ui.dp(this, 16);
        card.setPadding(p, p, p, p);
        GradientDrawable recommendedBg=Ui.shape(this,Ui.CONTAINER,24);recommendedBg.setStroke(Ui.dp(this,1),Ui.SUCCESS_BORDER);card.setBackground(recommendedBg);

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.TOP);
        LinearLayout left = Ui.column(this);
        TextView title = Ui.text(this, best.s.title, 18, Ui.TEXT);
        title.setTypeface(Ui.medium());
        left.addView(title);
        if (!readableAddress(best.s.address).isEmpty()) left.addView(Ui.text(this, readableAddress(best.s.address), 13, Ui.MUTED));
        left.addView(Ui.text(this, (fuel<2?Fuel.modeName(best.mode)+" · ":"")+Fuel.n1(best.km)+" km da te",13,Ui.MUTED));
        head.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        TextView price = priceView(best.price, Fuel.UNITS[fuel], 23, Ui.TEXT, Ui.MUTED);
        price.setPadding(Ui.dp(this, 12), 0, 0, 0);
        head.addView(price, new LinearLayout.LayoutParams(-2, -2));
        card.addView(head, Ui.wide(this, 12));

        LinearLayout box=Ui.column(this);
        int bp=Ui.dp(this,8);
        box.setPadding(bp,bp,bp,bp);
        box.setPadding(0,0,0,0);

        box.addView(Ui.text(this,best==cheapest?"Costo totale minimo":"Miglior equilibrio costo e distanza",13,Ui.MUTED));
        TextView outcome=Ui.text(this,same?"Ti conviene restare vicino":Fuel.e2(saving)+" €",same?20:36,same?Ui.TEXT:Ui.SUCCESS);
        outcome.setTypeface(Ui.medium());box.addView(outcome,new LinearLayout.LayoutParams(-1,-2));
        String explanation=same?"È il distributore più vicino tra quelli con un prezzo disponibile.":"Rispetto al più vicino: "+nearest.s.title+(fuel<2?" · "+Fuel.modeName(nearest.mode):"")+".";
        TextView context=Ui.text(this,explanation,13,Ui.MUTED);
        if(!same)box.addView(Ui.text(this,"Risparmio sul più vicino · carburante A/R incluso",14,Ui.TEXT),Ui.wide(this,3));
        box.addView(context,Ui.wide(this,4));
        box.addView(Ui.text(this,"Totale stimato: "+Fuel.e2(best.total)+" €",15,Ui.TEXT),Ui.wide(this,6));
        final LinearLayout detail=Ui.column(this);detail.setVisibility(detailsExpanded?View.VISIBLE:View.GONE);
        double extraSaving=cheapest==null?0:best.total-cheapest.total;
        if(extraSaving>=.005){
            double weight=Prefs.detourWeight(this);
            String reason=nearest.total-cheapest.total<Math.max(.005,minSave)?"Non raggiunge la soglia minima di risparmio.":"Il consigliato ottiene un punteggio migliore considerando anche la distanza.";
            box.addView(Ui.text(this,"Più economico: "+alternativeSummary(best,cheapest),13,Ui.MUTED),Ui.wide(this,8));
            box.addView(Ui.text(this,reason,13,Ui.MUTED),Ui.wide(this,3));
            detail.addView(calcRow("Peso distanza · consigliato",Fuel.e2(Fuel.detourPenalty(best,nearest,weight))+" € virtuali",false));
            detail.addView(calcRow("Peso distanza · più economico",Fuel.e2(Fuel.detourPenalty(cheapest,nearest,weight))+" € virtuali",false));
        }else if(same){
            detail.addView(Ui.text(this,"Ha anche il costo complessivo più basso (o equivalente al centesimo).",13,Ui.MUTED),Ui.wide(this,5));
        }
        View rule=new View(this);rule.setBackgroundColor(Ui.SUCCESS_BORDER);
        LinearLayout.LayoutParams divider=new LinearLayout.LayoutParams(-1,Ui.dp(this,1));divider.topMargin=Ui.dp(this,8);divider.bottomMargin=Ui.dp(this,4);detail.addView(rule,divider);
        detail.addView(calcRow("Alla pompa · circa "+litresText(litres)+(fuel==3?" kg":" L"),Fuel.e2(litres*best.price)+" €",false));
        detail.addView(calcRow("Carburante per il viaggio A/R",Fuel.e2(roadCost(best,litres))+" €",false));
        detail.addView(calcRow("Totale con il viaggio",Fuel.e2(best.total)+" €",true));
        final TextView more=Ui.text(this,detailsExpanded?"Nascondi dettagli ▴":"Costi e dettagli ▾",12,Ui.MUTED);
        more.setMinHeight(Ui.dp(this,32));more.setGravity(Gravity.CENTER_VERTICAL);more.setFocusable(true);
        box.addView(more,new LinearLayout.LayoutParams(-1,-2));box.addView(detail,new LinearLayout.LayoutParams(-1,-2));
        more.setOnClickListener(new View.OnClickListener(){public void onClick(View w){detailsExpanded=!detailsExpanded;detail.setVisibility(detailsExpanded?View.VISIBLE:View.GONE);more.setText(detailsExpanded?"Nascondi dettagli ▴":"Costi e dettagli ▾");}});
        detail.addView(Ui.text(this,"Confronto la stessa quantità. Il budget stima i litri, il pieno usa capacità e livello indicati. Il costo del viaggio è separato.",12,Ui.MUTED),Ui.wide(this,2));
        detail.addView(calcRow("Riferimento · "+nearest.s.title,Fuel.e2(nearest.total)+" €",false));
        if(!same){
            double fuelSaving=litres*(nearest.price-best.price);
            double roadExtra=roadCost(best,litres)-roadCost(nearest,litres);
            detail.addView(calcRow("Differenza alla pompa",signed(-fuelSaving),false));
            detail.addView(calcRow("Differenza costo viaggio",signed(roadExtra),false));
        }
        detail.addView(calcRow("Risparmio rispetto al più vicino",Fuel.e2(Math.max(0,saving))+" €",true));
        if(extraSaving>=.005)detail.addView(calcRow("Minimo costo stimato",Fuel.e2(cheapest.total)+" €",false));
        detail.addView(Ui.text(this,"Soglia "+(Prefs.dynamicSaving(this)?"dinamica (1% del budget)":"manuale")+": "+Fuel.e2(minSave)+" € · peso distanza: "+Fuel.e2(Prefs.detourWeight(this))+" €/km A/R in più. Peso virtuale sottratto al risparmio per la classifica: non è una spesa aggiuntiva. Distanze stimate; importi arrotondati.",12,Ui.MUTED),Ui.wide(this,4));
        detail.addView(Ui.text(this,priceSource(best,fuel),12,Ui.MUTED),Ui.wide(this,6));
        card.removeView(head);card.addView(box,Ui.wide(this,0));Ui.rule(card,12);card.addView(head,Ui.wide(this,12));

        card.addView(routeActions(best.s,true),Ui.wide(this,8));
        return card;
    }

    private View modeComparison(int fuel,double litres,double cons){
        Fuel.Option self=Fuel.cheapest(Prefs.homeOptions(this,data,fuel,Fuel.SELF,litres,cons));
        Fuel.Option full=Fuel.cheapest(Prefs.homeOptions(this,data,fuel,Fuel.FULL,litres,cons));
        LinearLayout card=Ui.card(this);
        card.setPadding(Ui.dp(this,12),Ui.dp(this,4),Ui.dp(this,12),Ui.dp(this,4));
        String result;
        if(self!=null&&full!=null){
            double diff=full.total-self.total;
            result=Math.abs(diff)<.005?"Costo praticamente uguale":(diff>0?"Self":"Servito")+" costa "+Fuel.e2(Math.abs(diff))+" € in meno";
        }else if(self!=null)result="Disponibile solo Self";
        else if(full!=null)result="Disponibile solo Servito";
        else result="Prezzi non disponibili";
        LinearLayout head=Ui.row(this);
        head.setMinimumHeight(Ui.dp(this,48));
        head.setFocusable(true);
        head.setBackground(Ui.ripple(null,Ui.shape(this,Color.WHITE,12)));
        LinearLayout text=Ui.column(this);
        text.addView(Ui.text(this,"Self o Servito?",12,Ui.MUTED));
        TextView verdict=Ui.text(this,result,15,Ui.ACCENT);
        verdict.setTypeface(Ui.medium());
        text.addView(verdict);
        head.addView(text,new LinearLayout.LayoutParams(0,-2,1));
        final TextView arrow=Ui.text(this,comparisonExpanded?"▴":"▾",22,Ui.MUTED);
        arrow.setGravity(Gravity.CENTER);
        head.addView(arrow,new LinearLayout.LayoutParams(Ui.dp(this,32),-2));
        card.addView(head,new LinearLayout.LayoutParams(-1,-2));
        final LinearLayout details=Ui.column(this);
        details.setVisibility(comparisonExpanded?View.VISIBLE:View.GONE);
        details.addView(Ui.text(this,"Stessa quantità: "+litresText(litres)+" L · costo minimo stimato A/R",12,Ui.MUTED),Ui.wide(this,3));
        if(self!=null)details.addView(comparisonRow("Self",self),Ui.wide(this,6));else details.addView(Ui.text(this,"Self: nessun prezzo disponibile",13,Ui.MUTED),Ui.wide(this,6));
        if(full!=null)details.addView(comparisonRow("Servito",full),Ui.wide(this,4));else details.addView(Ui.text(this,"Servito: nessun prezzo disponibile",13,Ui.MUTED),Ui.wide(this,4));
        details.addView(Ui.text(this,"Il consigliato considera anche la deviazione e la soglia di risparmio.",11,Ui.MUTED),Ui.wide(this,4));
        card.addView(details,new LinearLayout.LayoutParams(-1,-2));
        final String description="Self o Servito? "+result;
        head.setContentDescription(description+(comparisonExpanded?". Comprimi dettagli":". Espandi dettagli"));
        head.setOnClickListener(new View.OnClickListener(){public void onClick(View view){
            comparisonExpanded=!comparisonExpanded;
            details.setVisibility(comparisonExpanded?View.VISIBLE:View.GONE);
            arrow.setText(comparisonExpanded?"▴":"▾");
            head.setContentDescription(description+(comparisonExpanded?". Comprimi dettagli":". Espandi dettagli"));
        }});
        return card;
    }

    private View comparisonRow(String label,final Fuel.Option o){
        LinearLayout row=Ui.row(this);
        LinearLayout left=Ui.column(this);
        left.addView(Ui.text(this,label+" · "+o.s.title,14,Ui.TEXT));
        left.addView(Ui.text(this,Fuel.p3(o.price)+" €/L · "+Fuel.n1(o.km)+" km",12,Ui.MUTED));
        row.addView(left,new LinearLayout.LayoutParams(0,-2,1));
        TextView price=Ui.text(this,Fuel.e2(o.total)+" €",18,Ui.TEXT);price.setTypeface(Ui.medium());row.addView(price);
        row.setMinimumHeight(Ui.dp(this,44));
        row.setBackground(Ui.ripple(null,Ui.shape(this,Color.WHITE,12)));
        row.setContentDescription(label+" "+o.s.title+" "+Fuel.e2(o.total)+" euro. Mostra opzioni percorso");
        row.setOnClickListener(new View.OnClickListener(){public void onClick(View v){stationActions(o.s);}});
        return row;
    }

    /** Scheda compatta: nome, indirizzo e km a sinistra, prezzo a destra, una vista in più sotto. */
    private View listCard(final Fuel.Option o, int fuel, View extra) {
        LinearLayout card = Ui.row(this);
        card.setGravity(Gravity.TOP);
        int p = Ui.dp(this, 12);
        card.setPadding(p, p, p, p);
        GradientDrawable bg = Ui.shape(this, Ui.CONTAINER, 16);
        card.setBackground(Ui.ripple(bg, Ui.shape(this, Color.WHITE, 16)));
        card.setClickable(true);

        LinearLayout left = Ui.column(this);
        TextView title = Ui.text(this, o.s.title, 17, Ui.TEXT);
        title.setTypeface(Ui.medium());
        left.addView(title);
        String where = (!readableAddress(o.s.address).isEmpty() ? readableAddress(o.s.address) + " · " : "") + Fuel.n1(o.km) + " km"+(fuel<2?" · "+Fuel.modeName(o.mode):"");
        left.addView(Ui.text(this, where, 13, Ui.MUTED));
        left.addView(Ui.text(this,priceSource(o,fuel),11,Ui.MUTED),Ui.wide(this,2));
        if (extra != null) {
            extra.setPadding(0, Ui.dp(this, 8), 0, 0);
            left.addView(extra);
        }
        card.addView(left, new LinearLayout.LayoutParams(0, -2, 1));

        TextView price = priceView(o.price, Fuel.UNITS[fuel], 20, Ui.TEXT, Ui.MUTED);
        price.setPadding(Ui.dp(this, 12), 0, 0, 0);
        card.addView(price, new LinearLayout.LayoutParams(-2, -2));

        card.setContentDescription(o.s.title+". Mostra opzioni percorso");
        card.setFocusable(true);
        card.setOnClickListener(new View.OnClickListener(){public void onClick(View v){stationActions(o.s);}});
        return card;
    }

    private String priceSource(Fuel.Option o,int fuel){
        int mode=Fuel.priceMode(o.s,fuel,o.mode);long date=o.s.communicated[fuel][mode];
        String source=o.s.live[fuel][mode]?"Osservaprezzi":"CSV MIMIT";
        return source+(date>0?" · "+(o.s.stationDate[fuel][mode]?"com. impianto ":"com. prezzo ")+timeLabel(date,"dd/MM HH:mm"):" · data comunicazione non disponibile");
    }

    private View stationCard(final Fuel.Option o, int fuel, boolean highlight, String headline, String detail) {
        LinearLayout card = Ui.row(this);
        int p = Ui.dp(this, 12);
        card.setPadding(p, p, p, p);
        GradientDrawable bg = Ui.shape(this, highlight ? Ui.PRIMARY_CONTAINER : Ui.CONTAINER, 16);
        card.setBackground(Ui.ripple(bg, Ui.shape(this, Color.WHITE, 16)));
        card.setClickable(true);
        int main = highlight ? Ui.ON_PRIMARY_CONTAINER : Ui.TEXT;
        int soft = highlight ? Ui.ON_PRIMARY_CONTAINER : Ui.MUTED;

        LinearLayout left = Ui.column(this);
        TextView title = Ui.text(this, o.s.title, 17, main);
        title.setTypeface(Ui.medium());
        left.addView(title);
        if (!readableAddress(o.s.address).isEmpty()) left.addView(Ui.text(this, readableAddress(o.s.address), 13, soft));
        left.addView(Ui.text(this, Fuel.n1(o.km) + " km", 13, soft));
        TextView all = Ui.text(this, Fuel.pricesLine(o.s, Prefs.mode(this)), 12, soft);
        all.setPadding(0, Ui.dp(this, 4), 0, 0);
        left.addView(all);
        if (headline != null) {
            TextView h = Ui.text(this, headline, 15, highlight ? Ui.ON_PRIMARY_CONTAINER : Ui.SUCCESS);
            h.setTypeface(Ui.medium());
            h.setPadding(0, Ui.dp(this, 8), 0, 0);
            left.addView(h);
        }
        if (detail != null) {
            boolean good = !highlight && detail.startsWith("Risparmio");
            TextView dt = Ui.text(this, detail, highlight ? 12 : 13, highlight ? soft : good ? Ui.SUCCESS : Ui.MUTED);
            dt.setPadding(0, Ui.dp(this, highlight ? 2 : 4), 0, 0);
            left.addView(dt);
        }
        card.addView(left, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout right = Ui.column(this);
        right.setGravity(Gravity.END);
        right.setPadding(Ui.dp(this, 12), 0, 0, 0);
        // Larghezza "wrap" esplicita: con il valore di default (match_parent) il prezzo veniva tagliato.
        TextView priceView = Ui.text(this, Double.isNaN(o.price) ? "—" : Fuel.p3(o.price), 22, main);
        priceView.setSingleLine(true);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
        plp.gravity = Gravity.END;
        right.addView(priceView, plp);
        TextView unit = Ui.text(this, Fuel.UNITS[fuel], 12, soft);
        LinearLayout.LayoutParams ulp2 = new LinearLayout.LayoutParams(-2, -2);
        ulp2.gravity = Gravity.END;
        right.addView(unit, ulp2);
        ImageView nav = new ImageView(this);
        nav.setImageResource(R.drawable.i_route);
        nav.setColorFilter(highlight ? Ui.ON_PRIMARY_CONTAINER : Ui.ACCENT);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(Ui.dp(this, 24), Ui.dp(this, 24));
        nlp.gravity = Gravity.END;
        nlp.topMargin = Ui.dp(this, 8);
        right.addView(nav, nlp);
        card.addView(right, new LinearLayout.LayoutParams(-2, -2));

        card.setContentDescription(o.s.title+". Mostra opzioni percorso");
        card.setFocusable(true);
        card.setOnClickListener(new View.OnClickListener(){public void onClick(View v){stationActions(o.s);}});
        return card;
    }

    /** Due azioni esplicite: solo il pulsante Naviga richiede la navigazione. */
    private View routeActions(final Fuel.Station s,boolean featured){
        Button directions=Ui.button(this,"Indicazioni",Ui.TEXT_ONLY);
        Button navigate=Ui.button(this,"Naviga",featured?Ui.FILLED:Ui.OUTLINED);
        Ui.icon(directions,R.drawable.i_route);
        Ui.icon(navigate,R.drawable.i_nav);
        directions.setOnClickListener(new View.OnClickListener(){public void onClick(View v){openDirections(s);}});
        navigate.setOnClickListener(new View.OnClickListener(){public void onClick(View v){openMaps(s);}});
        return Ui.actionPair(this,directions,navigate);
    }

    private void stationActions(final Fuel.Station s){
        LinearLayout content=Ui.column(this);
        content.setPadding(Ui.dp(this,20),Ui.dp(this,8),Ui.dp(this,20),Ui.dp(this,16));
        content.addView(Ui.text(this,s.address==null?"":s.address,14,Ui.MUTED));
        content.addView(Ui.text(this,"Visualizza il percorso e i tempi prima di partire, oppure avvia direttamente la navigazione.",14,Ui.TEXT),Ui.wide(this,12));
        final AlertDialog dialog=new AlertDialog.Builder(this).setTitle(s.title).setView(content).setNegativeButton("Chiudi",null).create();
        Button directions=Ui.button(this,"Indicazioni",Ui.OUTLINED);
        Button navigate=Ui.button(this,"Naviga",Ui.FILLED);
        Ui.icon(directions,R.drawable.i_route);Ui.icon(navigate,R.drawable.i_nav);
        directions.setOnClickListener(new View.OnClickListener(){public void onClick(View v){dialog.dismiss();openDirections(s);}});
        navigate.setOnClickListener(new View.OnClickListener(){public void onClick(View v){dialog.dismiss();openMaps(s);}});
        content.addView(Ui.actionPair(this,directions,navigate),Ui.wide(this,16));dialog.show();
    }

    private void openDirections(Fuel.Station s){
        // Maps Directions URL: senza dir_action=navigate, mostra il percorso.
        Uri uri=Uri.parse("https://www.google.com/maps/dir/").buildUpon()
            .appendQueryParameter("api","1")
            .appendQueryParameter("destination",s.lat+","+s.lng)
            .appendQueryParameter("travelmode","driving").build();
        Intent maps=new Intent(Intent.ACTION_VIEW,uri);
        maps.setPackage("com.google.android.apps.maps");
        try{startActivity(maps);return;}catch(ActivityNotFoundException ignored){}
        try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}
        catch(ActivityNotFoundException e){Toast.makeText(this,"Nessuna app di mappe disponibile",Toast.LENGTH_LONG).show();}
    }

    private void openMaps(Fuel.Station s){
        Intent nav=new Intent(Intent.ACTION_VIEW,Uri.parse("google.navigation:q="+s.lat+","+s.lng+"&mode=d"));
        nav.setPackage("com.google.android.apps.maps");
        try{startActivity(nav);return;}catch(ActivityNotFoundException ignored){}
        openDirections(s);
    }

    private void recordRefuel(){
        final String vehicle=Garage.active(this),model=Prefs.carModel(this),details=Prefs.carDetails(this);
        RefuelEditor.show(this,null,entry->{
            if(!model.equals(Prefs.carModel(this))||!details.equals(Prefs.carDetails(this))||!Prefs.recordRefuel(this,vehicle,entry)){Toast.makeText(this,"Registrazione non riuscita: verifica il veicolo.",Toast.LENGTH_LONG).show();return false;}
            fullTank=false;Toast.makeText(this,"Rifornimento registrato",Toast.LENGTH_SHORT).show();render();return true;
        });
    }

    private void addRefuelButton(Ui.Page page) {
        page.setNavigation(0);
    }

    // ---------- Primo avvio ----------

    private void welcome() {
        final Ui.Page page = Ui.page(this, "Benvenuto", false);
        LinearLayout col = page.content;
        TextView q = Ui.text(this, "Quanto spendi di solito per un pieno?", 28, Ui.TEXT);
        q.setPadding(Ui.dp(this, 4), Ui.dp(this, 24), Ui.dp(this, 4), Ui.dp(this, 12));
        col.addView(q);
        TextView why = Ui.text(this, "Mi serve per capire se vale la pena fare più strada per un distributore più "
                + "economico. Puoi cambiarla quando vuoi dalle Impostazioni; dopo 10 rifornimenti registrati "
                + "la calcolo io.", 15, Ui.MUTED);
        why.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), Ui.dp(this, 24));
        col.addView(why);

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setText(Fuel.n1(Prefs.manualEuros(this)));
        input.setSelection(input.getText().length());
        col.addView(Ui.field(this, "Euro per pieno", input, null), Ui.wide(this, 0));

        LinearLayout chips = Ui.row(this);
        int[] quick = {10, 20, 30, 50};
        for (int i = 0; i < quick.length; i++) {
            final int amount = quick[i];
            TextView c = Ui.chip(this, amount + " €", false);
            c.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    input.setText(String.valueOf(amount));
                    input.setSelection(input.getText().length());
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) lp.leftMargin = Ui.dp(this, 8);
            chips.addView(c, lp);
        }
        col.addView(chips, Ui.wide(this, 16));

        Button go = Ui.button(this, "Continua", Ui.FILLED);
        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                double e;
                try {
                    e = Double.parseDouble(input.getText().toString().trim().replace(',', '.'));
                } catch (NumberFormatException ex) {
                    e = 0;
                }
                if (e <= 0 || e > 500) {
                    Toast.makeText(MainActivity.this, "Scrivi una cifra in euro", Toast.LENGTH_SHORT).show();
                    return;
                }
                Prefs.setManualEuros(MainActivity.this, e);
                Prefs.setSetupDone(MainActivity.this, true);
                start(false);
                checkPriceCache();ui.removeCallbacks(priceTick);ui.postDelayed(priceTick,60000L);
                render();
            }
        });
        page.bottom.setVisibility(View.VISIBLE);
        page.bottom.addView(go, new LinearLayout.LayoutParams(-1, -2));
        Button restore=Ui.button(this,"Ho già un backup",Ui.TEXT_ONLY);restore.setOnClickListener(new View.OnClickListener(){public void onClick(View v){startActivity(new Intent(MainActivity.this,BackupActivity.class));}});page.bottom.addView(restore,Ui.wide(this,4));
    }
}
