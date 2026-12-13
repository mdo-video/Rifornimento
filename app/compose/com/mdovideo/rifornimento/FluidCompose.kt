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
        FluidEngine.Panel(Modifier.fillMaxWidth(),radius=24.dp,hero=true) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(12.dp)) {
                val circle=labels.size==1 && maxWidth>=230.dp && LocalDensity.current.fontScale<=1.2f
                val ringSize=(maxWidth*.37f).coerceIn(76.dp,144.dp)
                Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        if(circle) {
                            val size=ringSize
                            FluidEngine.Ring((levels[0]/100f).coerceIn(0f,1f),Modifier.size(size).clickable(role=Role.Button,onClickLabel="Modifica livello " + labels[0]) { edit.accept(0) }) {
                                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                    Icon(painterResource(R.drawable.i_fuel),null,tint=cs.primary,modifier=Modifier.size(20.dp))
                                    Text(if(levels[0]<0)"—" else "${levels[0]}%",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,color=cs.onSurface)
                                    Text(labels[0],style=MaterialTheme.typography.labelSmall,color=cs.onSurfaceVariant)
                                }
                            }
                            Box(Modifier.width(1.dp).height(size*.7f).background(cs.outlineVariant))
                        }
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            Text(if(labels.size>1)"Autonomia complessiva" else "Autonomia stimata",style=MaterialTheme.typography.labelMedium,color=cs.onSurfaceVariant)
                            Text(range,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold,color=cs.onSurface)
                            if(circle && levels[0]>=0) FluidEngine.Meter(levels[0]/100f,Modifier.fillMaxWidth())
                            if(circle && levels[0] in 0..15) Text("Riserva",color=Color(Ui.WARNING),style=MaterialTheme.typography.labelMedium)
                        }
                    }
                if(!circle) labels.forEachIndexed { index,label ->
                    FluidEngine.Panel(Modifier.fillMaxWidth().clickable(role=Role.Button,onClickLabel="Modifica livello " + label) { edit.accept(index) },radius=16.dp) {
                        Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            Row { Text(label,Modifier.weight(1f),fontWeight=FontWeight.Medium,color=cs.onSurface);Text(if(levels[index]<0)"—" else "${levels[index]}%",color=cs.onSurface) }
                            if(levels[index]>=0) FluidEngine.Meter(levels[index]/100f,Modifier.fillMaxWidth())
                            Text(if(ranges[index]<0)"Da configurare" else "≈ ${ranges[index]} km",style=MaterialTheme.typography.labelSmall,color=cs.onSurfaceVariant)
                            if(levels[index] in 0..15) Text("Riserva",color=Color(Ui.WARNING),style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                TextButton(onClick={photo.run()},modifier=Modifier.fillMaxWidth().heightIn(min=44.dp),contentPadding=PaddingValues(horizontal=8.dp,vertical=4.dp)) {
                    Text("Aggiorna livello · anche da foto",textAlign=TextAlign.Center,color=cs.primary)
                }
                }
            }
        }
    }
    @JvmStatic fun actions(context:Context,trip:Runnable,stats:Runnable,garage:Runnable):View = view(context) {
        val cs=MaterialTheme.colorScheme
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = if(maxWidth < 270.dp || LocalDensity.current.fontScale > 1.3f) 2 else 3
            val actions = listOf(Triple("Viaggio",R.drawable.i_route,trip),Triple("Statistiche",R.drawable.i_trend,stats),Triple("Garage",R.drawable.i_car,garage))
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                actions.chunked(columns).forEach { group ->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                        group.forEach { (name,icon,action) ->
                            FluidEngine.ActionTile(name,Modifier.weight(1f),{action.run()}) {
                                Icon(painterResource(icon),null,tint=cs.onSurfaceVariant,modifier=Modifier.size(22.dp))
                            }
                        }
                    }
                }
            }
        }
    }
    @JvmStatic fun navigation(context:Context,tab:Int,change:IntConsumer):View = view(context) {
        val cs=MaterialTheme.colorScheme
        val icons=listOf(R.drawable.i_home,R.drawable.i_fuel,R.drawable.i_route,R.drawable.i_settings)
        FluidEngine.Panel(Modifier.fillMaxWidth(),radius=26.dp) {
            Row(Modifier.fillMaxWidth().padding(5.dp),horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                listOf("Home","Rifornimenti","Viaggi","Altro").forEachIndexed { index,label ->
                    val active=index==tab
                    val tint=if(active)cs.primary else cs.onSurfaceVariant
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(21.dp)).clickable(role=Role.Tab){change.accept(index)}
                        .semantics{selected=active}.heightIn(min=56.dp).padding(vertical=7.dp),horizontalAlignment=Alignment.CenterHorizontally,
                        verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        Box(Modifier.widthIn(max=52.dp).fillMaxWidth().height(28.dp).clip(RoundedCornerShape(16.dp))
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
