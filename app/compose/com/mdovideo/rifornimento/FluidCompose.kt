package com.mdovideo.rifornimento

import android.content.Context
import android.view.View
import java.util.function.IntConsumer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mdovideo.fluid.FluidEngine

/** Compose islands inside the existing activities; all actions call the original Java handlers. */
object FluidCompose {
    @Composable private fun Theme(content: @Composable () -> Unit) {
        val cs = if(Ui.light) lightColorScheme(
            primary=Color(Ui.ACCENT),onPrimary=Color(Ui.ON_ACCENT),primaryContainer=Color(Ui.PRIMARY_CONTAINER),
            onPrimaryContainer=Color(Ui.ON_PRIMARY_CONTAINER),background=Color(Ui.SURFACE),surface=Color(Ui.CONTAINER),
            surfaceContainer=Color(Ui.CONTAINER),onSurface=Color(Ui.TEXT),onBackground=Color(Ui.TEXT),
            onSurfaceVariant=Color(Ui.MUTED),outlineVariant=Color(Ui.OUTLINE_VARIANT)
        ) else darkColorScheme(
            primary=Color(Ui.ACCENT),onPrimary=Color(Ui.ON_ACCENT),primaryContainer=Color(Ui.PRIMARY_CONTAINER),
            onPrimaryContainer=Color(Ui.ON_PRIMARY_CONTAINER),background=Color(Ui.SURFACE),surface=Color(Ui.CONTAINER),
            surfaceContainer=Color(Ui.CONTAINER),onSurface=Color(Ui.TEXT),onBackground=Color(Ui.TEXT),
            onSurfaceVariant=Color(Ui.MUTED),outlineVariant=Color(Ui.OUTLINE_VARIANT)
        )
        MaterialTheme(colorScheme=cs,shapes=Shapes(large=RoundedCornerShape(20.dp),extraLarge=RoundedCornerShape(28.dp))) {
            CompositionLocalProvider(LocalContentColor provides cs.onSurface) { content() }
        }
    }
    private fun view(context:Context, content:@Composable ()->Unit):View = ComposeView(context).apply {
        setContent { Theme { content() } }
    }
    @JvmStatic fun hero(context:Context, range:String, labels:Array<String>, levels:IntArray, ranges:IntArray,
                        photo:Runnable, edit:IntConsumer):View = view(context) {
        val cs=MaterialTheme.colorScheme
        FluidEngine.Panel(Modifier.fillMaxWidth(),radius=26.dp,hero=true) {
            Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                val car=Prefs.carModel(context)
                Text(if(car.isEmpty())"Autonomia stimata" else "Autonomia stimata · "+Ui.shortVehicle(car),
                    style=MaterialTheme.typography.bodySmall,color=cs.onSurfaceVariant)
                Text(range,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Medium,color=cs.onSurface)
                labels.forEachIndexed { index,label ->
                    val level=levels[index]
                    Column(Modifier.fillMaxWidth().clickable(role=Role.Button,onClickLabel="Modifica livello "+label){edit.accept(index)},verticalArrangement=Arrangement.spacedBy(5.dp)){
                        if(labels.size>1) Row(Modifier.fillMaxWidth()) {
                            Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=cs.onSurface)
                            Text(if(level<0)"—" else "$level%",style=MaterialTheme.typography.bodySmall,color=cs.onSurfaceVariant)
                        }
                        val tint=if(labels.size>1&&label.equals("Benzina",true)) Color(0xFFD8A653) else cs.primary
                        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)).background(cs.primary.copy(alpha=.20f))){
                            if(level>0)Box(Modifier.fillMaxWidth((level/100f).coerceIn(0f,1f)).fillMaxHeight().clip(RoundedCornerShape(8.dp))
                                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(tint.copy(alpha=.75f),tint))))
                        }
                        if(labels.size==1) Row(Modifier.fillMaxWidth()){
                            Text("Livello serbatoio",Modifier.weight(1f),style=MaterialTheme.typography.bodySmall,color=cs.onSurfaceVariant)
                            Text(if(level<0)"—" else "$level%",style=MaterialTheme.typography.bodySmall,color=cs.onSurfaceVariant)
                        }
                        if(level in 0..15)Text("Riserva",style=MaterialTheme.typography.labelSmall,color=Color(Ui.WARNING))
                    }
                }
                TextButton(onClick={photo.run()},modifier=Modifier.fillMaxWidth().heightIn(min=44.dp)) {
                    Text("Aggiorna livello · anche da foto",textAlign=TextAlign.Center,color=cs.primary)
                }
            }
        }
    }
    @JvmStatic fun actions(context:Context,trip:Runnable,garage:Runnable,history:Runnable):View = view(context) {
        val cs=MaterialTheme.colorScheme
        val garageTint=if(Ui.light)Color(0xFF305DA8) else Color(0xFF9AD4EC)
        val tripBase=if(Ui.light)cs.primary.copy(alpha=.12f) else Color(0xFF204D39)
        val garageBase=if(Ui.light)garageTint.copy(alpha=.12f) else Color(0xFF234655)
        val historyTint=if(Ui.light)Color(0xFF356D57) else Color(0xFF9AD9B9)
        val historyBase=if(Ui.light)historyTint.copy(alpha=.12f) else Color(0xFF24493E)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight().heightIn(min=132.dp).clip(RoundedCornerShape(24.dp))
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(tripBase,cs.surface)))
                .clickable(role=Role.Button){trip.run()}.padding(16.dp),verticalArrangement=Arrangement.SpaceBetween){
                Icon(painterResource(R.drawable.i_route),null,tint=cs.primary,modifier=Modifier.size(28.dp))
                Column{
                    Text("Viaggio",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Medium,color=cs.onSurface)
                    Text("Pianifica le soste",style=MaterialTheme.typography.bodySmall,color=cs.onSurfaceVariant)
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                CompactAction(Modifier.weight(1f).fillMaxWidth(),"Garage","Auto e serbatoi",R.drawable.i_car,garageTint,garageBase,garage)
                CompactAction(Modifier.weight(1f).fillMaxWidth(),"Cronologia","Viaggi e consumi",R.drawable.i_history,historyTint,historyBase,history)
            }
        }
    }
    @Composable private fun CompactAction(modifier:Modifier,title:String,subtitle:String,icon:Int,tint:Color,base:Color,action:Runnable){
        val cs=MaterialTheme.colorScheme
        Row(modifier.heightIn(min=64.dp).clip(RoundedCornerShape(20.dp))
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(base,cs.surface)))
            .clickable(role=Role.Button){action.run()}.padding(horizontal=12.dp,vertical=10.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Icon(painterResource(icon),null,tint=tint,modifier=Modifier.size(23.dp))
            Column(Modifier.weight(1f)){
                Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Medium,color=cs.onSurface)
                Text(subtitle,style=MaterialTheme.typography.bodySmall,color=cs.onSurfaceVariant)
            }
        }
    }
    @JvmStatic fun navigation(context:Context,tab:Int,change:IntConsumer):View = view(context) {
        val cs=MaterialTheme.colorScheme
        val icons=listOf(R.drawable.i_home,R.drawable.i_fuel,R.drawable.i_route,R.drawable.i_health,R.drawable.i_settings)
        FluidEngine.Panel(Modifier.fillMaxWidth(),radius=32.dp) {
            Row(Modifier.fillMaxWidth().padding(7.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                listOf("Home","Rifornimenti","Viaggi","Salute","Altro").forEachIndexed { index,label ->
                    val active=index==tab
                    val tint=if(active)cs.primary else cs.onSurfaceVariant
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(21.dp)).clickable(role=Role.Tab){change.accept(index)}
                        .semantics{selected=active}.heightIn(min=56.dp).padding(vertical=7.dp),horizontalAlignment=Alignment.CenterHorizontally,
                        verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        Box(Modifier.widthIn(max=64.dp).fillMaxWidth().height(28.dp).clip(RoundedCornerShape(16.dp))
                            .background(if(active)cs.primaryContainer else Color.Transparent),contentAlignment=Alignment.Center) {
                            Icon(painterResource(icons[index]),null,tint=tint,modifier=Modifier.size(23.dp))
                        }
                        Text(label,modifier=Modifier.fillMaxWidth(),style=MaterialTheme.typography.labelSmall,color=tint,fontWeight=if(active)FontWeight.SemiBold else FontWeight.Normal,textAlign=TextAlign.Center)
                    }
                }
            }
        }
    }
}
