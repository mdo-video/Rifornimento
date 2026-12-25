package com.mdovideo.rifornimento;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.io.*;

public class TripActivity extends ThemedActivity {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private EditText origin,destination,amount;
    private Button fullButton,calculate;
    private Switch roundButton;
    private TextView status;
    private LinearLayout results;
    private boolean round=true,full,automatic=true,busy;
    private LinearLayout tripForm,tripOptions;
    private TextView optionsLabel,mapStatus,profileLabel,vehicleLabel,tripFuelLabel;
    private Button editTrip;
    private TextView reserveLabel,routingLabel,routingAttribution,routingDetails;
    private int plannedReserve=15;
    private boolean dualAuto=true;
    private boolean mixed(){return dualAuto&&Prefs.supportedFuels(this).length==2;}
    private TripDual.Tank[] dualTanks(int percent){int[] f=Prefs.supportedFuels(this);if(f.length!=2)return null;TripDual.Tank[] t=new TripDual.Tank[2];for(int i=0;i<2;i++)t[i]=new TripDual.Tank(f[i],Prefs.tankCapacityFor(this,f[i]),Prefs.fillLevelFor(this,f[i]),Prefs.consumptionFor(this,f[i]),Prefs.manualRangeFor(this,f[i]),percent);return t;}
    private String dualLabel(){return mixed()?"Automatica":Fuel.NAMES[Prefs.fuel(this)];}
    private void pickTripFuel(){int[] fuels=Prefs.supportedFuels(this);if(fuels.length!=2)return;Ui.choiceSheet(this,"Alimentazione viaggio","Automatica usa entrambi i serbatoi senza consumare la riserva impostata.",new String[]{"Automatica","Solo "+Fuel.NAMES[fuels[0]],"Solo "+Fuel.NAMES[fuels[1]]},null,null,mixed()?0:Prefs.fuel(this)==fuels[0]?1:2,(d,n)->{if(n==0){dualAuto=true;refreshVehicleLabel();results.removeAllViews();status.setText("");}else if(n==1||n==2){VehicleParameters.changeFuel(this,fuels[n-1],()->{dualAuto=false;refreshVehicleLabel();results.removeAllViews();status.setText("");});}});}
    private boolean prepareDual(){
        VehicleParameters.fillMissing(this);
        for(int fuel:Prefs.supportedFuels(this)){
            if(Prefs.tankCapacityFor(this,fuel)<=0||!(Prefs.consumptionFor(this,fuel)>0)||VehicleParameters.tankConflictFor(this,fuel)||VehicleParameters.consumptionConflictFor(this,fuel)||Prefs.consumptionSourceFor(this,fuel).contains("da verificare")){
                status.setText("Verifica capacità e consumo "+Fuel.NAMES[fuel]+" nel Garage prima del calcolo automatico.");
                Ui.choiceSheet(this,"Completa dati "+Fuel.NAMES[fuel],"Per usare entrambi i serbatoi servono dati attendibili.",new String[]{"Apri Garage","Usa un solo carburante"},null,null,-1,(d,n)->{if(n==0)startActivity(new Intent(this,GarageActivity.class));else if(n==1)pickTripFuel();});return false;
            }
            if(Prefs.fillLevelFor(this,fuel)<0){VehicleParameters.pickLevel(this,fuel,()->{refreshVehicleLabel();begin();});return false;}
        }
        return true;
    }
    private int workProgress;
    private android.graphics.drawable.Drawable idleButtonBackground;
    private android.graphics.drawable.ClipDrawable progressFill;
    private int generation;
    private Thread worker;
    private LocationManager lm;
    private LocationListener listener;
    private TripRouting.Place start,end;
    private static final String ATTRIBUTION="Percorsi: "+TripRouting.CREDIT;
    @Override public void onCreate(Bundle state){super.onCreate(state);build();}
    private android.content.SharedPreferences config(){return getSharedPreferences("trip_private",MODE_PRIVATE);}
    private static final String[] TRIP_PROFILES={"Equilibrato","Economico","Veloce","Evita pedaggi"};
    private int tripPolicy(){return TripLogic.policy(config().getInt("trip_policy",0));}
    private void pickProfile(){
        Ui.choiceSheet(this,"Stile di viaggio","Le preferenze valgono per la pianificazione; traffico non disponibile; i pedaggi sono indicativi quando il percorso fornisce i dati.",TRIP_PROFILES,new String[]{"Equilibrio tra costo e tempo","Preferisce consumi e spesa contenuti","Priorità ai tempi e alle deviazioni brevi","Evita strade a pedaggio quando possibile"},null,tripPolicy(),new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){
            if(n<0||n>=TRIP_PROFILES.length)return;
            config().edit().putInt("trip_policy",n).apply();refreshRoutingLabels();results.removeAllViews();status.setText("");
        }});
    }
    private void refreshRoutingLabels(){
        if(profileLabel!=null)profileLabel.setText("Stile: "+TRIP_PROFILES[tripPolicy()]+" ▾");refreshTripOptions();
        boolean local=TripRouting.offline(this);
        if(routingLabel!=null)routingLabel.setText("Motore percorsi: "+(local?(TripRouting.embedded(this)?"BRouter integrato (beta)":"BRouter offline (app esterna)"):TripRouting.BASE.equals(TripRouting.endpoint(this))?"OSRM online (beta)":"OSRM dedicato")+" ▾");
        if(mapStatus!=null)mapStatus.setText(TripRouting.embedded(this)?(EmbeddedRouting.maps(this).length>0?"Mappe offline · "+EmbeddedRouting.maps(this).length+" zone disponibili":"Scarica le mappe offline"):"Modalità percorsi alternativa attiva");
        if(routingAttribution!=null)routingAttribution.setText(TripRouting.attribution(this));
        if(routingDetails!=null)routingDetails.setText(local?(TripRouting.embedded(this)?"Motore integrato · "+EmbeddedRouting.maps(this).length+" mappe importate · nessuna quota routing":"BRouter locale · app esterna e mappe necessarie"):TripRouting.BASE.equals(TripRouting.endpoint(this))?"Beta pubblica: "+TripRouting.remaining(this)+"/60 richieste disponibili oggi":"Server OSRM dedicato configurato");
    }
    private void openMaps(){startActivity(new Intent(this,RoutingMapsActivity.class));}
    @Override protected void onResume(){super.onResume();refreshRoutingLabels();if(!busy)refreshVehicleLabel();}
    private void pickRouting(){
        Ui.choiceSheet(this,"Motore percorsi","Motore integrato senza app esterna; scarica prima le mappe stradali. Il motore companion resta disponibile per confronto.",new String[]{"BRouter integrato (sperimentale)","BRouter offline (app esterna)","OSRM online","Gestione mappe integrate"},new String[]{"Calcolo nel singolo APK","Mantiene la modalità già testata","Server pubblico beta oppure dedicato","Scarica o importa i file .rd5"},null,TripRouting.embedded(this)?0:TripRouting.offline(this)?1:2,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){
            if(n==3){openMaps();return;}
            config().edit().putBoolean("routing_brouter",n!=2).putBoolean("routing_embedded",n==0).apply();refreshRoutingLabels();results.removeAllViews();
            status.setText(n==0?"Motore integrato selezionato. Scarica le mappe, se mancanti.":n==1?"BRouter esterno selezionato.":"OSRM selezionato.");
            if(n==0&&EmbeddedRouting.maps(TripActivity.this).length==0)openMaps();
        }});
    }
    private void openBRouter(){
        try{startActivity(new Intent().setClassName(BRouterRouting.PACKAGE,BRouterRouting.PACKAGE+".BRouterActivity"));}
        catch(Exception e){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://f-droid.org/packages/btools.routingapp/")));}catch(Exception ignored){status.setText("Installa BRouter da F-Droid.");}}
    }
    private void configureRouting(){
        final EditText field=new EditText(this);field.setSingleLine(true);field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);field.setHint("https://server.example/route/v1/driving/");String current=TripRouting.endpoint(this);if(!TripRouting.BASE.equals(current))field.setText(current);
        final AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Server percorsi").setMessage("La beta usa il servizio pubblico con 60 richieste al giorno. Per uso commerciale serve un endpoint OSRM dedicato e autorizzato. Le coordinate del viaggio saranno inviate al server che configuri. Lascia vuoto per tornare alla beta. Non inserire credenziali o token.").setView(field).setPositiveButton("Salva",null).setNegativeButton("Annulla",null).create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener(){public void onShow(DialogInterface d){dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener(){public void onClick(View v){try{String value=TripRouting.validateEndpoint(field.getText().toString());config().edit().putString("routing_endpoint",TripRouting.BASE.equals(value)?"":value).apply();dialog.dismiss();refreshRoutingLabels();results.removeAllViews();status.setText("Server aggiornato. Seleziona OSRM per utilizzarlo.");}catch(Exception e){field.setError(e.getMessage()==null?"Endpoint non valido":e.getMessage());}}});}});dialog.show();
    }
    private String previousOrigin="",previousDestination="";
    private TripRouting.Place chosenOrigin,chosenDestination;
    private void build(){
        Ui.Page page=Ui.page(this,"Pianifica viaggio",false);
        LinearLayout tabs=Ui.row(this);tabs.addView(Ui.chip(this,"Pianifica",true));
        TextView obdTab=Ui.chip(this,"Storico OBD",false);obdTab.setOnClickListener(v->startActivity(new Intent(this,ObdTripsActivity.class)));
        tabs.addView(obdTab);page.content.addView(tabs);
        LinearLayout[] panes=Ui.split(page.content,.43f);
        LinearLayout c=panes[0],plan=panes[1];
        tripForm=Ui.column(this);c.addView(tripForm);
        LinearLayout routeCard=Ui.card(this);tripForm.addView(routeCard);
        origin=new EditText(this);origin.setSingleLine(true);origin.setHint("Posizione attuale");
        if(getIntent().getBooleanExtra("widget_trip",false)){origin.setText(FuelWidgets.lastTripOrigin(this));round=FuelWidgets.lastTripRound(this);}
        destination=new EditText(this);destination.setSingleLine(true);destination.setHint("Dove vuoi andare?");if(getIntent().getBooleanExtra("widget_trip",false))destination.setText(FuelWidgets.lastTripDestination(this));
        routeCard.addView(addressRow("Partenza",origin,R.drawable.i_locate));
        View divider=new View(this);divider.setBackgroundColor(Ui.OUTLINE_VARIANT);
        LinearLayout.LayoutParams rule=new LinearLayout.LayoutParams(-1,Ui.dp(this,1));rule.topMargin=Ui.dp(this,6);rule.bottomMargin=Ui.dp(this,6);routeCard.addView(divider,rule);
        routeCard.addView(addressRow("Destinazione",destination,R.drawable.i_location));Ui.rule(routeCard,0);
        Button itinerary=Ui.button(this,"Viaggio con più destinazioni",Ui.OUTLINED);itinerary.setOnClickListener(v->{if(busy)return;Intent i=new Intent(this,ItineraryActivity.class);i.putExtra("start",origin.getText().toString());i.putExtra("end",destination.getText().toString());i.putExtra("round",round);i.putExtra("dual",dualAuto);i.putExtra("purchase",automatic?0:full?1:2);startActivity(i);});
        amount=new EditText(this);amount.setSingleLine(true);amount.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);amount.setText(Fuel.e2(Prefs.budget(this)));
        roundButton=Ui.toggle(this,round);fullButton=tripChip(budgetLabel(),false);
        LinearLayout roundRow=Ui.settingRow(this,R.drawable.i_route,"Andata e ritorno","Calcola anche il rientro",0,roundButton,v->{
            if(!busy){round=!round;roundButton.setChecked(round);refreshTripOptions();results.removeAllViews();status.setText("");}
        });routeCard.addView(roundRow);
        fullButton.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(!busy)editBudget();}});
        vehicleLabel=Ui.text(this,"",13,Ui.MUTED);refreshVehicleLabel();
        LinearLayout optionCard=Ui.card(this);tripForm.addView(optionCard,Ui.wide(this,12));optionsLabel=Ui.text(this,"",16,Ui.TEXT);optionsLabel.setMinHeight(Ui.dp(this,44));optionsLabel.setGravity(Gravity.CENTER_VERTICAL);optionCard.addView(optionsLabel);
        tripOptions=Ui.column(this);tripOptions.setVisibility(View.GONE);optionCard.addView(tripOptions);tripOptions.addView(vehicleLabel);tripOptions.addView(fullButton,Ui.wide(this,4));tripOptions.addView(itinerary,Ui.wide(this,8));refreshTripOptions();
        if(Prefs.supportedFuels(this).length>1){tripFuelLabel=Ui.text(this,"Carburante: "+dualLabel()+" ▾",14,Ui.ACCENT);tripFuelLabel.setMinHeight(Ui.dp(this,44));tripFuelLabel.setGravity(Gravity.CENTER_VERTICAL);tripFuelLabel.setOnClickListener(v->{if(!busy)pickTripFuel();});tripOptions.addView(tripFuelLabel);}
        optionsLabel.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(busy)return;boolean open=tripOptions.getVisibility()!=View.VISIBLE;tripOptions.setVisibility(open?View.VISIBLE:View.GONE);refreshTripOptions();}});
        reserveLabel=Ui.text(this,"Riserva minima "+Prefs.tripReserve(this)+"% ▾",13,Ui.ACCENT);reserveLabel.setMinHeight(Ui.dp(this,44));reserveLabel.setGravity(Gravity.CENTER_VERTICAL);reserveLabel.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(!busy)TripOptions.reserve(TripActivity.this,new Runnable(){public void run(){reserveLabel.setText("Riserva minima "+Prefs.tripReserve(TripActivity.this)+"% ▾");results.removeAllViews();status.setText("");}});}});tripOptions.addView(reserveLabel);
        profileLabel=Ui.text(this,"",13,Ui.ACCENT);profileLabel.setMinHeight(Ui.dp(this,44));profileLabel.setGravity(Gravity.CENTER_VERTICAL);profileLabel.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(!busy)pickProfile();}});tripOptions.addView(profileLabel);
        routingLabel=Ui.text(this,"",13,Ui.ACCENT);routingLabel.setMinHeight(Ui.dp(this,44));routingLabel.setGravity(Gravity.CENTER_VERTICAL);routingLabel.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(!busy)pickRouting();}});tripOptions.addView(routingLabel);
        calculate=Ui.button(this,"Calcola viaggio",Ui.FILLED);calculate.setTextSize(16);calculate.setMinimumHeight(Ui.dp(this,52));calculate.setMinHeight(Ui.dp(this,52));tripForm.addView(calculate,Ui.wide(this,12));idleButtonBackground=calculate.getBackground();
        mapStatus=Ui.text(this,"",12,Ui.MUTED);mapStatus.setGravity(Gravity.CENTER);mapStatus.setMinHeight(Ui.dp(this,44));mapStatus.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(!busy)openMaps();}});tripForm.addView(mapStatus);
        editTrip=Ui.button(this,"Modifica viaggio",Ui.TEXT_ONLY);editTrip.setVisibility(View.GONE);c.addView(editTrip);
        editTrip.setOnClickListener(new View.OnClickListener(){public void onClick(View w){tripForm.setVisibility(View.VISIBLE);editTrip.setVisibility(View.GONE);}});
        status=Ui.text(this,"",13,Ui.MUTED);plan.addView(status,Ui.wide(this,12));
        results=Ui.column(this);plan.addView(results,Ui.wide(this,4));
        final LinearLayout about=Ui.column(this);about.setVisibility(View.GONE);
        TextView info=Ui.text(this,"Informazioni e impostazioni avanzate ▾",12,Ui.MUTED);info.setGravity(Gravity.CENTER_VERTICAL);info.setMinHeight(Ui.dp(this,48));info.setOnClickListener(new View.OnClickListener(){public void onClick(View w){about.setVisibility(about.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);}});plan.addView(info,Ui.wide(this,8));
        routingDetails=Ui.text(this,"",11,Ui.MUTED);about.addView(routingDetails);
        TextView mapsSetup=Ui.text(this,"Gestione mappe integrate",13,Ui.ACCENT);mapsSetup.setMinHeight(Ui.dp(this,44));mapsSetup.setGravity(Gravity.CENTER_VERTICAL);mapsSetup.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(!busy)openMaps();}});about.addView(mapsSetup);
        TextView localSetup=Ui.text(this,"BRouter esterno (avanzate)",13,Ui.ACCENT);localSetup.setMinHeight(Ui.dp(this,44));localSetup.setGravity(Gravity.CENTER_VERTICAL);localSetup.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(!busy)openBRouter();}});about.addView(localSetup);
        TextView provider=Ui.text(this,"Configura server percorsi",13,Ui.ACCENT);provider.setMinHeight(Ui.dp(this,44));provider.setGravity(Gravity.CENTER_VERTICAL);provider.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(!busy)configureRouting();}});about.addView(provider);
        TextView fix=Ui.text(this,"Correggi la mappa",12,Ui.ACCENT);fix.setMinHeight(Ui.dp(this,44));fix.setGravity(Gravity.CENTER_VERTICAL);fix.setOnClickListener(new View.OnClickListener(){public void onClick(View w){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.openstreetmap.org/")));}catch(Exception ignored){}}});about.addView(fix);plan.addView(about);
        // Attribution stays visible even when technical details are collapsed.
        routingAttribution=Ui.text(this,"",10,Ui.MUTED);plan.addView(routingAttribution,Ui.wide(this,2));refreshRoutingLabels();
        calculate.setOnClickListener(new View.OnClickListener(){public void onClick(View w){if(busy){cancel();return;}begin();}});
        page.setNavigation(3);
        android.text.TextWatcher invalidate=new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){if(!busy){results.removeAllViews();status.setText("");}}public void afterTextChanged(android.text.Editable e){}};origin.addTextChangedListener(invalidate);destination.addTextChangedListener(invalidate);
        c.setFocusableInTouchMode(true);c.requestFocus();
    }
    private LinearLayout addressRow(String label,EditText input,int icon){
        LinearLayout row=Ui.row(this);row.setMinimumHeight(Ui.dp(this,70));
        ImageView image=new ImageView(this);image.setImageResource(icon);image.setColorFilter(Ui.ACCENT);image.setScaleType(ImageView.ScaleType.CENTER);image.setBackground(Ui.shape(this,Ui.PRIMARY_CONTAINER,12));
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(Ui.dp(this,38),Ui.dp(this,38));ip.rightMargin=Ui.dp(this,14);row.addView(image,ip);
        LinearLayout text=Ui.column(this);text.addView(Ui.text(this,label,13,Ui.MUTED));
        input.setBackground(null);input.setPadding(0,Ui.dp(this,5),0,Ui.dp(this,6));input.setTextSize(14);input.setTextColor(Ui.TEXT);input.setHintTextColor(Ui.TEXT);input.setMinHeight(Ui.dp(this,44));input.setMinimumHeight(Ui.dp(this,44));
        input.setContentDescription(label);text.addView(input,new LinearLayout.LayoutParams(-1,-2));row.addView(text,new LinearLayout.LayoutParams(0,-2,1));return row;
    }
    private void refreshTripOptions(){if(optionsLabel!=null&&tripOptions!=null)optionsLabel.setText("Opzioni viaggio "+(tripOptions.getVisibility()==View.VISIBLE?"▴":"›")+"\nProfilo "+TRIP_PROFILES[tripPolicy()]+" · "+dualLabel());}
    private Button tripChip(String label,boolean filled){
        Button b=Ui.button(this,label,filled?Ui.TONAL:Ui.OUTLINED);b.setTextSize(14);b.setTextColor(Ui.TEXT);b.setMinHeight(Ui.dp(this,52));b.setMinimumHeight(Ui.dp(this,52));
        android.graphics.drawable.GradientDrawable bg=Ui.shape(this,filled?Ui.CONTAINER_HIGH:android.graphics.Color.TRANSPARENT,14);
        if(!filled)bg.setStroke(Ui.dp(this,1),Ui.OUTLINE_VARIANT);b.setBackground(Ui.ripple(bg,Ui.shape(this,android.graphics.Color.WHITE,14)));return b;
    }
    private String budgetLabel(){return automatic?"Solo il necessario ▾":full?"Pieno ▾":"Budget "+amount.getText().toString().replaceFirst(",00$","")+" € ▾";}
    private void editBudget(){
        Ui.choiceSheet(this,"Rifornimento",null,new String[]{"Importo in euro","Fai il pieno","Solo il necessario"},new String[]{"Importo complessivo del viaggio","Riempie il serbatoio alle soste necessarie","Acquista solo se serve per il viaggio"},null,automatic?2:full?1:0,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){
            if(n==1||n==2){full=n==1;automatic=n==2;fullButton.setText(budgetLabel());results.removeAllViews();status.setText("");return;}
            Ui.askNumber(TripActivity.this,"Budget",null,"Euro",amount.getText().toString(),500,new Ui.NumberCallback(){public void onNumber(double value){if(!Double.isFinite(value))return;full=false;automatic=false;amount.setText(Fuel.e2(value));fullButton.setText(budgetLabel());results.removeAllViews();status.setText("");}});
        }});
    }
    private static int blend(int a,int b,float f){
        return android.graphics.Color.rgb(Math.round(android.graphics.Color.red(a)*(1-f)+android.graphics.Color.red(b)*f),Math.round(android.graphics.Color.green(a)*(1-f)+android.graphics.Color.green(b)*f),Math.round(android.graphics.Color.blue(a)*(1-f)+android.graphics.Color.blue(b)*f));
    }
    private void phase(int level,String title,String message){
        if(!busy)return;
        workProgress=Math.max(workProgress,Math.min(10000,Math.max(0,level)));
        if(progressFill!=null)progressFill.setLevel(workProgress);
        android.text.SpannableString caption=new android.text.SpannableString(title+"\nTocca per annullare");
        caption.setSpan(new android.text.style.RelativeSizeSpan(.78f),title.length()+1,caption.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        calculate.setText(caption);
        calculate.setContentDescription(title+". "+message+". Tocca per annullare il calcolo.");
        status.setText(message);
    }
    private void setBusy(boolean b){
        busy=b;
        if(b){
            workProgress=0;
            android.graphics.drawable.GradientDrawable track=Ui.shape(this,blend(Ui.ACCENT,Ui.ON_ACCENT,.27f),24);
            progressFill=new android.graphics.drawable.ClipDrawable(Ui.shape(this,Ui.ACCENT,24),Gravity.LEFT,android.graphics.drawable.ClipDrawable.HORIZONTAL);
            android.graphics.drawable.LayerDrawable layered=new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{track,progressFill});
            calculate.setBackground(Ui.ripple(layered,Ui.shape(this,android.graphics.Color.WHITE,24)));
            phase(0,"Ricerca indirizzi","Cerco partenza e destinazione…");
        }else{
            calculate.setBackground(idleButtonBackground);progressFill=null;
            calculate.setText("Calcola viaggio");calculate.setContentDescription(null);
        }
        calculate.setPadding(Ui.dp(this,16),Ui.dp(this,8),Ui.dp(this,16),Ui.dp(this,8));
        origin.setEnabled(!b);destination.setEnabled(!b);amount.setEnabled(!b);roundButton.setEnabled(!b);fullButton.setEnabled(!b);reserveLabel.setEnabled(!b);
    }
    private void cancel(){generation++;if(worker!=null)worker.interrupt();stopLocation();setBusy(false);status.setText("Calcolo annullato.");}
    private void fail(int token,String message){if(token!=generation||isDestroyed())return;stopLocation();setBusy(false);status.setText(message);}
    private void routingFailed(int token,Exception error,double euros){routingFailed(token,error,euros,true);}
    private void routingFailed(int token,Exception error,double euros,boolean autoCity){
        fail(token,"Calcolo non riuscito. "+safe(error));
        if(token!=generation||isDestroyed()||!(error instanceof RoutingFailure))return;
        RoutingFailure failure=(RoutingFailure)error;
        if(autoCity&&failure.kind==RoutingFailure.END&&TripRouting.embedded(this)&&start!=null&&end!=null&&end.locality){recoverArrival(start,end,euros);return;}
        LinearLayout help=Ui.card(this);
        if(failure.kind==RoutingFailure.MISSING&&!failure.tile.isEmpty()){
            Button maps=Ui.button(this,"Scarica mappa "+failure.tile,Ui.FILLED);
            maps.setOnClickListener(v->{Intent intent=new Intent(this,RoutingMapsActivity.class);intent.putExtra("missing_tile",failure.tile);startActivity(intent);});
            help.addView(maps,Ui.wide(this,4));
        }else if(failure.kind==RoutingFailure.DAMAGED){
            Button maps=Ui.button(this,"Gestisci mappe",Ui.OUTLINED);Ui.icon(maps,R.drawable.i_route);maps.setOnClickListener(v->openMaps());help.addView(maps,Ui.wide(this,4));
        }
        if(failure.endpointFailure()){
            final String originText=origin.getText().toString(),destinationText=destination.getText().toString();
            if(failure.kind==RoutingFailure.END&&TripRouting.embedded(this)&&start!=null&&end!=null){
                final TripRouting.Place from=start,target=end;
                Button recover=Ui.button(this,target.locality?"Cerca un arrivo in città":"Cerca un arrivo raggiungibile",Ui.FILLED);
                recover.setOnClickListener(v->{
                    if(token!=generation||busy)return;
                    if(!originText.equals(origin.getText().toString())||!destinationText.equals(destination.getText().toString())){begin();return;}
                    recoverArrival(from,target,euros);
                });help.addView(recover,Ui.wide(this,4));
            }
            Button edit=Ui.button(this,failure.kind==RoutingFailure.START?"Cambia partenza":"Cambia destinazione",Ui.OUTLINED);
            edit.setOnClickListener(v->{if(busy)return;results.removeAllViews();status.setText("Inserisci un indirizzo stradale preciso.");
                EditText field=failure.kind==RoutingFailure.START?origin:destination;
                if(failure.kind==RoutingFailure.START){chosenOrigin=null;previousOrigin="";}else{chosenDestination=null;previousDestination="";}
                field.requestFocus();field.selectAll();((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(field,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            });help.addView(edit,Ui.wide(this,4));
        }
        if(!failure.detail.isEmpty()){
            Button details=Ui.button(this,"Dettagli errore",Ui.TEXT_ONLY);
            details.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("Diagnostica BRouter").setMessage(failure.detail).setPositiveButton("Chiudi",null).show());
            help.addView(details,Ui.wide(this,4));
        }
        if(help.getChildCount()>0)results.addView(help,Ui.wide(this,4));
    }
    private void recoverArrival(final TripRouting.Place from,final TripRouting.Place target,final double euros){
        if(!TripRouting.embedded(this)||busy)return;
        final boolean rtn=round;final int policy=tripPolicy();
        results.removeAllViews();setBusy(true);final int token=++generation;
        phase(0,"Ricerca arrivo",target.locality?"Cerco un accesso stradale vicino al centro…":"Verifico punti vicini alla destinazione…");
        final TripRouting api=new TripRouting(this);
        worker=new Thread(()->{
            try{
                final TripRouting.Place alternative=api.recoverArrival(from,target,rtn,(done,total)->progress(token,TripLogic.progressLevel(0,9700,done,total),"Ricerca arrivo · "+done+"/"+total,"Verifico la rete stradale locale…"));
                ui.post(()->{
                    if(token!=generation||isDestroyed()||isFinishing())return;
                    setBusy(false);
                    if(alternative==null){chosenDestination=null;previousDestination="";status.setText("Nessun arrivo alternativo verificato entro "+(target.locality?"1,5 km dal centro":"400 m dall'indirizzo")+". Scegli una via o un parcheggio accessibile.");destination.requestFocus();return;}
                    if(policy!=tripPolicy()||rtn!=round||!TripRouting.embedded(this)){status.setText("Opzioni cambiate. Pianifica nuovamente.");return;}
                    status.setText("Trovato un arrivo alternativo.");
                    showAlternateArrival(token,alternative,rtn);

                });
            }catch(Exception e){if(!Thread.currentThread().isInterrupted())ui.post(()->routingFailed(token,e,euros,false));}
        },"trip-arrival-recovery");worker.start();
    }
    private void showAlternateArrival(int token,TripRouting.Place alternative,boolean rtn){
        final Dialog sheet=new Dialog(this);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout content=Ui.column(this);
        android.graphics.drawable.GradientDrawable surface=Ui.shape(this,Ui.CONTAINER_HIGH,0);float r=Ui.dp(this,28);surface.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});content.setBackground(surface);
        content.setPadding(Ui.dp(this,20),Ui.dp(this,12),Ui.dp(this,20),Ui.dp(this,16));
        View handle=new View(this);handle.setBackground(Ui.shape(this,Ui.OUTLINE,4));LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(Ui.dp(this,32),Ui.dp(this,4));hp.gravity=Gravity.CENTER_HORIZONTAL;content.addView(handle,hp);
        content.addView(heading("Arrivo alternativo",24),Ui.wide(this,18));
        content.addView(heading(alternative.displayName,20),Ui.wide(this,12));
        content.addView(Ui.text(this,"A circa "+alternative.alternativeMeters+" m dal punto originale",14,Ui.ACCENT),Ui.wide(this,4));
        content.addView(Ui.text(this,"Il punto originale non è raggiungibile con il percorso calcolato. Abbiamo trovato un arrivo nelle vicinanze.",15,Ui.TEXT),Ui.wide(this,14));
        content.addView(Ui.text(this,"Percorso stradale verificato"+(rtn?" in entrambe le direzioni":"")+". Controlla accesso, eventuale ZTL e parcheggio.",13,Ui.MUTED),Ui.wide(this,8));
        Button use=Ui.button(this,"Continua verso questo punto",Ui.FILLED);content.addView(use,Ui.wide(this,16));
        use.setOnClickListener(v->{
            if(token!=generation||busy||isDestroyed()||isFinishing()){sheet.dismiss();return;}
            // Keep the accepted coordinate as the actual destination; the readable label is independent.
            String coords=String.format(Locale.US,"%.6f, %.6f",alternative.point.lat,alternative.point.lng);
            destination.setText(coords);previousDestination=coords;chosenDestination=alternative;
            sheet.dismiss();status.setText("Arrivo alternativo selezionato.");begin();
        });
        Button map=Ui.button(this,"Visualizza sulla mappa",Ui.OUTLINED);content.addView(map,Ui.wide(this,8));map.setOnClickListener(v->{
            String coords=String.format(Locale.US,"%.6f,%.6f",alternative.point.lat,alternative.point.lng);
            try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("geo:"+coords+"?q="+Uri.encode(coords))));}
            catch(ActivityNotFoundException e){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.google.com/maps/search/?api=1&query="+Uri.encode(coords))));}catch(Exception ignored){Toast.makeText(this,"Mappe non disponibili",Toast.LENGTH_SHORT).show();}}
        });
        Button cancel=Ui.button(this,"Annulla",Ui.TEXT_ONLY);content.addView(cancel,Ui.wide(this,6));cancel.setOnClickListener(v->sheet.dismiss());
        sheet.setOnDismissListener(d->{if(token==generation&&!busy&&chosenDestination!=alternative)status.setText("Destinazione originale mantenuta.");});
        ScrollView scroll=new ScrollView(this);scroll.addView(content);sheet.setContentView(scroll);
        Window win=sheet.getWindow();if(win!=null){win.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));win.setGravity(Gravity.BOTTOM);win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);WindowManager.LayoutParams wp=win.getAttributes();wp.dimAmount=.45f;win.setAttributes(wp);win.setWindowAnimations(R.style.SheetMotion);}
        sheet.show();if(win!=null)win.setLayout(Ui.dialogWidth(this),-2);
    }
    private void refreshVehicleLabel(){if(vehicleLabel==null)return;refreshTripOptions();if(tripFuelLabel!=null)tripFuelLabel.setText("Carburante: "+dualLabel()+" ▾");
        int fuel=Prefs.fuel(this),level=Prefs.fillLevel(this),rangeKm=Prefs.rangeKm(this);
        String vehicle=Prefs.carModel(this).isEmpty()?"Veicolo non configurato":Ui.shortVehicle(Prefs.carModel(this));
        if(mixed()){StringBuilder info=new StringBuilder(vehicle+" · Automatica");for(int f:Prefs.supportedFuels(this)){int l=Prefs.fillLevelFor(this,f);info.append("\n").append(Fuel.NAMES[f]).append(" ").append(l>=0?l+"%":"da impostare");}vehicleLabel.setText(info.toString());return;}
        vehicleLabel.setText(vehicle+" · "+Fuel.NAMES[fuel]+(level>=0?" · "+level+"%":"")+(rangeKm>=0?" · "+(Prefs.manualRange(this)>=0?"":"≈ ")+rangeKm+" km":""));
    }
    private void begin(){
        String dest=destination.getText().toString().trim(),from=origin.getText().toString().trim();
        if(dest.isEmpty()){destination.setError("Inserisci la destinazione");return;}
        double budget=0;try{budget=Double.parseDouble(amount.getText().toString().trim().replace(',','.'));}catch(Exception ignored){}
        if(!full&&!automatic&&!(budget>0&&budget<=500)){amount.setError("Importo non valido");return;}
        if(mixed()){if(!prepareDual())return;}else if(!VehicleParameters.readyForTrip(this,()->{refreshVehicleLabel();begin();}))return;
        refreshVehicleLabel();
        if(!mixed()&&(full||automatic)&&(Prefs.tankCapacity(this)<=0||Prefs.fillLevel(this)<0)){status.setText("Imposta capacità e livello del serbatoio dalla Home.");return;}
        if(!TripRouting.embedded(this)&&(tripPolicy()==TripLogic.AVOID_TOLLS||tripPolicy()==TripLogic.ECONOMY)){status.setText("Per questo stile seleziona il motore integrato nelle Opzioni viaggio.");return;}
        if(TripRouting.embedded(this)&&EmbeddedRouting.maps(this).length==0){status.setText("Scarica le mappe per pianificare il viaggio.");openMaps();return;}
        if(!TripRouting.offline(this)&&!config().getBoolean("routing_beta_consent",false)){
            Ui.choiceSheet(this,"Calcolo del viaggio","Per calcolare il percorso, gli indirizzi vengono cercati tramite il servizio Android e le coordinate vengono inviate a OSRM / FOSSGIS. Il servizio pubblico può registrare le richieste. Nessun account o chiave.",
                new String[]{"Continua","Non ora"},null,new int[]{R.drawable.i_route,0},-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){if(n==0){config().edit().putBoolean("routing_beta_consent",true).apply();begin();}}});return;
        }
        results.removeAllViews();setBusy(true);final int token=++generation;final String target=dest;final double euros=budget;
        if(!from.isEmpty()){if(from.equalsIgnoreCase(previousOrigin)&&chosenOrigin!=null){start=chosenOrigin;resolveDestination(token,target,euros);}else{final String query=from;resolve(token,query,"Scegli partenza",new PlaceCallback(){public void picked(TripRouting.Place p){previousOrigin=query;chosenOrigin=p;start=p;resolveDestination(token,target,euros);}});}}
        else locate(token,target,euros);
    }
    private interface PlaceCallback{void picked(TripRouting.Place p);}
    private void resolve(final int token,final String query,final String title,final PlaceCallback callback){
        phase(title.equals("Scegli destinazione")?500:0,"Ricerca indirizzi","Cerco "+query+"…");final TripRouting api=new TripRouting(this);
        worker=new Thread(new Runnable(){public void run(){
            try{final List<TripRouting.Place> places=api.search(query);ui.post(new Runnable(){public void run(){
                if(token!=generation||isDestroyed())return;if(places.isEmpty()){fail(token,"Indirizzo non trovato. Specifica comune e provincia oppure inserisci le coordinate.");return;}
                String[] labels=new String[places.size()];for(int i=0;i<labels.length;i++)labels[i]=places.get(i).label;
                final boolean[] picked={false};
                final Dialog sheet=Ui.choiceSheet(TripActivity.this,title,null,labels,null,null,-1,new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int n){picked[0]=true;callback.picked(places.get(n));}});
                // Selection dismisses before the callback; a short posted check detects cancellation.
                sheet.setOnDismissListener(new DialogInterface.OnDismissListener(){public void onDismiss(DialogInterface d){ui.post(new Runnable(){public void run(){if(token==generation&&busy&&!picked[0])fail(token,"Ricerca annullata.");}});}});
            }});}catch(final Exception e){ui.post(new Runnable(){public void run(){fail(token,"Ricerca indirizzo non riuscita. "+safe(e));}});}
        }});worker.start();
    }
    private void resolveDestination(final int token,final String target,final double euros){if(target.equalsIgnoreCase(previousDestination)&&chosenDestination!=null){end=chosenDestination;plan(token,euros);return;}resolve(token,target,"Scegli destinazione",new PlaceCallback(){public void picked(TripRouting.Place p){previousDestination=target;chosenDestination=p;end=p;plan(token,euros);}});}
    private void locate(final int token,final String target,final double euros){
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){setBusy(false);status.setText("Consenti la posizione oppure scrivi la partenza.");requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},71);return;}
        lm=(LocationManager)getSystemService(LOCATION_SERVICE);Location best=null;
        if(lm!=null)for(String provider:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER})try{Location l=lm.getLastKnownLocation(provider);if(l!=null&&(best==null||l.getTime()>best.getTime()))best=l;}catch(Exception ignored){}
        if(best!=null&&System.currentTimeMillis()-best.getTime()<120000){located(token,best.getLatitude(),best.getLongitude(),target,euros);return;}
        Intent in=getIntent();if(in.hasExtra("tripLat")&&System.currentTimeMillis()-in.getLongExtra("tripFixTime",0)<120000){located(token,in.getDoubleExtra("tripLat",0),in.getDoubleExtra("tripLng",0),target,euros);return;}
        phase(0,"Ricerca posizione","Cerco la posizione…");
        listener=new LocationListener(){public void onLocationChanged(Location l){if(token==generation&&listener!=null){stopLocation();located(token,l.getLatitude(),l.getLongitude(),target,euros);}}public void onStatusChanged(String p,int s,Bundle b){}public void onProviderEnabled(String p){}public void onProviderDisabled(String p){}};
        boolean started=false;if(lm!=null)for(String provider:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER})try{if(lm.isProviderEnabled(provider)){lm.requestLocationUpdates(provider,0,0,listener,Looper.getMainLooper());started=true;}}catch(Exception ignored){}
        if(!started){fail(token,"Posizione non disponibile. Inserisci un indirizzo di partenza.");return;}
        ui.postDelayed(new Runnable(){public void run(){if(token==generation&&listener!=null)fail(token,"Posizione non disponibile. Inserisci un indirizzo di partenza.");}},20000);
    }
    private void stopLocation(){if(listener!=null&&lm!=null)try{lm.removeUpdates(listener);}catch(Exception ignored){}listener=null;}
    private void located(int token,double lat,double lng,String target,double euros){if(chosenOrigin!=null&&"Posizione attuale".equals(chosenOrigin.label)&&Fuel.haversine(lat,lng,chosenOrigin.point.lat,chosenOrigin.point.lng)<.025)start=chosenOrigin;else{start=new TripRouting.Place("Posizione attuale",lat,lng);chosenOrigin=start;}previousOrigin="";resolveDestination(token,target,euros);}
    private static String safe(Exception e){String msg=e.getMessage();return e instanceof IOException&&msg!=null&&(msg.startsWith("BRouter:")||msg.startsWith("Limite richieste")||msg.startsWith("Servizio percorso")||msg.startsWith("Percorso non")||msg.startsWith("Ricerca indirizzi Android"))?msg:"Verifica la connessione. Il servizio di percorso potrebbe essere temporaneamente non disponibile.";}
    private void progress(final int token,final int level,final String title,final String text){ui.post(new Runnable(){public void run(){if(token==generation&&!isDestroyed()&&busy)phase(level,title,text);}});}
    private void finishProgress(){phase(10000,"Calcolo completato","Risultati pronti.");}
    private void plan(final int token,final double euros){
        final TripRouting.Place a=start,b=end;final boolean rtn=round,fill=full,auto=automatic;final int fuel=Prefs.fuel(this),mode=Prefs.mode(this),level=Prefs.fillLevel(this),policy=tripPolicy();
        final double consumption=Prefs.consumption(this),capacity=Prefs.tankCapacity(this);final int manualRange=Prefs.manualRange(this),percent=Prefs.tripReserve(this);plannedReserve=percent;final TripDual.Tank[] dual=mixed()?dualTanks(percent):null;
        final TripRouting api=new TripRouting(this);final File dir=getFilesDir();phase(1000,rtn?"Calcolo andata":"Calcolo percorso","Creo il percorso stradale…");
        worker=new Thread(new Runnable(){public void run(){
            try{
                final TripLogic.Route out=api.route(a.point,b.point);
                if(rtn)progress(token,2500,"Calcolo ritorno","Creo il percorso di ritorno…");
                final TripLogic.Route back;
                try{back=rtn?api.route(b.point,a.point):null;}catch(RoutingFailure e){throw e.reversed();}
                final double baseKm=out.km+(back==null?0:back.km);
                if(dual!=null){planDual(token,euros,a,b,out,back,api,dir,dual,mode,policy,fill);return;}
                if(capacity>0&&level>=0&&capacity*level/100.0<=TripMulti.reserve(capacity,capacity*level/100.0,manualRange,percent)+1e-8){ui.post(()->{if(token!=generation||isDestroyed())return;setBusy(false);showDepartureReserve(baseKm,fuel,false);});return;}
                if(auto&&TripLogic.canTravel(baseKm,consumption,capacity,level,manualRange,percent)){
                    ui.post(new Runnable(){public void run(){if(token!=generation||isDestroyed())return;finishProgress();setBusy(false);showNoStop(a,b,out,back,capacity,level,manualRange,consumption);}});return;
                }
                progress(token,4000,"Aggiornamento prezzi","Controllo i prezzi disponibili…");
                if(!Fuel.hasCache(dir)||Fuel.cacheDue(dir,System.currentTimeMillis()))Fuel.refreshCache(dir,false);
                if(Thread.currentThread().isInterrupted())return;
                final TripLogic.Corridor co=new TripLogic.Corridor(out),cb=back==null?null:new TripLogic.Corridor(back);
                progress(token,4800,"Ricerca distributori","Cerco i distributori lungo il percorso…");
                Fuel.Dataset d=Fuel.parseFiltered(new File(dir,"anagrafica.csv"),new File(dir,"prezzi.csv"),a.point.lat,a.point.lng,new Fuel.StationFilter(){public boolean accept(double lat,double lng){return co.project(lat,lng).distance<=TripLogic.CORRIDOR||(cb!=null&&cb.project(lat,lng).distance<=TripLogic.CORRIDOR);}});
                if(Prefs.livePrices(TripActivity.this))LivePrices.overlay(d,dir,a.point.lat,a.point.lng);
                progress(token,5500,"Analisi distributori","Confronto prezzi e autonomia…");
                double sum=0,freshSum=0;int n=0,freshCount=0;long comparisonNow=System.currentTimeMillis();for(Fuel.Station s:d.stations){double p=s.priceFor(fuel,mode);if(p>0&&Double.isFinite(p)){sum+=p;n++;if(TripLogic.fresh(s,fuel,mode,comparisonNow)){freshSum+=p;freshCount++;}}}
                final double comparisonReference=freshCount>0?freshSum/freshCount:Double.NaN;
                if(n==0){ui.post(new Runnable(){public void run(){fail(token,"Nessun prezzo disponibile lungo il percorso.");}});return;}
                final double reference=sum/n,target=auto?TripLogic.required(baseKm,consumption,capacity,level,manualRange,percent):fill?Fuel.spaceRemaining(capacity,level):euros/reference;
                final double need=TripMulti.needed(baseKm,consumption,capacity,level,manualRange,percent);
                boolean budgetShort=!fill&&!auto&&Double.isFinite(need)&&need*reference>euros+.05;
                boolean singlePossible=TripLogic.singleStopPossible(need,capacity,percent);
                List<TripLogic.Candidate> candidates=!singlePossible?Collections.<TripLogic.Candidate>emptyList():TripLogic.shortlist(d,co,cb,fuel,mode,fill?Math.max(target,5):target,consumption,reference,capacity,level,manualRange,fill||auto,System.currentTimeMillis(),percent);
                final List<TripLogic.Result> found=new ArrayList<TripLogic.Result>();int checked=0,failed=0;
                progress(token,6000,"Ricerca soste","Seleziono le soste compatibili…");
                final int singleEnd=7800;
                if(!budgetShort)for(TripLogic.Candidate c:candidates){
                    if(Thread.currentThread().isInterrupted())return;
                    final int candidateIndex=checked++,candidateCount=candidates.size();
                    final String label="Verifica soste · "+(candidateIndex+1)+"/"+candidateCount;
                    progress(token,TripLogic.progressLevel(6000,singleEnd,candidateIndex,candidateCount),label,"Controllo la deviazione stradale…");
                    TripLogic.Point station=new TripLogic.Point(c.station.lat,c.station.lng);
                    try{
                        TripRouting.LegProgress callback=new TripRouting.LegProgress(){public void completed(int done,int total){
                            int lo=TripLogic.progressLevel(6000,singleEnd,candidateIndex,candidateCount),hi=TripLogic.progressLevel(6000,singleEnd,candidateIndex+1,candidateCount);
                            progress(token,TripLogic.progressLevel(lo,hi,done,total+1),label,"Tratti verificati: "+done+"/"+total);
                        }};
                        TripLogic.Route via=c.leg==0?api.routeWithProgress(callback,a.point,station,b.point):api.routeWithProgress(callback,b.point,station,a.point);
                        TripLogic.Result result=TripLogic.evaluate(c,out,back,via,fuel,mode,target,reference,consumption,capacity,level,fill,manualRange,auto,percent);
                        if(result!=null)found.add(result);
                    }catch(InterruptedException e){Thread.currentThread().interrupt();return;}catch(IOException e){failed++;String msg=e.getMessage();if(msg!=null&&msg.startsWith("Limite richieste"))break;}
                    catch(Exception ignored){failed++;}
                    finally{progress(token,TripLogic.progressLevel(6000,singleEnd,candidateIndex+1,candidateCount),label,"Verifica terminata: "+(candidateIndex+1)+"/"+candidateCount);}
                    try{Thread.sleep(350);}catch(InterruptedException e){return;}
                }
                if((found.isEmpty()||budgetShort)&&capacity>0&&level>=0&&Double.isFinite(need)&&need>.001&&!Thread.currentThread().isInterrupted()){
                    final int multiStart=checked>0?singleEnd:6000;
                    progress(token,multiStart,"Pianificazione soste","Preparo le combinazioni di rifornimento…");
                    final List<TripMulti.Plan> plans=new ArrayList<TripMulti.Plan>();String issue="";
                    final List<TripMulti.Stop> projected=TripMulti.candidates(d,co,cb,fuel,mode,System.currentTimeMillis());
                    final boolean local=TripRouting.embedded(TripActivity.this);
                    final double[][] attempts=local?new double[][]{{.90,.40,policy},{.75,1,policy},{.85,3,policy},{.85,3,-1},{.70,3,-1}}:new double[][]{{.85,3,-1},{.70,3,-1}};
                    Set<String> seen=new HashSet<String>();int attempt=0;
                    for(double[] variant:attempts){
                        if(Thread.currentThread().isInterrupted())return;
                        final int index=attempt++,count=attempts.length;
                        final int lo=TripLogic.progressLevel(multiStart,9700,index,count),hi=TripLogic.progressLevel(multiStart,9700,index+1,count);
                        final String label="Verifica piani · "+(index+1)+"/"+count;
                        progress(token,lo,label,"Preparo la combinazione "+(index+1)+" di "+count+"…");
                        List<TripMulti.Stop> stops=TripMulti.chooseFrom(projected,baseKm,capacity,level,consumption,manualRange,variant[0],percent,(int)variant[2],variant[1]);
                        if(stops.isEmpty()||!seen.add(TripMulti.signature(stops))){progress(token,hi,label,"Combinazione non necessaria.");continue;}
                        progress(token,lo,label,"Verifico le distanze stradali…");
                        try{
                            TripMulti.Plan proposed=verifyMulti(api,a,b,out,back,stops,capacity,level,consumption,manualRange,fill,percent,token,lo,hi,label);
                            if(proposed!=null)plans.add(proposed);
                        }catch(InterruptedException e){Thread.currentThread().interrupt();return;}catch(Exception e){issue=safe(e);if(issue.startsWith("Limite richieste"))break;}
                        finally{progress(token,hi,label,"Combinazione esaminata: "+(index+1)+"/"+count);}
                    }
                    progress(token,9800,"Confronto finale","Seleziono il piano più conveniente…");
                    final double minimum=Prefs.dynamicSaving(TripActivity.this)?Math.max(.05,Fuel.dynamicThreshold(need*reference)):Prefs.manualSaving(TripActivity.this);
                    final TripMulti.Plan planned=TripMulti.select(plans,reference,policy,minimum,fill||auto?Double.POSITIVE_INFINITY:euros);final String issueText=issue;
                    final int verifiedPlans=plans.size();
                    final TripMulti.Plan comparisonPlan=TripMulti.comparisonBaseline(plans,planned,fill||auto?Double.POSITIVE_INFINITY:euros);
                    if(planned!=null){ui.post(new Runnable(){public void run(){if(token!=generation||isDestroyed())return;finishProgress();setBusy(false);showMulti(a,b,out,back,planned,euros,fill,auto,fuel,capacity,reference,verifiedPlans,comparisonPlan,comparisonReference);}});return;}
                    final double estimate=need*reference;
                    ui.post(new Runnable(){public void run(){if(token!=generation||isDestroyed())return;setBusy(false);showInsufficient(a,b,out,back,estimate,euros,fill,auto,issueText);}});return;
                }
                progress(token,9800,"Confronto finale","Ordino le alternative verificate…");
                final int tested=checked-failed,errors=failed,shortlisted=candidates.size();final String date=d.date;
                Collections.sort(found,new Comparator<TripLogic.Result>(){public int compare(TripLogic.Result a,TripLogic.Result b){return Double.compare(a.score,b.score);}});
                ui.post(new Runnable(){public void run(){if(token!=generation||isDestroyed())return;finishProgress();setBusy(false);showResults(a,b,out,back,found,tested,shortlisted,errors,date,reference,comparisonReference,fill,capacity>0&&level>=0,fuel,mode,euros,capacity,level,manualRange,consumption,auto);}});
            }catch(final Exception e){if(Thread.currentThread().isInterrupted())return;ui.post(new Runnable(){public void run(){routingFailed(token,e,euros);}});}
        }});worker.start();
    }
    private TripMulti.Plan verifyMulti(TripRouting api,TripRouting.Place a,TripRouting.Place b,TripLogic.Route out,TripLogic.Route back,List<TripMulti.Stop> stops,double capacity,int level,double consumption,int manual,boolean full,int percent,final int token,final int lo,final int hi,final String label)throws Exception{
        VerifiedLegs v=verifyLegs(api,a,b,out,back,stops,token,lo,hi,label);
        TripMulti.Plan plan=TripMulti.evaluate(stops,v.positions,v.km,v.minutes,out.km+(back==null?0:back.km),out.minutes+(back==null?0:back.minutes),capacity,level,consumption,manual,full,percent);
        if(plan!=null&&plan.purchases.size()!=stops.size()){
            List<TripMulti.Stop> reduced=new ArrayList<>();for(TripMulti.Purchase q:plan.purchases)reduced.add(q.stop);
            v=verifyLegs(api,a,b,out,back,reduced,token,lo,hi,label);
            plan=TripMulti.evaluate(reduced,v.positions,v.km,v.minutes,out.km+(back==null?0:back.km),out.minutes+(back==null?0:back.minutes),capacity,level,consumption,manual,full,percent);
            if(plan!=null&&plan.purchases.size()!=reduced.size())plan=null;
        }
        if(plan!=null)plan.tollKm=v.tollKm;
        return plan;
    }
    private static final class VerifiedLegs{final double[] positions;final double km,minutes,tollKm;VerifiedLegs(double[] p,double k,double m,double toll){positions=p;km=k;minutes=m;tollKm=toll;}}
    private VerifiedLegs verifyLegs(TripRouting api,TripRouting.Place a,TripRouting.Place b,TripLogic.Route out,TripLogic.Route back,List<TripMulti.Stop> stops,final int token,final int lo,final int hi,final String label)throws Exception{
        int legs=0;for(int side=0;side<(back==null?1:2);side++){int n=0;for(TripMulti.Stop s:stops)if(s.leg==side)n++;if(n>0)legs+=n+1;}
        final int legCount=legs;int legDone=0;
        double[] positions=new double[stops.size()];double total=0,minutes=0,toll=0;int index=0;
        for(int leg=0;leg<(back==null?1:2);leg++){
            List<TripLogic.Point> points=new ArrayList<TripLogic.Point>();points.add(leg==0?a.point:b.point);
            int n=0;for(TripMulti.Stop stop:stops)if(stop.leg==leg){points.add(new TripLogic.Point(stop.station.lat,stop.station.lng));n++;}
            points.add(leg==0?b.point:a.point);
            if(n==0){TripLogic.Route route=leg==0?out:back;total+=route.km;minutes+=route.minutes;toll+=route.tollKm;continue;}
            // Keep individual OSRM requests small, with overlapping endpoints.
            for(int from=0;from<points.size()-1;){
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                int to=Math.min(from+TripRouting.MAX_POINTS-1,points.size()-1);
                final int before=legDone;
                TripLogic.Route route=api.routeWithProgress(new TripRouting.LegProgress(){public void completed(int done,int total){
                    int finished=before+done;
                    progress(token,TripLogic.progressLevel(lo,hi,finished,legCount+1),label,"Tratti verificati: "+finished+"/"+legCount);
                }},points.subList(from,to+1).toArray(new TripLogic.Point[to-from+1]));
                legDone+=to-from;
                TripLogic.Corridor checkedRoute=null;
                for(int i=0;i<route.legKm.length;i++){
                    total+=route.legKm[i];if(from+i+1<=n){
                        TripMulti.Stop stop=stops.get(index);
                        if(TripLogic.declaredDirection(stop.station)!=0){if(checkedRoute==null)checkedRoute=new TripLogic.Corridor(route);if(!TripLogic.directionCompatible(stop.station,checkedRoute))throw new IOException("Percorso non compatibile con la direzione dichiarata del distributore.");}
                        positions[index++]=total;
                    }
                }
                minutes+=route.minutes;toll+=route.tollKm;from=to;
            }
        }
        if(index!=stops.size())throw new IOException("Soste non verificate");return new VerifiedLegs(positions,total,minutes,toll);
    }
    private void showDepartureReserve(double km,int fuel,boolean both){
        results.removeAllViews();status.setText(Fuel.n1(km)+" km · percorso calcolato");collapseForm();
        LinearLayout c=Ui.card(this);c.addView(Ui.text(this,"Rifornisci prima di partire",20,Ui.TEXT));
        c.addView(Ui.text(this,both?"Non resta autonomia utilizzabile sopra la riserva nei due serbatoi. Controlla anche che capacità, livelli e consumi siano validi.":"Il serbatoio "+Fuel.NAMES[fuel]+" è già alla riserva impostata o sotto.",14,Ui.MUTED),Ui.wide(this,6));
        c.addView(Ui.text(this,"Non abbasso la riserva per ottenere un percorso. Verifica un distributore vicino e aggiorna i livelli dopo il rifornimento.",13,Ui.MUTED),Ui.wide(this,6));
        Button level=Ui.button(this,"Aggiorna livelli",Ui.OUTLINED);level.setOnClickListener(v->startActivity(new Intent(this,GarageActivity.class)));c.addView(level,Ui.wide(this,5));
        if(!both&&Prefs.supportedFuels(this).length==2){Button auto=Ui.button(this,"Usa entrambi i serbatoi",Ui.FILLED);auto.setOnClickListener(v->{dualAuto=true;tripForm.setVisibility(View.VISIBLE);editTrip.setVisibility(View.GONE);refreshVehicleLabel();begin();});c.addView(auto,Ui.wide(this,5));}
        results.addView(c);addAci(km);
    }
    private void planDual(final int token,final double budget,final TripRouting.Place a,final TripRouting.Place b,final TripLogic.Route out,final TripLogic.Route back,TripRouting api,File dir,final TripDual.Tank[] tanks,int mode,int policy,boolean full)throws Exception{
        final double base=out.km+(back==null?0:back.km),minutes=out.minutes+(back==null?0:back.minutes);
        double[] initial={tanks[0].initial,tanks[1].initial};
        if(!tanks[0].valid()||!tanks[1].valid()||TripDual.range(tanks,initial)<.001){
            ui.post(()->{if(token!=generation||isDestroyed())return;setBusy(false);showDepartureReserve(base,tanks[1].fuel,true);});return;
        }
        if(TripDual.range(tanks,initial)>=base){
            final TripDual.Plan no=TripDual.evaluate(Collections.<TripDual.Stop>emptyList(),new double[0],base,minutes,tanks,1,false);
            if(no!=null){no.tollKm=out.tollKm+(back==null?0:back.tollKm);ui.post(()->{if(token!=generation||isDestroyed())return;finishProgress();setBusy(false);showDual(a,b,out,back,tanks,no,1,budget);});return;}
        }
        progress(token,4000,"Aggiornamento prezzi","Cerco prezzi benzina e gas…");
        if(!Fuel.hasCache(dir)||Fuel.cacheDue(dir,System.currentTimeMillis()))Fuel.refreshCache(dir,false);
        if(Thread.currentThread().isInterrupted())throw new InterruptedException();
        final TripLogic.Corridor co=new TripLogic.Corridor(out),cb=back==null?null:new TripLogic.Corridor(back);
        Fuel.Dataset data=Fuel.parseFiltered(new File(dir,"anagrafica.csv"),new File(dir,"prezzi.csv"),a.point.lat,a.point.lng,(lat,lng)->co.project(lat,lng).distance<=TripLogic.CORRIDOR||(cb!=null&&cb.project(lat,lng).distance<=TripLogic.CORRIDOR));
        if(Prefs.livePrices(this))LivePrices.overlay(data,dir,a.point.lat,a.point.lng);
        List<TripDual.Stop> all=new ArrayList<TripDual.Stop>();double[] reference=new double[2];
        for(int i=0;i<2;i++){
            List<TripMulti.Stop> s=TripMulti.candidates(data,co,cb,tanks[i].fuel,mode,System.currentTimeMillis());
            double sum=0;for(TripMulti.Stop stop:s){all.add(new TripDual.Stop(stop,i));sum+=stop.price;}reference[i]=s.isEmpty()?0:sum/s.size();
        }
        // Try both consumption priorities and conservative corridor widths. Never call this globally optimal.
        int cheaper=reference[0]>0&&reference[1]>0&&reference[0]*tanks[0].burn<reference[1]*tanks[1].burn?0:1;
        int verified=0;TripDual.Plan best=null;double bestScore=Double.POSITIVE_INFINITY;
        Set<String> seen=new HashSet<String>();
        double[][] tries={{cheaper,.78,.5},{1-cheaper,.78,.5},{cheaper,.85,3},{1-cheaper,.85,3},{cheaper,.60,3},{1-cheaper,.60,3}};
        for(int i=0;i<tries.length;i++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            int first=(int)tries[i][0],lo=TripLogic.progressLevel(5500,9700,i,tries.length),hi=TripLogic.progressLevel(5500,9700,i+1,tries.length);
            String label="Verifica bifuel · "+(i+1)+"/"+tries.length;progress(token,lo,label,"Confronto serbatoi e soste…");
            List<TripDual.Stop> stops=TripDual.choose(all,tanks,base,first,tries[i][1],policy,tries[i][2]);
            if(stops.isEmpty()||!seen.add(first+"|"+TripDual.signature(stops)))continue;
            try{
                List<TripMulti.Stop> roadStops=new ArrayList<TripMulti.Stop>();for(TripDual.Stop s:stops)roadStops.add(s.stop);
                VerifiedLegs v=verifyLegs(api,a,b,out,back,roadStops,token,lo,hi,label);
                TripDual.Plan plan=TripDual.evaluate(stops,v.positions,v.km,v.minutes,tanks,first,full);
                // Remove zero-purchase waypoints and revalidate the actual route once.
                if(plan!=null&&plan.purchases.size()!=stops.size()){
                    List<TripDual.Stop> reduced=new ArrayList<TripDual.Stop>();roadStops.clear();for(TripDual.Purchase purchase:plan.purchases){reduced.add(purchase.stop);roadStops.add(purchase.stop.stop);}
                    v=verifyLegs(api,a,b,out,back,roadStops,token,lo,hi,label);plan=TripDual.evaluate(reduced,v.positions,v.km,v.minutes,tanks,first,full);
                    if(plan!=null&&plan.purchases.size()!=reduced.size())plan=null;
                }
                if(plan==null)continue;plan.tollKm=v.tollKm;verified++;
                double score=TripDual.score(plan,tanks,reference,policy);
                if(best==null||plan.fresh&&!best.fresh||plan.fresh==best.fresh&&((plan.pump<=budget&&!automatic&&!full&&best.pump>budget)||(!(best.pump<=budget&&!automatic&&!full&&plan.pump>budget)&&score<bestScore))){best=plan;bestScore=score;}
            }catch(InterruptedException e){throw e;}catch(Exception e){if(safe(e).startsWith("Limite richieste"))break;}
            finally{progress(token,hi,label,"Combinazione esaminata");}
        }
        final TripDual.Plan chosen=best;final int count=verified;
        ui.post(()->{if(token!=generation||isDestroyed())return;finishProgress();setBusy(false);if(chosen==null){results.removeAllViews();collapseForm();status.setText(Fuel.n1(base)+" km · percorso calcolato");LinearLayout c=Ui.card(this);c.addView(Ui.text(this,"Nessun piano bifuel verificato",20,Ui.TEXT));c.addView(Ui.text(this,"Non ho trovato soste sufficienti senza consumare le riserve. Verifica livelli e distributori prima di partire.",14,Ui.MUTED),Ui.wide(this,6));results.addView(c);addAci(base);}else showDual(a,b,out,back,tanks,chosen,count,budget);});
    }
    // Shared presentation components: cost first, itinerary second, technical details last.
    private int fuelColor(int fuel){return Ui.fuelColor(fuel);}
    private TextView heading(String label,int size){return Ui.heading(this,label,size);}
    private String duration(double min){long m=Math.round(min);return (m>=60?m/60+" h ":"")+m%60+" min";}
    private void section(String title){results.addView(heading(title,22),Ui.wide(this,22));}
    private void separator(LinearLayout parent,int top){View v=new View(this);v.setBackgroundColor(Ui.OUTLINE_VARIANT);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,Ui.dp(this,1));lp.topMargin=Ui.dp(this,top);parent.addView(v,lp);}
    private LinearLayout details(LinearLayout parent,String title){
        final LinearLayout body=Ui.column(this);body.setVisibility(View.GONE);
        LinearLayout row=Ui.row(this);row.setMinimumHeight(Ui.dp(this,48));TextView label=Ui.text(this,title,14,Ui.MUTED);row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        TextView arrow=Ui.text(this,"⌄",20,Ui.MUTED);row.addView(arrow);row.setBackground(Ui.ripple(null,Ui.shape(this,android.graphics.Color.WHITE,12)));row.setFocusable(true);row.setContentDescription(title+", espandi");
        row.setOnClickListener(v->{boolean open=body.getVisibility()!=View.VISIBLE;body.setVisibility(open?View.VISIBLE:View.GONE);arrow.setText(open?"⌃":"⌄");row.setContentDescription(title+(open?", comprimi":", espandi"));});
        parent.addView(row,Ui.wide(this,4));parent.addView(body);return body;
    }
    private void metric(LinearLayout row,String value,String label){
        LinearLayout c=Ui.column(this);c.addView(heading(value,17));c.addView(Ui.text(this,label,12,Ui.MUTED),Ui.wide(this,4));row.addView(c,new LinearLayout.LayoutParams(0,-2,1));
    }
    private void tripTitle(TripRouting.Place b,boolean round){
        String dest=b.displayName==null||b.displayName.isEmpty()?destination.getText().toString():b.displayName;
        results.addView(heading(dest,24),Ui.wide(this,2));
        results.addView(Ui.text(this,(round?"Andata e ritorno":"Solo andata")+" · "+Ui.shortVehicle(Prefs.carModel(this)),14,Ui.MUTED),Ui.wide(this,5));
        if(b.alternativeMeters>=0)results.addView(Ui.text(this,"Arrivo alternativo · "+b.alternativeMeters+" m circa",13,Ui.ACCENT),Ui.wide(this,5));
    }
    private LinearLayout tripHero(TripRouting.Place a,TripRouting.Place b,boolean round,double cost,double tollKm,double km,double minutes,int stops,String reserveText,boolean safe,boolean fresh){
        status.setText("");tripTitle(b,round);
        LinearLayout hero=Ui.hero(this);
        hero.addView(Ui.text(this,"Spesa prevista per i rifornimenti",14,Ui.MUTED));
        TextView money=Ui.text(this,Fuel.e2(cost)+" €",40,Ui.ACCENT);money.setTypeface(Ui.medium());hero.addView(money,Ui.wide(this,8));
        if(Double.isFinite(tollKm)&&tollKm>0){
            // Indicative class-A reference: midpoint of the ASPI plain/mountain tariffs, not an official quotation.
            double toll=TripLogic.estimatedToll(tollKm);
            separator(hero,12);
            hero.addView(Ui.text(this,"Pedaggio stimato",14,Ui.MUTED),Ui.wide(this,10));
            LinearLayout prices=Ui.row(this);prices.setGravity(Gravity.BOTTOM);
            TextView tollMoney=Ui.text(this,Fuel.e2(toll)+" €",40,Ui.ACCENT);tollMoney.setTypeface(Ui.medium());prices.addView(tollMoney,new LinearLayout.LayoutParams(0,-2,1));
            LinearLayout total=Ui.column(this);total.setGravity(Gravity.END);total.addView(Ui.text(this,"Totale viaggio",12,Ui.MUTED));total.addView(heading(Fuel.e2(cost+toll)+" €",20));prices.addView(total);hero.addView(prices,Ui.wide(this,8));
            hero.addView(Ui.text(this,"Stima classe A · "+Fuel.n1(tollKm)+" km a pedaggio · tariffe italiane di riferimento, non prezzo del casello",12,Ui.MUTED),Ui.wide(this,5));
        }else if(!Double.isFinite(tollKm))hero.addView(Ui.text(this,"Pedaggio non verificabile con i dati del percorso.",12,Ui.MUTED),Ui.wide(this,5));
        LinearLayout metrics=Ui.row(this);metrics.setGravity(Gravity.TOP);metric(metrics,Fuel.n1(km)+" km","Distanza");metric(metrics,duration(minutes),"Durata");metric(metrics,String.valueOf(stops),"Soste");hero.addView(metrics,Ui.wide(this,16));
        separator(hero,14);if(!reserveText.isEmpty())hero.addView(Ui.text(this,(safe?"✓  ":"!  ")+reserveText,14,safe?Ui.TEXT:Ui.DANGER),Ui.wide(this,12));
        if(!fresh)hero.addView(Ui.text(this,"Alcuni prezzi sono da verificare.",13,Ui.DANGER),Ui.wide(this,7));
        results.addView(hero,Ui.wide(this,16));return hero;
    }
    private boolean firstTimelineRow=true;
    private void tripLeg(String label){firstTimelineRow=true;TextView h=heading(label,17);results.addView(h,Ui.wide(this,15));}
    private final class TimelineRow extends LinearLayout{
        private final boolean fromTop,toBottom;
        private final android.graphics.Paint pen=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        TimelineRow(boolean top,boolean bottom){super(TripActivity.this);fromTop=top;toBottom=bottom;setOrientation(HORIZONTAL);setGravity(Gravity.TOP);setWillNotDraw(false);setPadding(0,Ui.dp(TripActivity.this,8),0,Ui.dp(TripActivity.this,8));}
        @Override protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);float x=Ui.dp(TripActivity.this,18),y=getPaddingTop()+Ui.dp(TripActivity.this,14);pen.setColor(Ui.OUTLINE);pen.setStrokeWidth(Ui.dp(TripActivity.this,1));canvas.drawLine(x,fromTop?0:y,x,toBottom?getHeight():y,pen);}
    }
    private void endpoint(String title,String subtitle){
        LinearLayout row=new TimelineRow(!firstTimelineRow,false);TextView marker=Ui.text(this,"●",16,Ui.ACCENT);marker.setGravity(Gravity.CENTER);marker.setBackground(Ui.shape(this,Ui.SURFACE,14));LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(Ui.dp(this,28),Ui.dp(this,28));mp.leftMargin=Ui.dp(this,4);mp.rightMargin=Ui.dp(this,4);row.addView(marker,mp);
        LinearLayout labels=Ui.column(this);labels.setPadding(Ui.dp(this,6),0,0,0);labels.addView(heading(title,16));if(!subtitle.isEmpty())labels.addView(Ui.text(this,subtitle,14,Ui.MUTED),Ui.wide(this,3));
        row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));results.addView(row,Ui.wide(this,0));
    }
    private void itineraryStop(int n,TripMulti.Stop s,double km,double quantity,double cost,double before,double after,int fuel){
        String unit=fuel==3?" kg":" L";
        LinearLayout row=new TimelineRow(!firstTimelineRow,true);firstTimelineRow=false;LinearLayout rail=Ui.column(this);rail.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView number=Ui.text(this,String.valueOf(n),13,Ui.TEXT);number.setGravity(Gravity.CENTER);number.setBackground(Ui.shape(this,Ui.CONTAINER_HIGHEST,14));rail.addView(number,new LinearLayout.LayoutParams(Ui.dp(this,28),Ui.dp(this,28)));
        row.addView(rail,new LinearLayout.LayoutParams(Ui.dp(this,36),-2));
        LinearLayout content=Ui.column(this);content.setPadding(Ui.dp(this,6),0,0,0);row.addView(content,new LinearLayout.LayoutParams(0,-2,1));
        content.addView(Ui.text(this,"Dopo "+Fuel.n1(km)+" km",13,Ui.MUTED));
        LinearLayout head=Ui.row(this);head.setGravity(Gravity.TOP);TextView name=heading(s.station.title,17);head.addView(name,new LinearLayout.LayoutParams(0,-2,1));TextView price=heading(Fuel.e2(cost)+" €",18);price.setPadding(Ui.dp(this,8),0,0,0);head.addView(price);content.addView(head,Ui.wide(this,5));
        content.addView(Ui.text(this,Fuel.n1(quantity)+unit+" · "+Fuel.NAMES[fuel],14,fuelColor(fuel)),Ui.wide(this,4));
        if(!s.fresh)content.addView(Ui.text(this,"Prezzo da verificare",12,Ui.DANGER),Ui.wide(this,4));
        LinearLayout detail=details(content,"Dettagli sosta");detail.addView(Ui.text(this,s.station.address,13,Ui.MUTED));detail.addView(Ui.text(this,Fuel.p3(s.price)+" "+Fuel.UNITS[fuel],13,Ui.MUTED),Ui.wide(this,4));if(Double.isFinite(before)&&Double.isFinite(after))detail.addView(Ui.text(this,"Prima "+Fuel.n1(before)+unit+" · dopo "+Fuel.n1(after)+unit,13,Ui.MUTED),Ui.wide(this,4));
        results.addView(row,Ui.wide(this,0));
    }
    private LinearLayout fuelTile(int fuel,double arrival,double cap,boolean safe){
        LinearLayout c=Ui.card(this);String unit=fuel==3?" kg":" L";c.addView(Ui.text(this,Fuel.NAMES[fuel],13,Ui.MUTED));
        int percent=cap>0?(int)Math.round(100*arrival/cap):0;c.addView(heading(percent+"%",28),Ui.wide(this,8));
        View bar=Ui.meter(this,percent,safe?Ui.ACCENT:Ui.WARNING);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,Ui.dp(this,8));lp.topMargin=Ui.dp(this,10);c.addView(bar,lp);
        c.addView(Ui.text(this,Fuel.n1(arrival)+unit+" residui",13,Ui.TEXT),Ui.wide(this,8));if(!safe)c.addView(Ui.text(this,"Sotto riserva",12,Ui.DANGER),Ui.wide(this,4));return c;
    }
    private void showDual(TripRouting.Place a,TripRouting.Place b,TripLogic.Route out,TripLogic.Route back,TripDual.Tank[] t,TripDual.Plan p,int verified,double budget){
        results.removeAllViews();collapseForm();
        boolean safe=p.arrival[0]>=t[0].reserve-1e-7&&p.arrival[1]>=t[1].reserve-1e-7;
        LinearLayout hero=tripHero(a,b,back!=null,p.pump,p.tollKm,p.km,p.minutes,p.purchases.size(),safe?"Entrambe le riserve rispettate all'arrivo":"Un serbatoio resta sotto la riserva",safe,p.fresh);
        if(!automatic&&!full&&p.pump>budget+.005)hero.addView(Ui.text(this,"Budget insufficiente di "+Fuel.e2(p.pump-budget)+" €.",14,Ui.DANGER),Ui.wide(this,6));
        for(int i=0;i<2;i++)if(t[i].initial<t[i].reserve-1e-7)hero.addView(Ui.text(this,Fuel.NAMES[t[i].fuel]+" sotto riserva alla partenza: non utilizzabile prima del rifornimento.",13,Ui.MUTED),Ui.wide(this,5));
        if(!p.changes.isEmpty()){
            LinearLayout usage=Ui.card(this);usage.addView(heading("Come viaggerai",17));
            LinearLayout bar=Ui.row(this);bar.setBackground(Ui.shape(this,Ui.OUTLINE_VARIANT,6));bar.setClipToOutline(true);
            double[] distances=new double[2];
            for(int i=0;i<p.changes.size();i++){TripDual.Change change=p.changes.get(i);double length=Math.max(0,(i+1<p.changes.size()?p.changes.get(i+1).km:p.km)-change.km);distances[change.tank]+=length;if(length>0){View part=new View(this);part.setBackgroundColor(fuelColor(t[change.tank].fuel));bar.addView(part,new LinearLayout.LayoutParams(0,-1,(float)length));}}
            LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(-1,Ui.dp(this,10));blp.topMargin=Ui.dp(this,12);usage.addView(bar,blp);
            LinearLayout legend=Ui.row(this);for(int i=0;i<2;i++){TextView l=Ui.text(this,Fuel.NAMES[t[i].fuel]+" · "+Math.round(distances[i])+" km",12,fuelColor(t[i].fuel));legend.addView(l,new LinearLayout.LayoutParams(0,-2,1));}usage.addView(legend,Ui.wide(this,8));
            TripDual.Change first=p.changes.get(0);usage.addView(Ui.text(this,"Parti a "+Fuel.NAMES[t[first.tank].fuel].toLowerCase(Locale.ITALY)+(p.changes.size()>1?". Dopo circa "+Fuel.n1(p.changes.get(1).km)+" km passa a "+Fuel.NAMES[t[p.changes.get(1).tank].fuel].toLowerCase(Locale.ITALY)+".":"."),14,Ui.TEXT),Ui.wide(this,10));
            LinearLayout more=details(usage,"Cambi di alimentazione");for(TripDual.Change change:p.changes)more.addView(Ui.text(this,(change.km<.001?"Partenza":"Dopo circa "+Fuel.n1(change.km)+" km")+" · "+Fuel.NAMES[t[change.tank].fuel],13,Ui.MUTED),Ui.wide(this,4));more.addView(Ui.text(this,"Commutazioni stimate: verifica che il veicolo consenta la selezione.",12,Ui.MUTED),Ui.wide(this,5));
            results.addView(usage,Ui.wide(this,12));
        }
        TripMulti.Plan nav=new TripMulti.Plan();for(TripDual.Purchase purchase:p.purchases){TripMulti.Purchase q=new TripMulti.Purchase();q.stop=purchase.stop.stop;nav.purchases.add(q);}
        section("Il tuo itinerario");int n=0;
        for(int leg=0;leg<(back==null?1:2);leg++){
            tripLeg(leg==0?"↗  Andata":"↙  Ritorno");
            for(TripDual.Purchase purchase:p.purchases){TripMulti.Stop s=purchase.stop.stop;if(s.leg!=leg)continue;itineraryStop(++n,s,purchase.km,purchase.quantity,purchase.cost,purchase.before,purchase.after,t[purchase.stop.tank].fuel);}
            endpoint(leg==0?"Arrivo a destinazione":"Rientro alla partenza",leg==0?b.displayLabel():a.displayLabel());
            addMultiDirections(leg==0?a:b,leg==0?b:a,nav,leg,leg==0?(back==null?"Viaggio":"Andata"):"Ritorno");
        }
        section("Carburante all'arrivo");LinearLayout tiles=Ui.row(this);tiles.setGravity(Gravity.TOP);
        for(int i=0;i<2;i++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(i==1)lp.leftMargin=Ui.dp(this,8);tiles.addView(fuelTile(t[i].fuel,p.arrival[i],t[i].cap,p.arrival[i]>=t[i].reserve-1e-7),lp);}results.addView(tiles,Ui.wide(this,12));
        LinearLayout balance=details(results,"Bilancio dettagliato");for(int i=0;i<2;i++){String unit=t[i].fuel==3?" kg":" L";balance.addView(heading(Fuel.NAMES[t[i].fuel],15),Ui.wide(this,7));double bought=0;for(TripDual.Purchase q:p.purchases)if(q.stop.tank==i)bought+=q.quantity;balance.addView(Ui.text(this,"Partenza "+Fuel.n1(t[i].initial)+unit+" · acquistati "+Fuel.n1(bought)+unit+"\nConsumati "+Fuel.n1(p.used[i])+unit+" · arrivo "+Fuel.n1(p.arrival[i])+unit,13,Ui.MUTED),Ui.wide(this,5));}
        if(!safe)results.addView(Ui.text(this,"Riserva non ripristinata: rifornisci il serbatoio sotto soglia quando possibile.",13,Ui.DANGER),Ui.wide(this,6));
        addAci(out.km+(back==null?0:back.km));
        LinearLayout tech=details(results,"Dettagli del calcolo");double baseKm=out.km+(back==null?0:back.km),baseMin=out.minutes+(back==null?0:back.minutes);
        tech.addView(Ui.text(this,verified+" piani verificati · "+TRIP_PROFILES[tripPolicy()]+"\nDifferenza dal percorso base: "+String.format(Locale.ITALY,"%+.1f",p.km-baseKm)+" km · "+String.format(Locale.ITALY,"%+d",Math.round(p.minutes-baseMin))+" min\nRiserva minima: "+plannedReserve+"% per serbatoio",13,Ui.MUTED));
        results.addView(Ui.text(this,"Piano indicativo verificato sulle distanze stradali. Controlla prezzi, accessi, livelli e disponibilità del carburante.",12,Ui.MUTED),Ui.wide(this,12));
        FuelWidgets.saveTrip(this,origin.getText().toString(),destination.getText().toString(),b.label,p.km,back!=null);
    }

    private void showInsufficient(TripRouting.Place a,TripRouting.Place b,TripLogic.Route out,TripLogic.Route back,double estimate,double euros,boolean fill,boolean auto,String issue){
        double km=out.km+(back==null?0:back.km);status.setText(Fuel.n1(km)+" km · "+(back==null?"Andata":"Andata e ritorno"));results.removeAllViews();collapseForm();
        LinearLayout card=Ui.card(this);card.addView(Ui.text(this,"Serve un piano di rifornimento",20,Ui.TEXT));
        card.addView(Ui.text(this,"Spesa indicativa minima: "+Fuel.e2(estimate)+" € alla pompa, senza deviazioni.",16,Ui.TEXT),Ui.wide(this,8));
        if(!fill&&!auto&&estimate>euros)card.addView(Ui.text(this,"Budget "+Fuel.e2(euros)+" €: mancano circa "+Fuel.e2(estimate-euros)+" €.",14,Ui.DANGER),Ui.wide(this,6));
        card.addView(Ui.text(this,"Non ho verificato tutte le soste necessarie (ricerca fino a 12 soste). "+issue+" Non partire contando su questa stima senza verificare le soste.",13,Ui.MUTED),Ui.wide(this,6));
        results.addView(card);addAci(km);
    }
    private void showMulti(final TripRouting.Place a,final TripRouting.Place b,TripLogic.Route out,TripLogic.Route back,final TripMulti.Plan plan,double euros,boolean fill,boolean auto,int fuel,double cap,double reference,int verifiedPlans,TripMulti.Plan comparisonPlan,double comparisonReference){
        final boolean round=back!=null;results.removeAllViews();collapseForm();
        FuelWidgets.saveTrip(this,origin.getText().toString(),destination.getText().toString(),b.label,plan.km,round);
        boolean safe=plan.arrival>=plan.reserve-1e-7;
        LinearLayout hero=tripHero(a,b,round,plan.pump,plan.tollKm,plan.km,plan.minutes,plan.purchases.size(),safe?"Riserva rispettata all'arrivo":"Carburante sotto riserva all'arrivo",safe,plan.fresh);
        if(!fill&&!auto&&plan.pump>euros+.005)hero.addView(Ui.text(this,"Budget insufficiente: "+Fuel.e2(plan.pump-euros)+" € in più.",14,Ui.DANGER),Ui.wide(this,6));
        section("Il tuo itinerario");int n=0;
        for(int leg=0;leg<(round?2:1);leg++){
            tripLeg(leg==0?"↗  Andata":"↙  Ritorno");
            for(TripMulti.Purchase q:plan.purchases)if(q.stop.leg==leg)itineraryStop(++n,q.stop,q.km,q.quantity,q.cost,q.before,q.after,fuel);
            endpoint(leg==0?"Arrivo a destinazione":"Rientro alla partenza",leg==0?b.displayLabel():a.displayLabel());
            addMultiDirections(leg==0?a:b,leg==0?b:a,plan,leg,leg==0?(round?"Andata":"Viaggio"):"Ritorno");
        }
        section("Carburante all'arrivo");results.addView(fuelTile(fuel,plan.arrival,cap,safe),Ui.wide(this,12));
        LinearLayout detail=details(results,"Bilancio dettagliato");detail.addView(balance(plan.initial,Double.NaN,plan.arrival,plan.range,cap,fuel));
        addAci(out.km+(back==null?0:back.km));
        TripLogic.Savings saving=comparisonPlan==null?null:TripLogic.savings(plan.pump,plan.arrival,comparisonPlan.pump,comparisonPlan.arrival,comparisonReference);
        String unit=fuel==3?" kg":" L";StringBuilder refStops=new StringBuilder();if(comparisonPlan!=null)for(TripMulti.Purchase purchase:comparisonPlan.purchases){if(refStops.length()>0)refStops.append("\n");refStops.append(purchase.stop.station.title).append(" · ").append(purchase.stop.station.address).append(" · ").append(Fuel.n1(purchase.quantity)).append(unit).append(" · ").append(Fuel.e2(purchase.cost)).append(" €");}
        LinearLayout tech=details(results,"Dettagli del calcolo");tech.addView(Ui.text(this,verifiedPlans+" piani verificati · "+TRIP_PROFILES[tripPolicy()]+"\nDeviazione totale +"+Fuel.n1(plan.extraKm)+" km · +"+Math.round(plan.extraMinutes)+" min · carburante deviazioni ≈ "+Fuel.e2(plan.extraKm*plan.burn*reference)+" €",13,Ui.MUTED));
        int previous=results.getChildCount();
        addSavings(saving,comparisonPlan==plan,plan.pump,plan.arrival,plan.extraMinutes,plan.extraKm,comparisonPlan==null?0:comparisonPlan.pump,comparisonPlan==null?0:comparisonPlan.arrival,comparisonPlan==null?0:comparisonPlan.extraMinutes,comparisonPlan==null?0:comparisonPlan.extraKm,refStops.toString(),fuel);
        while(results.getChildCount()>previous){View child=results.getChildAt(previous);results.removeView(child);tech.addView(child,Ui.wide(this,6));}
        if(tripPolicy()==TripLogic.AVOID_TOLLS)results.addView(Ui.text(this,"Pedaggi da evitare quando possibile: verifica il percorso anche nel navigatore.",12,Ui.MUTED),Ui.wide(this,4));
        results.addView(Ui.text(this,"Piano indicativo verificato sulle distanze stradali. Controlla prezzi, accessi, livelli e disponibilità del carburante.",12,Ui.MUTED),Ui.wide(this,12));
    }

    private void addMultiDirections(TripRouting.Place a,TripRouting.Place b,TripMulti.Plan plan,int leg,String label){
        List<TripLogic.Point> points=new ArrayList<TripLogic.Point>();points.add(a.point);
        for(TripMulti.Purchase p:plan.purchases)if(p.stop.leg==leg)points.add(new TripLogic.Point(p.stop.station.lat,p.stop.station.lng));
        points.add(b.point);
        int chunks=(points.size()-1+3)/4,part=0;
        for(int from=0;from<points.size()-1;){
            int to=Math.min(from+4,points.size()-1);
            final TripLogic.Point first=points.get(from),last=points.get(to);
            StringBuilder sb=new StringBuilder();for(int k=from+1;k<to;k++){if(sb.length()>0)sb.append('|');sb.append(points.get(k).lat).append(',').append(points.get(k).lng);}
            final String way=sb.toString();
            Button nav=Ui.button(this,"Indicazioni "+label.toLowerCase(Locale.ITALY)+(chunks>1?" · "+(++part)+"/"+chunks:""),Ui.OUTLINED);
            nav.setOnClickListener(new View.OnClickListener(){public void onClick(View w){openMultiMap(first,last,way);}});results.addView(nav,Ui.wide(this,6));from=to;
        }
    }
    private void openMultiMap(TripLogic.Point a,TripLogic.Point b,String stops){
        Uri.Builder builder=Uri.parse("https://www.google.com/maps/dir/").buildUpon().appendQueryParameter("api","1").appendQueryParameter("origin",a.lat+","+a.lng).appendQueryParameter("destination",b.lat+","+b.lng).appendQueryParameter("travelmode","driving");
        if(!stops.isEmpty())builder.appendQueryParameter("waypoints",stops);try{startActivity(new Intent(Intent.ACTION_VIEW,builder.build()));}catch(Exception e){Toast.makeText(this,"Mappe non disponibili",Toast.LENGTH_SHORT).show();}
    }
    private void showResults(TripRouting.Place a,TripRouting.Place b,TripLogic.Route out,TripLogic.Route back,List<TripLogic.Result> found,int tested,int candidates,int errors,String date,double reference,double comparisonReference,boolean fill,boolean range,int fuel,int mode,double euros,double capacity,int level,int manualRange,double consumption,boolean auto){
        final boolean round=back!=null;
        double km=out.km+(round?back.km:0),minutes=out.minutes+(round?back.minutes:0);
        results.removeAllViews();collapseForm();
        if(found.isEmpty()){
            tripTitle(b,round);status.setText(Fuel.n1(km)+" km · "+duration(minutes));
            LinearLayout empty=Ui.card(this);empty.addView(heading("Nessuna sosta verificata",20));
            empty.addView(Ui.text(this,TripLogic.canTravel(km,consumption,capacity,level,manualRange,plannedReserve)?"Puoi completare il viaggio senza sosta. Se vuoi comunque rifornirti, prova un importo compatibile con lo spazio nel serbatoio.":errors>0?"Non sono riuscito a verificare tutte le soste. Alcuni percorsi non sono disponibili o il servizio ha raggiunto il limite.":"Nessun rifornimento compatibile verificato. Modifica il budget o il livello; potrebbe servire più di una sosta.",14,Ui.MUTED),Ui.wide(this,8));
            results.addView(empty,Ui.wide(this,12));addAci(km);return;
        }
        double minimum=Prefs.dynamicSaving(this)?Math.max(.05,Fuel.dynamicThreshold(auto?TripLogic.required(km,consumption,capacity,level,manualRange,plannedReserve)*reference:fill?Fuel.spaceRemaining(capacity,level)*reference:euros)):Prefs.manualSaving(this);
        final TripLogic.Result baseline=TripLogic.referenceStop(found),recommended=TripLogic.recommend(found,minimum,tripPolicy());
        final TripLogic.Result best=recommended!=null?recommended:found.get(0);
        double totalKm=best.beforeKm+best.afterKm,estimatedMinutes=minutes+best.extraMin;
        boolean known=best.verifiedRange&&Double.isFinite(best.arrivalFuel)&&capacity>0;
        boolean safe=known&&best.arrivalFuel>=TripMulti.reserve(capacity,best.initialFuel,manualRange,plannedReserve)-1e-7;
        boolean verified=recommended!=null&&best.candidate.fresh;
        String reserveText=!known?"Autonomia e riserva da verificare":!verified?"Riserva stimata; prezzo da verificare":safe?"Riserva rispettata all'arrivo":"Riserva non rispettata";
        LinearLayout hero=tripHero(a,b,round,best.pump,best.tollKm,totalKm,estimatedMinutes,1,reserveText,safe&&verified,verified);
        if(!verified)hero.addView(Ui.text(this,"Alternativa da verificare: nessun prezzo recente consigliato.",13,Ui.DANGER),Ui.wide(this,5));
        if(!range)hero.addView(Ui.text(this,"Capacità o livello non noti: verifica lo spazio per il rifornimento dalla Home.",13,Ui.DANGER),Ui.wide(this,5));
        double limit=Fuel.maxPumpBudget(capacity,level,reference);
        if(!fill&&!auto&&limit>=0&&euros>limit+.005)hero.addView(Ui.text(this,"Alla partenza entra carburante per circa "+Fuel.e2(limit)+" €. Durante il viaggio lo spazio aumenta; budget verificato alla sosta.",13,Ui.MUTED),Ui.wide(this,5));
        FuelWidgets.saveTrip(this,origin.getText().toString(),destination.getText().toString(),b.label,totalKm,round);
        TripMulti.Stop stop=new TripMulti.Stop();stop.station=best.candidate.station;stop.leg=best.candidate.leg;stop.price=best.price;stop.fresh=best.candidate.fresh;
        TripMulti.Purchase purchase=new TripMulti.Purchase();purchase.stop=stop;
        TripMulti.Plan nav=new TripMulti.Plan();nav.purchases.add(purchase);
        section("Il tuo itinerario");
        for(int leg=0;leg<(round?2:1);leg++){
            tripLeg(leg==0?"↗  Andata":"↙  Ritorno");
            if(leg==stop.leg)itineraryStop(1,stop,best.beforeKm,best.quantity,best.pump,known?best.afterRefuel-best.quantity:Double.NaN,best.afterRefuel,fuel);
            endpoint(leg==0?"Arrivo a destinazione":"Rientro alla partenza",leg==0?b.displayLabel():a.displayLabel());
            addMultiDirections(leg==0?a:b,leg==0?b:a,nav,leg,leg==0?(round?"Andata":"Viaggio"):"Ritorno");
        }
        section("Carburante all'arrivo");
        if(known){
            results.addView(fuelTile(fuel,best.arrivalFuel,capacity,safe),Ui.wide(this,12));
            LinearLayout detail=details(results,"Bilancio dettagliato");detail.addView(balance(best.initialFuel,best.afterRefuel,best.arrivalFuel,best.arrivalRange,capacity,fuel));
        }else results.addView(Ui.text(this,"Livello residuo non verificabile: completa i dati dell'auto.",14,Ui.MUTED),Ui.wide(this,8));
        addAci(km);
        TripLogic.Result comparisonStop=TripLogic.comparisonBaseline(found,best,fill||auto?Double.POSITIVE_INFINITY:euros);
        TripLogic.Savings saving=comparisonStop==null?null:TripLogic.savings(best.pump,best.arrivalFuel,comparisonStop.pump,comparisonStop.arrivalFuel,comparisonReference);
        LinearLayout comparison=details(results,"Convenienza e alternative");
        int previous=results.getChildCount();
        addSavings(saving,comparisonStop==best,best.pump,best.arrivalFuel,best.extraMin,best.extraKm,comparisonStop==null?0:comparisonStop.pump,comparisonStop==null?0:comparisonStop.arrivalFuel,comparisonStop==null?0:comparisonStop.extraMin,comparisonStop==null?0:comparisonStop.extraKm,comparisonStop==null?"":comparisonStop.candidate.station.title+" · "+comparisonStop.candidate.station.address,fuel);
        while(results.getChildCount()>previous){View child=results.getChildAt(previous);results.removeView(child);comparison.addView(child,Ui.wide(this,6));}
        for(int group=0;group<(round?4:3);group++){
            TripLogic.Result pick=null;for(TripLogic.Result x:found)if(x.candidate.group==group&&x.candidate.fresh&&(pick==null||TripLogic.policyScore(x,tripPolicy())<TripLogic.policyScore(pick,tripPolicy())))pick=x;
            comparison.addView(Ui.text(this,TripLogic.groupName(group)+" · "+(pick==null?"non verificato":Fuel.e2(pick.score)+" € · +"+Math.round(pick.extraMin)+" min"),13,Ui.MUTED),Ui.wide(this,5));
        }
        if(baseline!=null&&baseline!=best)comparison.addView(resultCard(baseline,a,b,round,fuel,mode,false,baseline),Ui.wide(this,8));
        for(TripLogic.Result candidate:found)if(candidate!=best&&candidate!=baseline)comparison.addView(resultCard(candidate,a,b,round,fuel,mode,false,baseline),Ui.wide(this,8));
        LinearLayout tech=details(results,"Dettagli del calcolo");
        tech.addView(Ui.text(this,tested+"/"+candidates+" percorsi verificati"+(errors>0?" · "+errors+" non disponibili":"")+" · CSV MIMIT "+date+"\nDeviazione stimata: +"+Fuel.n1(best.extraKm)+" km · +"+Math.round(best.extraMin)+" min\nCarburante deviazione ≈ "+Fuel.e2(best.extraCost)+" € · riserva minima "+plannedReserve+"%",13,Ui.MUTED));
        if(known){double burn=TripMulti.burn(consumption,best.initialFuel,manualRange),without=best.initialFuel-km*burn;tech.addView(Ui.text(this,without>=0?"Senza rifornimento: ≈ "+Math.round(without/burn)+" km all'arrivo"+(without<TripMulti.reserve(capacity,best.initialFuel,manualRange,plannedReserve)?" · sotto la riserva":""):"Senza rifornimento: autonomia insufficiente",13,Ui.MUTED),Ui.wide(this,5));}
        int priceMode=Fuel.priceMode(stop.station,fuel,mode);long stamp=stop.station.communicated[fuel][priceMode];String priceDate=stamp>0?new java.text.SimpleDateFormat("dd/MM HH:mm",Locale.ITALY).format(new Date(stamp)):"data non disponibile";
        tech.addView(Ui.text(this,(stop.station.live[fuel][priceMode]?"Osservaprezzi":"CSV MIMIT")+" · "+priceDate+(fuel<2?" · "+Fuel.modeName(priceMode):"")+"\nConfronto delle soste singole entro il corridoio di ricerca. Prezzi recenti entro 7 giorni. Soglia minima per deviare: "+Fuel.e2(minimum)+" €. Valore convenzionale del tempo: "+Fuel.e2(TripLogic.minuteValue(tripPolicy()))+" €/min (non una spesa reale). "+((fill||auto)?"Confronto a parità di residuo.":"Stessa quantità di confronto.")+" Traffico, pedaggi e orari non inclusi.",12,Ui.MUTED),Ui.wide(this,5));
        results.addView(Ui.text(this,"Piano indicativo verificato sulle distanze stradali. Controlla prezzi, accessi, livelli e disponibilità del carburante.",12,Ui.MUTED),Ui.wide(this,12));
    }
    private View resultCard(final TripLogic.Result r,final TripRouting.Place a,final TripRouting.Place b,final boolean round,int fuel,int mode,boolean best,TripLogic.Result baseline){
        Fuel.Station s=r.candidate.station;LinearLayout c=Ui.card(this);int green=Ui.SUCCESS;
        c.addView(Ui.text(this,(best?"Consigliato · ":"")+TripLogic.groupName(r.candidate.group),13,best?green:Ui.MUTED));
        LinearLayout head=Ui.row(this);TextView title=Ui.text(this,s.title,17,Ui.TEXT);title.setTypeface(Ui.medium());head.addView(title,new LinearLayout.LayoutParams(0,-2,1));TextView price=Ui.text(this,Fuel.e2(r.pump)+" €",18,Ui.TEXT);price.setPadding(Ui.dp(this,8),0,0,0);head.addView(price);c.addView(head,Ui.wide(this,6));
        c.addView(Ui.text(this,s.address,12,Ui.MUTED));
        int priceMode=Fuel.priceMode(s,fuel,mode);long stamp=s.communicated[fuel][priceMode];
        String date=stamp>0?new java.text.SimpleDateFormat("dd/MM HH:mm",Locale.ITALY).format(new Date(stamp)):"data non disponibile";
        c.addView(Ui.text(this,"Sosta dopo "+Fuel.n1(r.beforeKm)+" km · "+(r.extraMin<.5&&r.extraKm<.15?"Sul percorso":"+ "+Math.round(r.extraMin)+" min / "+Fuel.n1(r.extraKm)+" km"),13,Ui.TEXT),Ui.wide(this,8));
        if(!r.candidate.fresh)c.addView(Ui.text(this,"Prezzo da verificare · "+date,13,Ui.DANGER),Ui.wide(this,4));
        if(best&&baseline!=null){String msg=r==baseline?"Sosta con minore tempo di deviazione verificato":"Sosta consigliata secondo lo stile di viaggio";TextView verdict=Ui.text(this,msg,16,green);verdict.setTypeface(Ui.medium());c.addView(verdict,Ui.wide(this,8));}
        c.addView(Ui.text(this,Fuel.n1(r.quantity)+(fuel==3?" kg":" L")+" · "+Fuel.NAMES[fuel]+" · "+Fuel.p3(r.price)+" "+Fuel.UNITS[fuel],14,fuelColor(fuel)),Ui.wide(this,6));
        final LinearLayout details=Ui.column(this);details.setVisibility(View.GONE);Button more=Ui.button(this,"Costi e dettagli ▾",Ui.TEXT_ONLY);c.addView(more);more.setOnClickListener(new View.OnClickListener(){public void onClick(View w){details.setVisibility(details.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);}});
        details.addView(Ui.text(this,"Carburante deviazione: "+Fuel.e2(r.extraCost)+" € · costo confrontabile "+Fuel.e2(r.score)+" €",13,Ui.MUTED));
        double cap=Prefs.tankCapacity(this);int level=Prefs.fillLevel(this);
        if(cap>0&&level>=0){double space=Math.min(cap,Fuel.spaceRemaining(cap,level)+r.beforeKm*Prefs.consumption(this)/100);details.addView(Ui.text(this,"Max alla sosta ≈ "+Fuel.e2(space*r.price)+" €",12,Ui.MUTED),Ui.wide(this,4));}
        details.addView(Ui.text(this,(s.live[fuel][priceMode]?"Osservaprezzi":"CSV MIMIT")+" · "+date+(fuel<2?" · "+Fuel.modeName(priceMode):"")+(r.verifiedRange?" · autonomia stimata compatibile":""),12,Ui.MUTED),Ui.wide(this,4));c.addView(details);
        Button map=Ui.button(this,"Indicazioni con sosta",best?Ui.FILLED:Ui.OUTLINED);c.addView(map,Ui.wide(this,6));map.setOnClickListener(new View.OnClickListener(){public void onClick(View w){openMap(a,b,r,round);}});
        return c;
    }
    private void addSavings(TripLogic.Savings s,boolean same,double pump,double arrival,double extraMin,double extraKm,double basePump,double baseArrival,double baseMin,double baseKm,String refStops,int fuel){
        LinearLayout c=Ui.card(this);c.addView(Ui.text(this,"Convenienza del viaggio",16,Ui.TEXT));
        if(s==null){
            c.addView(Ui.text(this,"Risparmio non stimabile: manca un'alternativa distinta e confrontabile con prezzi recenti.",13,Ui.MUTED),Ui.wide(this,5));
            results.addView(c,Ui.wide(this,6));return;
        }
        if(same){
            c.addView(Ui.text(this,"Hai già selezionato il piano con la deviazione più rapida.",14,Ui.TEXT),Ui.wide(this,5));
            c.addView(Ui.text(this,"Tra le alternative confrontabili non serve un altro piano di riferimento.",12,Ui.MUTED),Ui.wide(this,4));
        }else{
            double diff=s.delta;
            if(Math.abs(diff)<.005)c.addView(Ui.text(this,"Costo equivalente",21,Ui.TEXT),Ui.wide(this,5));
            else{
                int color=diff>0?Ui.SUCCESS:Ui.TEXT;
                c.addView(Ui.text(this,Fuel.e2(Math.abs(diff))+" €"+(Double.isFinite(s.percent)?" · "+Fuel.n1(Math.abs(s.percent))+"%":""),23,color),Ui.wide(this,4));
                c.addView(Ui.text(this,diff>0?"Risparmio stimato":"Costo stimato in più",13,Ui.TEXT),Ui.wide(this,4));
            }
            c.addView(Ui.text(this,"Rispetto al piano con minore tempo di deviazione verificato, a parità di residuo.",12,Ui.MUTED),Ui.wide(this,4));
            c.addView(Ui.text(this,"Piano di riferimento: "+Fuel.e2(s.baseline)+" € · Piano scelto: "+Fuel.e2(s.chosen)+" € (costi equivalenti)",13,Ui.TEXT),Ui.wide(this,5));
            double time=extraMin-baseMin,km=extraKm-baseKm;
            c.addView(Ui.text(this,(time>=0?"+":"−")+Math.round(Math.abs(time))+" min · "+(km>=0?"+":"−")+Fuel.n1(Math.abs(km))+" km rispetto al riferimento",12,Ui.MUTED),Ui.wide(this,4));
        }
        final LinearLayout details=Ui.column(this);details.setVisibility(View.GONE);
        final Button more=Ui.button(this,"Come viene calcolato",Ui.TEXT_ONLY);c.addView(more);c.addView(details);
        more.setOnClickListener(new View.OnClickListener(){public void onClick(View v){boolean open=details.getVisibility()!=View.VISIBLE;details.setVisibility(open?View.VISIBLE:View.GONE);more.setText(open?"Nascondi confronto":"Come viene calcolato");}});
        String unit=fuel==3?" kg":" L";
        details.addView(Ui.text(this,"Alla pompa: scelto "+Fuel.e2(pump)+" € / riferimento "+Fuel.e2(basePump)+" €.",13,Ui.TEXT),Ui.wide(this,4));
        details.addView(Ui.text(this,"Residuo: scelto "+Fuel.n1(arrival)+unit+" / riferimento "+Fuel.n1(baseArrival)+unit+". Confronto a "+Fuel.n1(s.finalFuel)+unit+" finali; differenza valorizzata a "+Fuel.p3(s.reference)+" "+Fuel.UNITS[fuel]+" (media dei prezzi recenti lungo il percorso).",12,Ui.MUTED),Ui.wide(this,4));
        details.addView(Ui.text(this,"Soste del piano di riferimento:\n"+refStops,12,Ui.TEXT),Ui.wide(this,5));
        details.addView(Ui.text(this,"Stima tra i soli piani verificati, non confronto con tutti i viaggi tradizionali. Carburante delle deviazioni già incluso. Esclusi pedaggi, traffico, parcheggi e valore monetario del tempo.",12,Ui.MUTED),Ui.wide(this,4));
        results.addView(c,Ui.wide(this,6));
    }
    private void addAci(final double km){
        final LinearLayout card=Ui.column(this);separator(results,20);results.addView(card,Ui.wide(this,14));renderAci(card,km);
        final String vehicle=Garage.active(this),route=origin.getText().toString().trim()+" → "+destination.getText().toString().trim();
        Button saveTrip=Ui.button(this,"Registra trasferta",Ui.OUTLINED);saveTrip.setOnClickListener(v->{if(!vehicle.equals(Garage.active(this))){Toast.makeText(this,"Ricalcola il viaggio per l'auto attiva",Toast.LENGTH_SHORT).show();return;}Intent i=new Intent(this,ProfessionalActivity.class);i.putExtra("vehicle",vehicle);i.putExtra("trips",true);i.putExtra("newTrip",true);i.putExtra("km",km);i.putExtra("route",route);startActivity(i);});results.addView(saveTrip,Ui.wide(this,8));
    }
    private void renderAci(final LinearLayout card,final double km){
        card.removeAllViews();
        double rate=TripOptions.rate(this);
        card.addView(Ui.text(this,"Rimborso chilometrico ACI",15,Ui.TEXT));
        if(rate>0){
            card.addView(heading(Fuel.e2(km*rate)+" €",26),Ui.wide(this,4));
            card.addView(Ui.text(this,TripOptions.source(this),13,Ui.MUTED),Ui.wide(this,4));
        }else card.addView(Ui.text(this,"Tariffa da configurare per questo veicolo",13,Ui.MUTED),Ui.wide(this,4));
        LinearLayout aciDetails=details(card,"Dettagli rimborso");if(rate>0)aciDetails.addView(Ui.text(this,Fuel.n1(km)+" km × "+TripOptions.format(rate)+" €/km",13,Ui.MUTED));aciDetails.addView(Ui.text(this,"Stima sul percorso base, esclusi pedaggi e parcheggi. Verifica tariffa e km effettivi.",12,Ui.MUTED),Ui.wide(this,4));
        Button button=Ui.button(this,rate>0?"Verifica tariffa":"Trova tariffa ACI",Ui.TEXT_ONLY);button.setOnClickListener(new View.OnClickListener(){public void onClick(View w){TripOptions.aci(TripActivity.this,new Runnable(){public void run(){renderAci(card,km);}});}});aciDetails.addView(button);
    }
    private void collapseForm(){boolean wide=Ui.wideTablet(this);tripForm.setVisibility(wide?View.VISIBLE:View.GONE);editTrip.setVisibility(wide?View.GONE:View.VISIBLE);((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(destination.getWindowToken(),0);}
    private LinearLayout balance(double initial,double after,double arrival,double km,double cap,int fuel){
        LinearLayout card=Ui.card(this);TextView title=Ui.text(this,"Bilancio carburante",16,Ui.TEXT);title.setTypeface(Ui.medium());card.addView(title);
        String unit=fuel==3?" kg":" L";
        card.addView(Ui.text(this,"Partenza "+Fuel.n1(initial)+unit+(Double.isFinite(after)?" · Dopo sosta "+Fuel.n1(after)+unit:""),13,Ui.MUTED),Ui.wide(this,6));
        card.addView(Ui.text(this,"All'arrivo ≈ "+Fuel.n1(arrival)+unit+" · "+Math.round(100*arrival/cap)+"%",18,Ui.TEXT),Ui.wide(this,6));
        View bar=Ui.meter(this,(int)Math.round(100*arrival/cap),100*arrival/cap<plannedReserve?Ui.WARNING:Ui.ACCENT);LinearLayout.LayoutParams meterLp=new LinearLayout.LayoutParams(-1,Ui.dp(this,8));meterLp.topMargin=Ui.dp(this,8);card.addView(bar,meterLp);
        card.addView(Ui.text(this,"Autonomia residua stimata ≈ "+Math.round(km)+" km · riserva "+plannedReserve+"%",12,Ui.MUTED),Ui.wide(this,6));return card;
    }
    private void showNoStop(final TripRouting.Place a,final TripRouting.Place b,TripLogic.Route out,TripLogic.Route back,double cap,int level,int manualRange,double consumption){
        final boolean round=back!=null;double km=out.km+(round?back.km:0),minutes=out.minutes+(round?back.minutes:0);
        status.setText("");FuelWidgets.saveTrip(this,origin.getText().toString(),destination.getText().toString(),b.label,km,round);results.removeAllViews();collapseForm();
        tripHero(a,b,round,0,out.tollKm+(back==null?0:back.tollKm),km,minutes,0,"Riserva rispettata nella stima",true,true);
        results.addView(Ui.text(this,"Nessun rifornimento necessario. Il carburante già nel serbatoio verrà comunque consumato.",14,Ui.MUTED),Ui.wide(this,8));
        section("Il tuo itinerario");TripMulti.Plan nav=new TripMulti.Plan();
        for(int leg=0;leg<(round?2:1);leg++){
            tripLeg(leg==0?"↗  Andata":"↙  Ritorno");
            endpoint(leg==0?"Arrivo a destinazione":"Rientro alla partenza",leg==0?b.displayLabel():a.displayLabel());
            addMultiDirections(leg==0?a:b,leg==0?b:a,nav,leg,leg==0?(round?"Andata":"Viaggio"):"Ritorno");
        }
        double initial=cap*level/100.0,burn=TripMulti.burn(consumption,initial,manualRange),arrival=Math.max(0,initial-km*burn),remaining=arrival/burn;
        if(manualRange>=0)remaining=Math.min(remaining,Math.max(0,manualRange-km));
        section("Carburante all'arrivo");results.addView(fuelTile(Prefs.fuel(this),arrival,cap,true),Ui.wide(this,12));
        details(results,"Bilancio dettagliato").addView(balance(initial,Double.NaN,arrival,remaining,cap,Prefs.fuel(this)));addAci(km);
        details(results,"Dettagli del calcolo").addView(Ui.text(this,"Percorso base · riserva minima "+plannedReserve+"%",13,Ui.MUTED));
    }
    private void openMap(TripRouting.Place a,TripRouting.Place b,TripLogic.Result r,boolean round){
        Fuel.Station s=r==null?null:r.candidate.station;
        String start=a.point.lat+","+a.point.lng,end=b.point.lat+","+b.point.lng,stop=s==null?"":s.lat+","+s.lng;
        String way=r==null?(round?end:""):round?(r.candidate.leg==0?stop+"|"+end:end+"|"+stop):stop;
        Uri.Builder builder=Uri.parse("https://www.google.com/maps/dir/").buildUpon().appendQueryParameter("api","1").appendQueryParameter("origin",start).appendQueryParameter("destination",round?start:end).appendQueryParameter("travelmode","driving");if(!way.isEmpty())builder.appendQueryParameter("waypoints",way);Uri uri=builder.build();
        try{startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(Exception e){Toast.makeText(this,"Mappe non disponibili",Toast.LENGTH_SHORT).show();}
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration configuration){
        super.onConfigurationChanged(configuration);
        if(Ui.wideTablet(this)&&tripForm!=null&&editTrip!=null&&editTrip.getVisibility()==View.VISIBLE){tripForm.setVisibility(View.VISIBLE);editTrip.setVisibility(View.GONE);}
    }
    @Override protected void onDestroy(){generation++;if(worker!=null)worker.interrupt();stopLocation();super.onDestroy();}
}
