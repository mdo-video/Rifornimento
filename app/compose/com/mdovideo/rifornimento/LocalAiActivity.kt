package com.mdovideo.rifornimento

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.*
import com.mdovideo.localai.LocalAi
import java.math.BigDecimal
import java.math.RoundingMode

class LocalAiActivity : ThemedActivity() {
    private lateinit var state: TextView
    private lateinit var output: TextView
    private lateinit var question: EditText
    private lateinit var ask: Button
    private lateinit var importButton: Button
    private lateinit var photoButton: Button
    private lateinit var removeButton: Button
    private var photo: Bitmap? = null
    private var busy = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Ui.SURFACE)
        val root = Ui.column(this); root.setPadding(Ui.dp(this,20),Ui.dp(this,24),Ui.dp(this,20),Ui.dp(this,24))
        scroll.addView(root); setContentView(scroll)
        val back = Ui.button(this,"Indietro",Ui.OUTLINED); back.setOnClickListener { finish() }; root.addView(back)
        root.addView(Ui.heading(this,"Visione avanzata",30),Ui.wide(this,16))
        root.addView(Ui.text(this,"Opzionale: Gemma 4 E2B per foto offline. Per le osservazioni OBD usa Gemma 3 condiviso in MDO AI dalla sezione Salute. Non è necessario scaricare un altro modello.",14,Ui.MUTED),Ui.wide(this,6))
        val model = Ui.card(this); root.addView(model,Ui.wide(this,12))
        state = Ui.text(this,"",15,Ui.TEXT);model.addView(state)
        val download = Ui.button(this,"Scarica Gemma 4 opzionale (circa 2,6 GB)",Ui.OUTLINED)
        download.setOnClickListener { android.app.AlertDialog.Builder(this).setTitle("Scaricare il modello Vision opzionale?").setMessage("Richiede circa 2,6 GB. Non serve per Salute, MDO AI, OCR o lettura manuale.").setNegativeButton("Annulla",null).setPositiveButton("Apri download") { _,_ -> startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(LocalAi.MODEL_URL))) }.show() }; model.addView(download,Ui.wide(this,8))
        importButton = Ui.button(this,"Importa file modello",Ui.OUTLINED); importButton.setOnClickListener { pick(1,"*/*") };model.addView(importButton,Ui.wide(this,8))
        removeButton = Ui.button(this,"Rimuovi modello",Ui.OUTLINED);removeButton.setOnClickListener { LocalAi.remove(this);refresh() };model.addView(removeButton,Ui.wide(this,8))
        val ai=Ui.card(this);root.addView(ai,Ui.wide(this,12))
        ai.addView(Ui.heading(this,"Vision e assistente",19))
        question=EditText(this).apply { hint="Es. Leggi il contachilometri o identifica il carburante";setTextColor(Ui.TEXT);setHintTextColor(Ui.MUTED);minLines=2 };ai.addView(question,Ui.wide(this,8))
        photoButton=Ui.button(this,"Allega foto",Ui.OUTLINED);photoButton.setOnClickListener { pick(2,"image/*") };ai.addView(photoButton,Ui.wide(this,8))
        val clear=Ui.button(this,"Rimuovi foto",Ui.OUTLINED);clear.setOnClickListener { if(!busy){photo?.recycle();photo=null;photoButton.text="Allega foto"} };ai.addView(clear,Ui.wide(this,6))
        ask=Ui.button(this,"Analizza",Ui.OUTLINED);ask.setOnClickListener { analyze() };ai.addView(ask,Ui.wide(this,8))
        output=Ui.text(this,"Le letture AI sono stime da verificare, non modificano i dati salvati.",14,Ui.TEXT);output.setTextIsSelectable(true);ai.addView(output,Ui.wide(this,10))
        val calc=Ui.card(this);root.addView(calc,Ui.wide(this,12))
        calc.addView(Ui.heading(this,"Calcolo viaggio esatto",19))
        fun field(label:String):EditText = EditText(this).apply { hint=label;inputType=8194;setTextColor(Ui.TEXT);setHintTextColor(Ui.MUTED);calc.addView(this,Ui.wide(this@LocalAiActivity,4)) }
        val km=field("Distanza totale (km)");val rate=field("Consumo (L/100 km o kg/100 km)");val price=field("Prezzo (€/L o €/kg)");val toll=field("Pedaggi (€)")
        val result=Ui.text(this,"",15,Ui.TEXT)
        val compute=Ui.button(this,"Calcola",Ui.OUTLINED);compute.setOnClickListener {
            try {
                fun value(f:EditText)=BigDecimal(f.text.toString().trim().replace(',','.'))
                val d=value(km);val r=value(rate);val p=value(price);val t=if(toll.text.isBlank()) BigDecimal.ZERO else value(toll)
                require(d.signum()>=0 && r.signum()>0 && p.signum()>0 && t.signum()>=0)
                val qty=d.multiply(r).divide(BigDecimal(100)); val cost=qty.multiply(p)
                fun fmt(n:BigDecimal)=n.setScale(2,RoundingMode.HALF_UP).toPlainString().replace('.',',')
                result.text="Carburante: "+fmt(qty)+" L/kg\nCosto carburante: "+fmt(cost)+" €\nTotale con pedaggi: "+fmt(cost.add(t))+" €"
            }catch(e:Exception){result.text="Inserisci valori numerici validi."}
        };calc.addView(compute,Ui.wide(this,8));calc.addView(result,Ui.wide(this,8));refresh()
    }
    private fun pick(code:Int,mime:String) { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE),code) }
    private fun refresh(){state.text=when { !LocalAi.supported(this)->"Dispositivo non compatibile (ARM64, circa 8 GB RAM)";busy->"Operazione in corso…";LocalAi.ready(this)->"Modello installato · Offline";else->"Modello non installato" };ask.isEnabled=!busy&&LocalAi.ready(this);importButton.isEnabled=!busy&&LocalAi.supported(this);removeButton.isEnabled=!busy&&LocalAi.ready(this);photoButton.isEnabled=!busy}
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);val uri=data?.data?:return;if(resultCode!=RESULT_OK||busy)return
        if(requestCode==1){busy=true;refresh();Thread{
            val message=try{LocalAi.importModel(this,uri){pct->runOnUiThread{if(!isDestroyed)state.text="Importazione $pct%"}};"Modello pronto"}catch(e:Exception){e.message?:"Importazione non riuscita"}
            runOnUiThread{if(!isDestroyed){busy=false;refresh();output.text=message}}
        }.start()}else if(requestCode==2){try{val opts=BitmapFactory.Options().apply{inJustDecodeBounds=true};contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opts)};require(opts.outWidth>0&&opts.outHeight>0);opts.inSampleSize=1;while(maxOf(opts.outWidth,opts.outHeight)/opts.inSampleSize>2200)opts.inSampleSize*=2;opts.inJustDecodeBounds=false;val next=contentResolver.openInputStream(uri)?.use{BitmapFactory.decodeStream(it,null,opts)}?:error("Foto non leggibile");photo?.recycle();photo=next;photoButton.text="Foto allegata · sostituisci"}catch(e:Exception){output.text=e.message}}
    }
    private fun analyze(){if(busy||!LocalAi.ready(this))return;val prompt=question.text.toString().ifBlank{"Descrivi i dati leggibili nella fotografia."};val image=photo;busy=true;refresh();output.text="Analisi locale in corso…";Thread{
        val answer=try{LocalAi.ask(this,"Rispondi in italiano. Non inventare dati mancanti, non diagnosticare guasti con certezza. Per valori numerici incerti chiedi conferma. Per costi e consumi usa il calcolatore esatto dell’app. "+prompt,image)}catch(e:Exception){e.message?:"Analisi non riuscita"}catch(e:LinkageError){"Motore AI non disponibile"}
        runOnUiThread{if(!isDestroyed){busy=false;refresh();output.text=answer}}
    }.start()}
}
