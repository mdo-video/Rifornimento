package com.mdovideo.rifornimento;
import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.io.*;

/** Per-vehicle ownership and professional mileage, with separate totals. */
public class ProfessionalActivity extends ThemedActivity {
    private static final int EXPORT_CSV=14601,EXPORT_PDF=14602;
    private String id;
    private int year;
    private boolean tripMode,offerTrip;
    private double suggestedKm;
    private String suggestedRoute="";
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);id=b==null?getIntent().getStringExtra("vehicle"):b.getString("vehicle");if(id==null)id=Garage.active(this);
        year=b==null?LocalDate.now().getYear():b.getInt("year",LocalDate.now().getYear());
        tripMode=b==null?getIntent().getBooleanExtra("trips",false):b.getBoolean("trips");
        offerTrip=b==null&&getIntent().getBooleanExtra("newTrip",false);
        suggestedKm=getIntent().getDoubleExtra("km",0);String route=getIntent().getStringExtra("route");suggestedRoute=route==null?"":route;
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("vehicle",id);b.putInt("year",year);b.putBoolean("trips",tripMode);}
    @Override protected void onResume(){super.onResume();if(!active()){finish();return;}build();if(offerTrip){offerTrip=false;editTrip(-1,null);}}
    private boolean active(){return id!=null&&Garage.ids(this).contains(id)&&id.equals(Garage.active(this));}
    private LocalDate start(){return LocalDate.of(year,1,1);}
    private LocalDate end(){LocalDate now=LocalDate.now();return year==now.getYear()?now:LocalDate.of(year,12,31);}
    private String money(long n){return CostLedger.money(n)+" €";}
    private void error(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    private Button action(String title,int style,Runnable fn){Button b=Ui.button(this,title,style);b.setOnClickListener(v->fn.run());return b;}
    private void line(LinearLayout card,String title,String value){
        LinearLayout row=Ui.row(this);row.addView(Ui.text(this,title,14,Ui.MUTED),new LinearLayout.LayoutParams(0,-2,1));row.addView(Ui.heading(this,value,15));card.addView(row,Ui.wide(this,9));
    }
    private List<CostLedger.Cost> costs(){return ProfessionalStore.costs(this,id);}
    private List<CostLedger.Trip> trips(){return ProfessionalStore.trips(this,id);}
    private List<VehicleCare.Reading> readings(){
        List<VehicleCare.Reading> out=new ArrayList<>(VehicleCare.readings(this,id));
        int km=DashboardMemory.odometer(this);long t=DashboardMemory.time(this);
        if(km>=0&&t>0&&t<=System.currentTimeMillis())out.add(new VehicleCare.Reading(t,km));
        return out;
    }
    private void build(){
        if(!active()){finish();return;}
        Ui.Page p=Ui.page(this,tripMode?"Trasferte":"Costi di possesso",true);
        LinearLayout c=p.content;
        LinearLayout tabs=Ui.row(this);tabs.addView(action("Costi",tripMode?Ui.OUTLINED:Ui.FILLED,()->{tripMode=false;build();}),new LinearLayout.LayoutParams(0,-2,1));tabs.addView(action("Trasferte",tripMode?Ui.FILLED:Ui.OUTLINED,()->{tripMode=true;build();}),new LinearLayout.LayoutParams(0,-2,1));c.addView(tabs,Ui.wide(this,4));
        LinearLayout selector=Ui.row(this);
        Button prev=action("‹",Ui.TEXT_ONLY,()->{if(year>1900){year--;build();}}),next=action("›",Ui.TEXT_ONLY,()->{if(year<LocalDate.now().getYear()){year++;build();}});prev.setEnabled(year>1900);next.setEnabled(year<LocalDate.now().getYear());prev.setContentDescription("Anno precedente");next.setContentDescription("Anno successivo");
        selector.addView(prev);TextView current=Ui.heading(this,Integer.toString(year),20);current.setGravity(android.view.Gravity.CENTER);selector.addView(current,new LinearLayout.LayoutParams(0,-2,1));selector.addView(next);c.addView(selector,Ui.wide(this,8));
        c.addView(Ui.text(this,Ui.shortVehicle(Garage.title(this,id))+" · "+start()+" — "+end(),13,Ui.MUTED),Ui.wide(this,4));
        LinearLayout[] panes=Ui.split(c,.46f);LinearLayout left=panes[0],right=panes[1];
        if(tripMode)renderTrips(left,right);else renderCosts(left,right);
        LinearLayout exp=Ui.row(this);exp.addView(action("Esporta CSV",Ui.OUTLINED,()->export(false)),new LinearLayout.LayoutParams(0,-2,1));exp.addView(action("Esporta PDF",Ui.OUTLINED,()->export(true)),new LinearLayout.LayoutParams(0,-2,1));c.addView(exp,Ui.wide(this,16));
    }
    private void renderCosts(LinearLayout left,LinearLayout right){
        List<History.Entry> h=Prefs.history(this);List<Maintenance.Entry> m=Maintenance.entries(this,id);List<CostLedger.Cost> rows=costs();
        CostLedger.Summary s=CostLedger.summarize(h,m,rows,start(),end());
        long days=ChronoUnit.DAYS.between(start(),end())+1;
        LinearLayout hero=Ui.hero(this);hero.addView(Ui.text(this,"Spese registrate nel periodo",13,Ui.MUTED));hero.addView(Ui.value(this,money(s.total()),true),Ui.wide(this,6));
        line(hero,"Media giornaliera",money(Math.round(s.total()/(double)days)));
        line(hero,"Media per 30 giorni",money(Math.round(s.total()*30.0/days)));
        hero.addView(Ui.text(this,"Spese di cassa, non costo economico completo. Esclusi importi non registrati e svalutazione.",12,Ui.MUTED),Ui.wide(this,8));left.addView(hero,Ui.wide(this,8));
        LinearLayout mix=Ui.card(this);mix.addView(Ui.heading(this,"Ripartizione delle spese",18));
        String[] names=names();int[] colors={Ui.ACCENT,Ui.SUCCESS,Ui.WARNING,Ui.MUTED,Ui.TEXT,Ui.DANGER,Ui.ACCENT};
        for(int i=0;i<names.length;i++){line(mix,names[i],money(s.cents[i]));if(s.cents[i]>0&&s.total()>0){View bar=Ui.meter(this,(int)Math.round(100.0*s.cents[i]/s.total()),colors[i]);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,Ui.dp(this,6));lp.topMargin=Ui.dp(this,5);mix.addView(bar,lp);}}
        if(s.unknown>0)mix.addView(Ui.text(this,s.unknown+" voci senza data o importo utilizzabile; escluse dal totale.",12,Ui.WARNING),Ui.wide(this,8));left.addView(mix,Ui.wide(this,10));
        LinearLayout distance=Ui.card(this);distance.addView(Ui.heading(this,"Costo per chilometro",18));CostLedger.Distance d=CostLedger.distance(readings(),h,start(),end());
        if(d==null)distance.addView(Ui.text(this,"Servono due letture coerenti in giorni diversi. Registra i km nel Garage o nei rifornimenti.",13,Ui.MUTED),Ui.wide(this,5));
        else{CostLedger.Summary partial=CostLedger.summarize(h,m,rows,d.from,d.to);line(distance,d.km+" km rilevati",String.format(Locale.ITALY,"%.3f €/km",partial.total()/100.0/d.km));distance.addView(Ui.text(this,d.from+" — "+d.to+" · "+money(partial.total())+" di spese registrate nelle date delle letture. Stima parziale, non include costi mancanti.",12,Ui.MUTED),Ui.wide(this,6));}
        left.addView(distance,Ui.wide(this,10));
        right.addView(action("Registra altra spesa",Ui.FILLED,()->editCost(-1,null)),Ui.wide(this,8));
        LinearLayout log=Ui.card(this);log.addView(Ui.heading(this,"Assicurazione, bollo e altre spese",17));int count=0;
        List<Integer> order=new ArrayList<>();for(int i=0;i<rows.size();i++)if(CostLedger.in(rows.get(i).date,start(),end()))order.add(i);
        order.sort((a,b)->rows.get(b).date.compareTo(rows.get(a).date));LinearLayout older=null;
        for(int i:order){CostLedger.Cost x=rows.get(i);if(count==10)older=Ui.disclosure(log,"Altre registrazioni",(order.size()-10)+" voci",false);LinearLayout target=count<10?log:older;
            if(count>0&&count!=10)Ui.rule(target,4);LinearLayout row=Ui.settingRow(this,R.drawable.i_euro,CostLedger.LABELS[x.kind],x.date+(x.note.isEmpty()?"":" · "+x.note),0,Ui.heading(this,money(x.cents),15),v->editCost(i,x));Ui.plainRow(row);target.addView(row);count++;}
        if(count==0)log.addView(Ui.text(this,"Nessuna spesa aggiuntiva nel periodo.",13,Ui.MUTED),Ui.wide(this,6));
        log.addView(Ui.text(this,"Carburante e manutenzione provengono dai registri esistenti: non inserirli di nuovo qui.",12,Ui.MUTED),Ui.wide(this,8));right.addView(log,Ui.wide(this,8));
        right.addView(action("Apri storico carburante",Ui.OUTLINED,()->startActivity(new Intent(this,HistoryActivity.class))),Ui.wide(this,8));
        right.addView(action("Apri manutenzione",Ui.OUTLINED,()->{Intent i=new Intent(this,MaintenanceActivity.class);i.putExtra("vehicle",id);startActivity(i);}),Ui.wide(this,8));
    }
    private static String[] names(){String[] a=new String[2+CostLedger.LABELS.length];a[0]="Carburante";a[1]="Manutenzione";System.arraycopy(CostLedger.LABELS,0,a,2,CostLedger.LABELS.length);return a;}
    private void renderTrips(LinearLayout left,LinearLayout right){
        List<CostLedger.Trip> all=trips();long mileage=0,extra=0,km10=0;int n=0;
        List<Integer> order=new ArrayList<>();for(int i=0;i<all.size();i++){CostLedger.Trip t=all.get(i);if(!CostLedger.in(t.date,start(),end()))continue;mileage+=t.mileage();extra+=t.extras;km10+=t.km10;n++;order.add(i);}
        LinearLayout hero=Ui.hero(this);hero.addView(Ui.text(this,"Rimborsi stimati da richiedere",13,Ui.MUTED));hero.addView(Ui.value(this,money(mileage+extra),true),Ui.wide(this,5));
        line(hero,"Chilometri registrati",Fuel.n1(km10/10.0)+" km");line(hero,"Rimborso chilometrico",money(mileage));line(hero,"Spese accessorie",money(extra));line(hero,"Trasferte",Integer.toString(n));hero.addView(Ui.text(this,"Importi da verificare: non attestano un rimborso pagato né la deducibilità fiscale. Non inclusi nei costi di possesso.",12,Ui.MUTED),Ui.wide(this,8));left.addView(hero,Ui.wide(this,8));
        left.addView(action("Registra trasferta",Ui.FILLED,()->editTrip(-1,null)),Ui.wide(this,10));
        left.addView(action("Configura tariffa chilometrica",Ui.OUTLINED,()->TripOptions.aci(this,()->build())),Ui.wide(this,8));
        LinearLayout log=Ui.card(this);log.addView(Ui.heading(this,"Registro trasferte",18));order.sort((a,b)->all.get(b).date.compareTo(all.get(a).date));int count=0;LinearLayout older=null;
        for(int i:order){CostLedger.Trip t=all.get(i);if(count==10)older=Ui.disclosure(log,"Trasferte precedenti",(order.size()-10)+" voci",false);LinearLayout target=count<10?log:older;if(count>0&&count!=10)Ui.rule(target,4);LinearLayout row=Ui.settingRow(this,R.drawable.i_route,t.route,t.date+" · "+CostLedger.km(t.km10)+" km · "+CostLedger.rate(t.rate10000)+" €/km",0,Ui.heading(this,money(t.total()),15),v->editTrip(i,t));Ui.plainRow(row);target.addView(row);count++;}
        if(n==0)log.addView(Ui.text(this,"Nessuna trasferta registrata.",13,Ui.MUTED),Ui.wide(this,6));right.addView(log,Ui.wide(this,8));
    }
    private LinearLayout form(){LinearLayout f=Ui.column(this);f.setPadding(Ui.dp(this,16),Ui.dp(this,8),Ui.dp(this,16),Ui.dp(this,12));return f;}
    private EditText field(LinearLayout f,String label,String val,int input){EditText e=new EditText(this);e.setInputType(input);e.setSingleLine(true);e.setText(val);f.addView(Ui.field(this,label,e,null),Ui.wide(this,8));return e;}
    private String text(EditText e){return e.getText().toString().trim();}
    private long scaled(EditText e,int decimals){return new java.math.BigDecimal(text(e).replace(',','.')).movePointRight(decimals).longValueExact();}
    private ScrollView scroll(LinearLayout f){ScrollView s=new ScrollView(this);s.addView(f);return s;}
    private static final int DECIMAL=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL;
    private void editCost(int index,CostLedger.Cost old){
        LinearLayout f=form();Spinner kind=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,CostLedger.LABELS);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);kind.setAdapter(a);if(old!=null)kind.setSelection(old.kind);f.addView(kind);
        EditText date=field(f,"Data (AAAA-MM-GG)",old==null?LocalDate.now().toString():old.date,InputType.TYPE_CLASS_TEXT);
        EditText amount=field(f,"Importo (€)",old==null?"":CostLedger.money(old.cents),DECIMAL);
        EditText note=field(f,"Descrizione (facoltativa)",old==null?"":old.note,InputType.TYPE_CLASS_TEXT);
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(old==null?"Registra spesa":"Modifica spesa").setView(scroll(f)).setNegativeButton("Annulla",null).setPositiveButton("Salva",null);
        if(old!=null)b.setNeutralButton("Elimina",(d,n)->confirmDelete(()->ProfessionalStore.cost(this,id,index,old,null)));
        AlertDialog d=b.create();d.show();d.getButton(-1).setOnClickListener(v->{try{CostLedger.Cost c=new CostLedger.Cost(text(date),kind.getSelectedItemPosition(),scaled(amount,2),text(note));if(!active()||!ProfessionalStore.cost(this,id,index,old,c))throw new IllegalArgumentException();year=LocalDate.parse(c.date).getYear();d.dismiss();build();}catch(Exception ex){error("Controlla data, importo e descrizione.");}});
    }
    private interface Delete{boolean run();}
    private void confirmDelete(Delete operation){new AlertDialog.Builder(this).setTitle("Eliminare la registrazione?").setNegativeButton("Annulla",null).setPositiveButton("Elimina",(d,n)->{if(active()&&operation.run())build();else error("Eliminazione non riuscita");}).show();}
    private void editTrip(int index,CostLedger.Trip old){
        LinearLayout f=form();double reference=TripOptions.cachedRate(this);String source=reference>0?TripOptions.source(this):"Tariffa inserita e verificata dall'utente";
        EditText date=field(f,"Data (AAAA-MM-GG)",old==null?LocalDate.now().toString():old.date,InputType.TYPE_CLASS_TEXT);
        EditText route=field(f,"Itinerario",old==null?suggestedRoute:old.route,InputType.TYPE_CLASS_TEXT);
        EditText reason=field(f,"Motivo / cliente (facoltativo)",old==null?"":old.reason,InputType.TYPE_CLASS_TEXT);
        EditText km=field(f,"Km effettivamente percorsi",old==null?(suggestedKm>0?Fuel.n1(suggestedKm):""):CostLedger.km(old.km10),DECIMAL);
        EditText rate=field(f,"Tariffa verificata (€/km)",old==null?(reference>0?TripOptions.format(reference):""):CostLedger.rate(old.rate10000),DECIMAL);
        EditText src=field(f,"Fonte / riferimento tariffa",old==null?source:old.source,InputType.TYPE_CLASS_TEXT);
        EditText extra=field(f,"Pedaggi e parcheggi da rimborsare (€)",old==null?"0,00":CostLedger.money(old.extras),DECIMAL);
        TextView total=Ui.heading(this,"",20);f.addView(total,Ui.wide(this,10));
        CheckBox verified=new CheckBox(this);verified.setText("Ho verificato km, tariffa e spese");verified.setTextColor(Ui.TEXT);f.addView(verified);
        Runnable calc=()->{try{long k=scaled(km,1),r=scaled(rate,4),x=scaled(extra,2);if(k<=0||k>100000||r<=0||r>200000||x<0||x>CostLedger.MAX_CENTS)throw new IllegalArgumentException();total.setText("Da richiedere: "+money((k*r+500)/1000+x));}catch(Exception ex){total.setText("Inserisci km e tariffa validi");}};
        android.text.TextWatcher watch=new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int b,int c){verified.setChecked(false);calc.run();}public void afterTextChanged(android.text.Editable e){}};
        for(EditText input:new EditText[]{km,rate,extra,date,route,src})input.addTextChangedListener(watch);calc.run();
        f.addView(Ui.text(this,"Se provieni dal planner, i km proposti sono stimati: sostituiscili con quelli effettivi. Le tabelle annuali sono un riferimento, verifica la tariffa applicabile e la sua data. Non sommare due volte il carburante.",12,Ui.MUTED),Ui.wide(this,8));
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(old==null?"Registra trasferta":"Modifica trasferta").setView(scroll(f)).setNegativeButton("Annulla",null).setPositiveButton("Salva",null);
        if(old!=null)b.setNeutralButton("Elimina",(d,n)->confirmDelete(()->ProfessionalStore.trip(this,id,index,old,null)));
        AlertDialog d=b.create();d.show();d.getButton(-1).setOnClickListener(v->{try{
            if(!verified.isChecked()){error("Conferma di aver verificato i valori.");return;}
            int k=Math.toIntExact(scaled(km,1)),r=Math.toIntExact(scaled(rate,4));long x=scaled(extra,2);
            CostLedger.Trip t=new CostLedger.Trip(text(date),text(route),text(reason),k,r,text(src),x);
            if(!active()||!ProfessionalStore.trip(this,id,index,old,t))throw new IllegalArgumentException();year=LocalDate.parse(t.date).getYear();suggestedKm=0;suggestedRoute="";d.dismiss();build();
        }catch(Exception ex){error("Controlla data, itinerario, tariffa, km e spese.");}});
    }
    private void export(boolean pdf){
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(pdf?"application/pdf":"text/csv");i.putExtra(Intent.EXTRA_TITLE,(tripMode?"Trasferte-":"Costi-auto-")+year+(pdf?".pdf":".csv"));
        try{startActivityForResult(i,pdf?EXPORT_PDF:EXPORT_CSV);}catch(Exception e){error("Nessuna destinazione file disponibile");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if((request!=EXPORT_CSV&&request!=EXPORT_PDF)||result!=RESULT_OK||data==null||data.getData()==null||!active())return;
        try(OutputStream out=getContentResolver().openOutputStream(data.getData())){if(out==null)throw new IOException();if(request==EXPORT_CSV)out.write(("\uFEFF"+csv()).getBytes(java.nio.charset.StandardCharsets.UTF_8));else pdf(out);error("Esportazione completata");}catch(Exception ex){error("Esportazione non riuscita");}
    }
    private String csv(){
        StringBuilder b=new StringBuilder();
        if(tripMode){
            b.append("Data;Veicolo;Itinerario;Motivo;Km effettivi;Tariffa EUR/km;Riferimento;Rimborso km EUR;Accessori EUR;Totale EUR\n");
            for(CostLedger.Trip t:trips())if(CostLedger.in(t.date,start(),end()))b.append(t.date).append(';').append(CostLedger.csvText(Garage.title(this,id))).append(';').append(CostLedger.csvText(t.route)).append(';').append(CostLedger.csvText(t.reason)).append(';').append(CostLedger.km(t.km10)).append(';').append(CostLedger.rate(t.rate10000)).append(';').append(CostLedger.csvText(t.source)).append(';').append(CostLedger.money(t.mileage())).append(';').append(CostLedger.money(t.extras)).append(';').append(CostLedger.money(t.total())).append('\n');
        }else{
            b.append("Data;Veicolo;Categoria;Descrizione;Importo EUR\n");String vehicle=CostLedger.csvText(Garage.title(this,id));
            for(History.Entry h:Prefs.history(this))if(h.time>0&&CostLedger.in(CostLedger.day(h.time).toString(),start(),end()))b.append(CostLedger.day(h.time)).append(';').append(vehicle).append(";Carburante;").append(CostLedger.csvText(h.station)).append(';').append(CostLedger.money(Math.round(h.euros*100))).append('\n');
            for(Maintenance.Entry m:Maintenance.entries(this,id))if(CostLedger.in(m.date,start(),end())&&m.cents>=0)b.append(m.date).append(';').append(vehicle).append(";Manutenzione;").append(CostLedger.csvText(Maintenance.LABELS[m.kind])).append(';').append(CostLedger.money(m.cents)).append('\n');
            for(CostLedger.Cost c:costs())if(CostLedger.in(c.date,start(),end()))b.append(c.date).append(';').append(vehicle).append(';').append(CostLedger.csvText(CostLedger.LABELS[c.kind])).append(';').append(CostLedger.csvText(c.note)).append(';').append(CostLedger.money(c.cents)).append('\n');
        }
        return b.toString();
    }
    private void pdf(OutputStream out)throws IOException{
        ArrayList<String> lines=new ArrayList<>();
        lines.add(tripMode?"NOTA TRASFERTE - RIEPILOGO":"RIEPILOGO SPESE AUTOMOBILE");lines.add(Garage.title(this,id));lines.add(start()+" - "+end());lines.add("");
        if(tripMode){long sum=0;for(CostLedger.Trip t:trips())if(CostLedger.in(t.date,start(),end())){sum+=t.total();lines.add(t.date+"  |  "+t.route);if(!t.reason.isEmpty())lines.add(t.reason);lines.add(CostLedger.km(t.km10)+" km x "+CostLedger.rate(t.rate10000)+" EUR/km = "+CostLedger.money(t.mileage())+" EUR");lines.add("Riferimento: "+t.source+" | Accessori: "+CostLedger.money(t.extras)+" EUR");lines.add("Totale: "+CostLedger.money(t.total())+" EUR");lines.add("");}lines.add("TOTALE DA RICHIEDERE: "+CostLedger.money(sum)+" EUR");lines.add("Stime da verificare. Non attesta un rimborso pagato o un diritto fiscale.");}
        else{CostLedger.Summary s=CostLedger.summarize(Prefs.history(this),Maintenance.entries(this,id),costs(),start(),end());String[] names=names();for(int i=0;i<names.length;i++)lines.add(names[i]+": "+CostLedger.money(s.cents[i])+" EUR");lines.add("TOTALE REGISTRATO: "+CostLedger.money(s.total())+" EUR");lines.add("Spese registrate; escluse svalutazione e voci senza importo/data.");}
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.BLACK);p.setTextSize(12);
        PdfDocument doc=new PdfDocument();
        try{PdfDocument.Page page=null;int y=0,num=0;for(String line:lines){String rest=line;do{if(page==null||y>790){if(page!=null)doc.finishPage(page);page=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,++num).create());y=40;page.getCanvas().drawText("Rifornimento  |  "+year+"  |  Pagina "+num,36,y,p);y+=30;}
                int take=rest.isEmpty()?0:p.breakText(rest,true,523,null);if(take<=0&&!rest.isEmpty())take=1;String segment=rest.substring(0,take);page.getCanvas().drawText(segment,36,y,p);y+=18;rest=rest.substring(take);
            }while(!rest.isEmpty());}if(page!=null)doc.finishPage(page);doc.writeTo(out);}finally{doc.close();}
    }
}
