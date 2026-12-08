package com.mdovideo.rifornimento;
import android.app.*;
import android.widget.*;
import android.view.*;
import android.text.InputType;
import java.util.*;
import java.text.SimpleDateFormat;

/** Receipt editor. Optional fields remain unknown rather than being estimated. */
final class RefuelEditor {
    interface Save{boolean save(History.Entry e);}
    private static EditText field(Activity a,LinearLayout body,String title,String hint,String value,int type){
        EditText e=new EditText(a);e.setHint(hint);e.setText(value);e.setInputType(type);e.setSingleLine(true);body.addView(Ui.field(a,title,e,null),Ui.wide(a,10));return e;
    }
    private static double number(EditText v){return Double.parseDouble(v.getText().toString().trim().replace(',','.'));}
    static void show(Activity a,History.Entry old,Save callback){
        LinearLayout body=Ui.column(a);body.setPadding(Ui.dp(a,20),Ui.dp(a,12),Ui.dp(a,20),Ui.dp(a,16));
        LinearLayout titleRow=Ui.row(a);ImageButton back=Ui.iconButton(a,R.drawable.i_back,"Indietro",Ui.TEXT);titleRow.addView(back);titleRow.addView(Ui.heading(a,old==null?"Registra rifornimento":"Modifica rifornimento",21),new LinearLayout.LayoutParams(0,-2,1));body.addView(titleRow);
        LinearLayout vehicle=Ui.card(a);vehicle.addView(Ui.text(a,"Automobile",12,Ui.MUTED));vehicle.addView(Ui.heading(a,Ui.shortVehicle(Prefs.carModel(a)),16),Ui.wide(a,4));body.addView(vehicle,Ui.wide(a,10));
        Button scan=Ui.button(a,"Scansiona scontrino",Ui.OUTLINED);if(old==null){body.addView(scan,Ui.wide(a,10));body.addView(Ui.text(a,"Lettura offline · controlla i dati prima di salvarli",12,Ui.MUTED),Ui.wide(a,4));}
        int[] supported=Prefs.supportedFuels(a);List<Integer> fuels=new ArrayList<Integer>();for(int f:supported)fuels.add(f);if(old!=null&&!fuels.contains(old.fuel))fuels.add(old.fuel);
        String[] names=new String[fuels.size()];for(int i=0;i<names.length;i++)names[i]=fuels.get(i)<0?"Non registrato":Fuel.NAMES[fuels.get(i)];
        Spinner spinner=new Spinner(a);ArrayAdapter<String> adapter=new ArrayAdapter<String>(a,android.R.layout.simple_spinner_item,names);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);spinner.setAdapter(adapter);spinner.setSelection(Math.max(0,fuels.indexOf(old==null?Prefs.fuel(a):old.fuel)));body.addView(Ui.heading(a,"Carburante",15),Ui.wide(a,12));body.addView(spinner,Ui.wide(a,4));
        int decimal=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL;
        EditText amount=field(a,body,"Importo (€)","0,00",old==null?"":Fuel.e2(old.euros),decimal);
        EditText qty=field(a,body,"Quantità acquistata","Facoltativa (L o kg)",old!=null&&History.validQuantity(old.quantity)?Double.toString(old.quantity):"",decimal);
        TextView price=Ui.text(a,"Prezzo unitario calcolato dall'importo e dalla quantità",13,Ui.MUTED);body.addView(price,Ui.wide(a,5));
        android.text.TextWatcher watcher=new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int af){} public void onTextChanged(CharSequence s,int st,int before,int count){try{double e=number(amount),q=number(qty);int f=fuels.get(spinner.getSelectedItemPosition());price.setText(History.valid(e)&&History.validQuantity(q)&&f>=0?"Prezzo unitario: "+Fuel.p3(e/q)+" €/"+(f==3?"kg":"L"):"Prezzo unitario calcolato dall'importo e dalla quantità");}catch(Exception ignored){price.setText("Prezzo unitario calcolato dall'importo e dalla quantità");}}public void afterTextChanged(android.text.Editable e){}};
        amount.addTextChangedListener(watcher);qty.addTextChangedListener(watcher);
        spinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long id){int f=fuels.get(position);qty.setHint(f==3?"kg acquistati (facoltativo)":"Litri acquistati (facoltativo)");watcher.onTextChanged("",0,0,0);}public void onNothingSelected(android.widget.AdapterView<?> p){}});
        EditText km=field(a,body,"Chilometraggio","Contachilometri (facoltativo)",old!=null&&old.odometer>=0?Integer.toString(old.odometer):"",InputType.TYPE_CLASS_NUMBER);
        Button scanKm=Ui.button(a,"Leggi km dal cruscotto",Ui.OUTLINED);if(old==null){body.addView(scanKm,Ui.wide(a,2));
            int last=DashboardMemory.odometer(a);long at=DashboardMemory.time(a);
            if(last>=0&&at>0){final String stamp=new SimpleDateFormat("dd/MM/yyyy HH:mm",Locale.ITALY).format(new Date(at));Button reuse=Ui.button(a,"Ultima lettura: "+last+" km",Ui.TEXT_ONLY);body.addView(reuse,Ui.wide(a,2));reuse.setOnClickListener(b->new AlertDialog.Builder(a).setTitle("Usare la lettura del cruscotto?").setMessage(last+" km, confermati il "+stamp+". Verifica che corrispondano alla data del rifornimento.").setNegativeButton("Annulla",null).setPositiveButton("Usa valore",(d,n)->km.setText(Integer.toString(last))).show());}
        }
        EditText station=field(a,body,"Distributore","Nome (facoltativo)",old==null?"":old.station,InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        long[] time={old==null?System.currentTimeMillis():old.time};SimpleDateFormat fmt=new SimpleDateFormat("dd MMM yyyy",Locale.ITALY);
        Button date=Ui.button(a,time[0]>0?fmt.format(new Date(time[0])):"Data non registrata",Ui.OUTLINED);body.addView(date,Ui.wide(a,12));date.setOnClickListener(v->{Calendar cal=Calendar.getInstance();if(time[0]>0)cal.setTimeInMillis(time[0]);DatePickerDialog picker=new DatePickerDialog(a,(view,y,m,d)->{Calendar c=Calendar.getInstance();c.set(y,m,d);time[0]=Math.min(c.getTimeInMillis(),System.currentTimeMillis());date.setText(fmt.format(new Date(time[0])));},cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH));picker.getDatePicker().setMaxDate(System.currentTimeMillis());picker.show();});
        CheckBox full=new CheckBox(a);full.setText("Ho fatto il pieno");full.setTextColor(Ui.TEXT);full.setChecked(old!=null&&old.full);body.addView(full,Ui.wide(a,8));
        final boolean dual=supported.length>1;
        LinearLayout measured=Ui.column(a);
        EditText fuelDistance=new EditText(a);fuelDistance.setInputType(InputType.TYPE_CLASS_NUMBER);fuelDistance.setHint("Facoltativo");
        if(old!=null&&old.fuelKm>=0)fuelDistance.setText(Integer.toString(old.fuelKm));
        measured.addView(Ui.field(a,"Km con questo carburante dal pieno precedente",fuelDistance,null),Ui.wide(a,4));
        measured.addView(Ui.text(a,"Solo i km con l'alimentazione scelta, non il totale. Compila se li conosci e hai registrato tutti i rifornimenti. Occorrono anche quantità e contachilometri.",12,Ui.MUTED),Ui.wide(a,4));
        body.addView(measured,Ui.wide(a,4));
        Runnable update=()->measured.setVisibility((dual||old!=null&&old.fuelKm>=0)&&full.isChecked()&&fuels.get(spinner.getSelectedItemPosition())>=0?View.VISIBLE:View.GONE);
        full.setOnCheckedChangeListener((button,checked)->update.run());update.run();
        final int[] priorFuel={fuels.get(spinner.getSelectedItemPosition())};
        spinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long itemId){int f=fuels.get(position);if(f!=priorFuel[0]){fuelDistance.setText("");priorFuel[0]=f;}qty.setHint(f==3?"kg acquistati (facoltativo)":"Litri acquistati (facoltativo)");watcher.onTextChanged("",0,0,0);update.run();}public void onNothingSelected(android.widget.AdapterView<?> p){}});
        body.addView(Ui.text(a,"Per calcolare il consumo reale, registra quantità e contachilometri a ogni rifornimento e conferma i pieni.",12,Ui.MUTED),Ui.wide(a,4));
        if(old==null)body.addView(Ui.text(a,"Per un rifornimento di oggi il livello del carburante scelto diventa 100% se confermi il pieno; altrimenti va aggiornato. Le altre alimentazioni restano invariate.",12,Ui.MUTED),Ui.wide(a,5));
        Button save=Ui.button(a,"Salva rifornimento",Ui.FILLED);Ui.icon(save,R.drawable.i_check);body.addView(save,Ui.wide(a,16));Button cancel=Ui.button(a,"Annulla",Ui.TEXT_ONLY);body.addView(cancel,Ui.wide(a,4));
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.setBackgroundColor(Ui.SURFACE);scroll.addView(body);Dialog dialog=new Dialog(a,Ui.light?android.R.style.Theme_Material_Light_NoActionBar:android.R.style.Theme_Material_NoActionBar);dialog.setContentView(scroll);cancel.setOnClickListener(v->dialog.dismiss());back.setOnClickListener(v->dialog.dismiss());
        if(old==null)scanKm.setOnClickListener(v->{
            final String vehicleId=Garage.active(a);
            ReceiptCapture.Callback received=raw->{
                if(!dialog.isShowing()||a.isFinishing()||a.isDestroyed()||!vehicleId.equals(Garage.active(a)))return;
                OdometerReader.Result result=OdometerReader.parse(raw);
                LinearLayout review=Ui.column(a);review.setPadding(Ui.dp(a,16),0,Ui.dp(a,16),Ui.dp(a,8));
                TextView hint=Ui.text(a,result.unique()>=0?(result.explicit?"Contachilometri totale individuato. Verifica le cifre nella foto.":"Valore in km individuato. Verifica che sia il totale, non autonomia o parziale."):"Lettura non univoca. Scegli un valore oppure inserisci i km totali.",14,Ui.MUTED);
                review.addView(hint);
                EditText value=new EditText(a);value.setInputType(InputType.TYPE_CLASS_NUMBER);value.setSingleLine(true);value.setHint("Km totali");
                if(result.unique()>=0)value.setText(Integer.toString(result.unique()));
                review.addView(Ui.field(a,"Contachilometri totale (km)",value,null),Ui.wide(a,8));
                if(result.candidates.size()>1)for(int candidate:result.candidates){
                    Button pick=Ui.button(a,candidate+" km",Ui.OUTLINED);pick.setOnClickListener(b->value.setText(Integer.toString(candidate)));review.addView(pick,Ui.wide(a,4));
                }
                Button rawButton=Ui.button(a,"Mostra testo riconosciuto",Ui.TEXT_ONLY);
                rawButton.setOnClickListener(b->new AlertDialog.Builder(a).setTitle("Testo OCR").setMessage(raw==null||raw.trim().isEmpty()?"Nessun testo":raw.substring(0,Math.min(raw.length(),4000))).setPositiveButton("Chiudi",null).show());
                review.addView(rawButton,Ui.wide(a,4));
                ScrollView rs=new ScrollView(a);rs.addView(review);
                AlertDialog reviewDialog=new AlertDialog.Builder(a).setTitle("Verifica chilometraggio").setView(rs).setNegativeButton("Annulla",null).setPositiveButton("Usa valore",null).create();
                reviewDialog.setOnShowListener(d->reviewDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
                    int n;try{n=Integer.parseInt(value.getText().toString().trim());if(n<0||n>3000000)throw new NumberFormatException();}catch(NumberFormatException ex){value.setError("Inserisci da 0 a 3.000.000 km");return;}
                    final int accepted=n;final Runnable apply=()->{if(dialog.isShowing()&&vehicleId.equals(Garage.active(a)))km.setText(Integer.toString(accepted));reviewDialog.dismiss();};
                    History.Entry prev=null,next=null;for(History.Entry h:Prefs.history(a)){if(h.odometer<0||h.time<=0)continue;if(h.time<=time[0]&&(prev==null||h.time>prev.time))prev=h;if(h.time>time[0]&&(next==null||h.time<next.time))next=h;}
                    if(prev!=null&&accepted<prev.odometer||next!=null&&accepted>next.odometer)new AlertDialog.Builder(a).setTitle("Controlla i chilometri").setMessage("Il valore non è coerente con lo storico vicino alla data del rifornimento. Verifica che sia il contachilometri totale e che la data sia corretta.").setNegativeButton("Correggi",null).setPositiveButton("Usa comunque",(dd,nn)->apply.run()).show();else apply.run();
                }));reviewDialog.show();
            };
            new AlertDialog.Builder(a).setTitle("Fotografa i km totali").setMessage("Inquadra da vicino il display del contachilometri, a veicolo fermo. La lettura resta sul dispositivo.")
                .setPositiveButton("Scatta foto",(d,n)->ReceiptCapture.launch(a,true,true,received)).setNeutralButton("Galleria",(d,n)->ReceiptCapture.launch(a,false,true,received)).setNegativeButton("Annulla",null).show();
        });
        if(old==null)scan.setOnClickListener(v->{
            ReceiptCapture.Callback received=raw->{if(!dialog.isShowing()||a.isFinishing()||a.isDestroyed())return;
                LinearLayout review=Ui.column(a);review.setPadding(Ui.dp(a,16),0,Ui.dp(a,16),Ui.dp(a,8));
                review.addView(Ui.text(a,"Controlla il testo riconosciuto. Verranno proposti soltanto i dati leggibili.",14,Ui.MUTED));
                EditText content=new EditText(a);content.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);content.setMinLines(4);content.setMaxLines(10);content.setText(raw);content.setHint("Incolla o correggi il testo dello scontrino");review.addView(content,Ui.wide(a,8));
                AlertDialog textDialog=new AlertDialog.Builder(a).setTitle("Testo scontrino").setView(review).setNegativeButton("Annulla",null).setPositiveButton("Analizza",null).create();
                textDialog.setOnShowListener(d->textDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
                    ReceiptParser.Result r=ReceiptParser.parse(content.getText().toString());
                    if(r.conflict){new AlertDialog.Builder(a).setTitle("Dati da verificare").setMessage(r.warning+"\nCorreggi il testo oppure inserisci i valori manualmente.").setPositiveButton("OK",null).show();return;}
                    if(r.fuel>=0&&!fuels.contains(r.fuel)){new AlertDialog.Builder(a).setTitle("Carburante diverso").setMessage("Lo scontrino non corrisponde alle alimentazioni di questo veicolo.").setPositiveButton("OK",null).show();return;}
                    int targetFuel=r.fuel>=0?r.fuel:fuels.get(spinner.getSelectedItemPosition());
                    if(!r.unit.isEmpty()&&(targetFuel==3)!=r.unit.equals("kg")){new AlertDialog.Builder(a).setTitle("Verifica l'unità").setMessage("La quantità dello scontrino non corrisponde al carburante selezionato.").setPositiveButton("OK",null).show();return;}
                    String proposal=(Double.isFinite(r.total)?"Importo: "+Fuel.e2(r.total)+" €\n":"")+(Double.isFinite(r.quantity)?"Quantità: "+r.quantity+" "+r.unit+"\n":"")+(Double.isFinite(r.price)?"Prezzo letto: "+Fuel.p3(r.price)+" € per unità\n":"")+(r.fuel>=0?"Carburante: "+Fuel.NAMES[r.fuel]+"\n":"")+(r.date>0?"Data: "+fmt.format(new Date(r.date))+"\n":"")+(r.odometer>=0?"Contachilometri: "+r.odometer+" km\n":"")+(r.station.isEmpty()?"":"Distributore: "+r.station+"\n")+(r.warning.isEmpty()?"":"\n"+r.warning);
                    new AlertDialog.Builder(a).setTitle("Dati da importare").setMessage(proposal.isEmpty()?"Nessun dato rilevato":proposal).setNegativeButton("Indietro",null).setPositiveButton("Compila modulo",(dd,nn)->{
                        if(!dialog.isShowing())return;
                        if(r.fuel>=0)spinner.setSelection(fuels.indexOf(r.fuel));if(Double.isFinite(r.total))amount.setText(Fuel.e2(r.total));if(Double.isFinite(r.quantity))qty.setText(Double.toString(r.quantity));
                        if(r.odometer>=0)km.setText(Integer.toString(r.odometer));if(!r.station.isEmpty())station.setText(r.station);if(r.date>0){time[0]=r.date;date.setText(fmt.format(new Date(time[0])));}textDialog.dismiss();
                    }).show();
                }));textDialog.show();
            };
            new AlertDialog.Builder(a).setTitle("Importa scontrino").setItems(new String[]{"Scatta foto","Scegli dalla galleria","Incolla testo"},(d,n)->{if(n==2)received.received("");else ReceiptCapture.launch(a,n==0,received);}).setNegativeButton("Annulla",null).show();
        });
        save.setOnClickListener(v->{try{double e=number(amount),q=qty.getText().toString().trim().isEmpty()?Double.NaN:number(qty);int od=km.getText().toString().trim().isEmpty()?-1:Integer.parseInt(km.getText().toString().trim());int f=fuels.get(spinner.getSelectedItemPosition());int driven=measured.getVisibility()==View.VISIBLE&&!fuelDistance.getText().toString().trim().isEmpty()?Integer.parseInt(fuelDistance.getText().toString().trim()):-1;History.Entry entry=new History.Entry(time[0],e,f,q,od,full.isChecked(),station.getText().toString().trim(),driven);if(!History.validEntry(entry)||(!Double.isNaN(q)&&f<0)){Toast.makeText(a,"Controlla importo (max 500 €), quantità, carburante, km e nome distributore (max 80 byte).",Toast.LENGTH_LONG).show();return;}if(callback.save(entry))dialog.dismiss();else Toast.makeText(a,"Salvataggio non riuscito",Toast.LENGTH_SHORT).show();}catch(RuntimeException ex){Toast.makeText(a,"Controlla i valori numerici.",Toast.LENGTH_SHORT).show();}});dialog.show();if(dialog.getWindow()!=null){dialog.getWindow().setLayout(-1,-1);dialog.getWindow().setStatusBarColor(Ui.SURFACE);dialog.getWindow().setNavigationBarColor(Ui.SURFACE);}
    }
}
