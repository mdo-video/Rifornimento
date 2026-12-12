package com.mdovideo.rifornimento

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mdovideo.rifornimento.fluid.FluidEngine

/** Experimental opt-in screen: reads the existing model, never creates a second database. */
class FluidPreviewActivity : ComponentActivity() {
    private var revision by mutableIntStateOf(0)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val current = revision
            val data = remember(current) { snapshot() }
            val dark = Appearance.isLight(this).not()
            Ui.init(this)
            val colors = if(dark) darkColorScheme(
                primary=Color(Ui.ACCENT),onPrimary=Color(Ui.ON_ACCENT),
                primaryContainer=Color(Ui.PRIMARY_CONTAINER),onPrimaryContainer=Color(Ui.ON_PRIMARY_CONTAINER),
                background=Color(Ui.SURFACE),surface=Color(Ui.CONTAINER),
                surfaceContainer=Color(Ui.CONTAINER),onSurface=Color(Ui.TEXT),onBackground=Color(Ui.TEXT),
                onSurfaceVariant=Color(Ui.MUTED),outlineVariant=Color(Ui.OUTLINE_VARIANT)
            ) else lightColorScheme(
                primary=Color(Ui.ACCENT),onPrimary=Color(Ui.ON_ACCENT),
                primaryContainer=Color(Ui.PRIMARY_CONTAINER),onPrimaryContainer=Color(Ui.ON_PRIMARY_CONTAINER),
                background=Color(Ui.SURFACE),surface=Color(Ui.CONTAINER),
                surfaceContainer=Color(Ui.CONTAINER),onSurface=Color(Ui.TEXT),onBackground=Color(Ui.TEXT),
                onSurfaceVariant=Color(Ui.MUTED),outlineVariant=Color(Ui.OUTLINE_VARIANT)
            )
            MaterialTheme(colorScheme=colors,shapes=Shapes(
                extraSmall=RoundedCornerShape(8.dp),small=RoundedCornerShape(12.dp),
                medium=RoundedCornerShape(16.dp),large=RoundedCornerShape(20.dp),
                extraLarge=RoundedCornerShape(28.dp))) {
                PreviewHome(data)
            }
        }
    }

    override fun onResume() { super.onResume(); revision++ }

    private data class Tank(val label:String,val level:Int,val range:Int)
    private data class Snapshot(val vehicle:String,val fuel:String,val range:String,val tanks:List<Tank>,val expense:String,val demo:Boolean=false)
    private fun snapshot(): Snapshot {
        if(!Prefs.setupDone(this))return Snapshot("Fiat Panda · esempio","Benzina","320 km",listOf(Tank("Benzina",62,320)),"86,50 €",true)
        val fuels=Prefs.supportedFuels(this)
        val range=if(fuels.size>1) Prefs.combinedRange(this) else Prefs.rangeKm(this)
        val display=if(range<0) "— km" else (if(fuels.size>1&&!Prefs.completeRange(this)) "≥ " else "")+range+" km"
        return Snapshot(Ui.shortVehicle(Prefs.carModel(this)).ifBlank { "Seleziona automobile" },
            Prefs.factoryFuelLabel(this),display,fuels.map { Tank(Fuel.NAMES[it],Prefs.fillLevelFor(this,it),Prefs.rangeFor(this,it)) },
            Fuel.e2(History.month(Prefs.history(this),System.currentTimeMillis(),0))+" €")
    }
    private fun open(target: Class<*>) { startActivity(Intent(this,target)) }

    @Composable
    private fun PreviewHome(data:Snapshot) {
        val cs=MaterialTheme.colorScheme
        Scaffold(containerColor=cs.background,bottomBar={
            FluidEngine.Panel(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp,7.dp),radius=26.dp) {
                Row(Modifier.fillMaxWidth().padding(4.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    listOf("Home","Storico","Viaggi","Altro").forEachIndexed { index,label ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable {
                            when(index){0->Unit;1->open(HistoryActivity::class.java);2->open(TripActivity::class.java);else->open(SettingsActivity::class.java)}
                        }.heightIn(min=56.dp).padding(5.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            Icon(listOf(Icons.Default.Home,Icons.Default.DateRange,Icons.Default.Place,Icons.Default.Settings)[index],null,tint=if(index==0)cs.primary else cs.onSurfaceVariant)
                            Text(label,style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }) { pad ->
            Box(Modifier.fillMaxSize().padding(pad),contentAlignment=Alignment.TopCenter) {
                Column(Modifier.widthIn(max=640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp,16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text("Rifornimento",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                    Text(if(data.demo) "Anteprima Fluid · dati di esempio" else "Anteprima Fluid · dati separati",style=MaterialTheme.typography.bodySmall,color=cs.onSurfaceVariant)
                    FluidEngine.Panel(Modifier.fillMaxWidth().clickable { open(GarageActivity::class.java) },radius=18.dp) {
                        Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(data.vehicle,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                                Text(data.fuel,color=cs.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)
                            }
                            Text("›",style=MaterialTheme.typography.headlineSmall)
                        }
                    }
                    FluidEngine.Panel(Modifier.fillMaxWidth(),radius=24.dp,hero=true) {
                        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                            val tank=data.tanks.singleOrNull()
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                                if(tank!=null) {
                                    FluidEngine.Ring((tank.level/100f).coerceIn(0f,1f),Modifier.size(112.dp)) {
                                        Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                            Text(if(tank.level<0)"—" else "${tank.level}%",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                                            Text("Serbatoio",style=MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("Autonomia stimata",color=cs.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
                                    Text(data.range,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                                }
                            }
                            if(tank==null) data.tanks.forEach {
                                Row(Modifier.fillMaxWidth()) { Text(it.label,Modifier.weight(1f)); Text(if(it.level<0)"—" else "${it.level}%") }
                                if(it.level>=0) FluidEngine.Meter(it.level/100f,Modifier.fillMaxWidth())
                            }
                        }
                    }
                    Text("Accesso rapido",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        FluidEngine.ActionTile("Viaggi",Modifier.weight(1f),{open(TripActivity::class.java)}) { Icon(Icons.Default.Place,null) }
                        FluidEngine.ActionTile("Storico",Modifier.weight(1f),{open(HistoryActivity::class.java)}) { Icon(Icons.Default.DateRange,null) }
                        FluidEngine.ActionTile("Garage",Modifier.weight(1f),{open(GarageActivity::class.java)}) { Icon(Icons.Default.Settings,null) }
                    }
                    FluidEngine.Panel(Modifier.fillMaxWidth().clickable{open(HistoryActivity::class.java)},radius=18.dp) {
                        Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text("Spesa questo mese",Modifier.weight(1f))
                            Text(data.expense,fontWeight=FontWeight.Bold)
                        }
                    }
                    Button(onClick={
                        startActivity(Intent(this@FluidPreviewActivity,MainActivity::class.java).putExtra("widget_action","refuel"))
                    },modifier=Modifier.fillMaxWidth()) { Icon(Icons.Default.Add,null); Spacer(Modifier.width(6.dp)); Text("Registra rifornimento") }
                    OutlinedButton(onClick={open(MainActivity::class.java)},modifier=Modifier.fillMaxWidth()) { Text(if(data.demo) "Configura auto di prova" else "Apri Home classica e distributori") }
                }
            }
        }
    }
}
