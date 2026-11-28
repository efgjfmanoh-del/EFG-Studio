package com.efg.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants

@Composable fun MixerMark(){
 val tint=MaterialTheme.colorScheme.primary
 Canvas(Modifier.size(18.dp)){
  for(i in 0..2){
   val y=size.height*(i+1)/4
   drawLine(tint,Offset(1f,y),Offset(size.width-1,y),2.dp.toPx(),StrokeCap.Round)
   drawCircle(tint,2.7.dp.toPx(),Offset(size.width*(if(i==1).7f else .35f),y))
  }
 }
}

@Composable private fun MixLetter(letter:String,label:String,active:Boolean,enabled:Boolean,color:Color,action:()->Unit){
 val c=MaterialTheme.colorScheme
 Box(Modifier.size(40.dp).semantics{contentDescription=label;stateDescription=if(active)"Ativo" else "Desligado";role=Role.Switch}
  .clickable(enabled=enabled,onClick=action).padding(4.dp)
  .background(if(active)color else c.background.copy(alpha=.72f),RoundedCornerShape(6.dp)),contentAlignment=Alignment.Center){
  Text(letter,fontSize=13.sp,fontWeight=FontWeight.Bold,color=if(active)Color.Black else c.onSurface)
 }
}

@Composable private fun PanKnob(value:Float,enabled:Boolean,color:Color,onChange:(Float)->Unit){
 val c=MaterialTheme.colorScheme
 val current by rememberUpdatedState(value);val callback by rememberUpdatedState(onChange)
 val pan=value.coerceIn(-1f,1f)
 val view=LocalView.current;val haptics by rememberUpdatedState(LocalKnobHaptics.current)
 val label=if(abs(pan)<.01f)"C" else (if(pan<0)"L " else "R ")+(abs(pan)*100).roundToInt()
 Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.width(76.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Text("L",fontSize=10.sp,color=c.onSurfaceVariant)
   Canvas(Modifier.size(48.dp).semantics{
    contentDescription="Panorâmica esquerda direita";stateDescription=label
    progressBarRangeInfo=ProgressBarRangeInfo(pan,-1f..1f)
    if(enabled)setProgress{callback(it.coerceIn(-1f,1f));true}
   }.pointerInput(enabled){
    if(enabled){var acc=0f;var tick=0;detectDragGestures(onDragStart={acc=current;tick=AnalogKnobMath.detent((acc+1)/2)}){p,d->
     p.consume();acc=(acc+(d.x-d.y)/size.width.coerceAtLeast(1)).coerceIn(-1f,1f);val next=AnalogKnobMath.detent((acc+1)/2);if(next!=tick){if(haptics)view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);tick=next};callback(if(abs(acc)<.025f)0f else acc)
    }}
   }){
    drawAnalogKnob((pan+1f)/2f,color,enabled,centered=true)
   }
   Text("R",fontSize=10.sp,color=c.onSurfaceVariant)
  }
  Text(label,fontSize=10.sp,color=c.onSurface,modifier=Modifier.clickable(enabled=enabled){callback(0f)}.padding(horizontal=8.dp,vertical=2.dp))
 }
}

@Composable fun MixerStrip(index:Int,name:String,color:Color,gain:Float,pan:Float,muted:Boolean,solo:Boolean,selected:Boolean,enabled:Boolean,fxCount:Int,route:Int,channels:List<MixRack.Channel>,onRoute:(Int)->Unit,onChannelFx:()->Unit,onSelect:()->Unit,onGain:(Float)->Unit,onPan:(Float)->Unit,onMute:()->Unit,onSolo:()->Unit,onFx:()->Unit,position:Float,maxPosition:Float,positionEnabled:Boolean,onPosition:(Float)->Unit){
 val c=MaterialTheme.colorScheme
 var more by remember{mutableStateOf(false)}
 var routeOpen by remember{mutableStateOf(false)}
 val db=if(gain<=.0001f)"−∞ dB" else String.format(java.util.Locale.ROOT,"%.1f dB",20*log10(gain))
 Row(Modifier.fillMaxWidth().background(c.surface,RoundedCornerShape(7.dp)).border(1.dp,if(selected)c.primary else c.outline,RoundedCornerShape(7.dp)).heightIn(min=98.dp),verticalAlignment=Alignment.CenterVertically){
  Box(Modifier.width(4.dp).height(126.dp).background(color,RoundedCornerShape(3.dp)))
  Column(Modifier.weight(1f).padding(start=6.dp,end=2.dp,top=2.dp,bottom=4.dp)){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Row(Modifier.weight(1f).clickable(onClick=onSelect),verticalAlignment=Alignment.CenterVertically){
     Text(index.toString(),fontSize=11.sp,color=color,fontWeight=FontWeight.Bold);Spacer(Modifier.width(5.dp))
     Text(name,maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=12.sp,fontWeight=if(selected)FontWeight.Bold else FontWeight.Normal,color=if(selected)color else c.onSurface)
    }
    OutlinedButton(onClick=onFx,contentPadding=PaddingValues(horizontal=4.dp),modifier=Modifier.widthIn(min=42.dp),shape=RoundedCornerShape(6.dp)){Text(if(fxCount==0)"+FX" else "FX $fxCount",fontSize=11.sp)}
    MixLetter("M","Mute",muted,enabled,Color(0xFFFFC66D),onMute)
    MixLetter("S","Solo",solo,enabled,c.primary,onSolo)
    Box{
     TextButton(onClick={more=true},contentPadding=PaddingValues(0.dp),modifier=Modifier.width(36.dp)){Text("⋮",fontSize=20.sp)}
     DropdownMenu(more,{more=false}){
      DropdownMenuItem(text={Text("Selecionar pista")},onClick={onSelect();more=false})
      Text("Posição do clipe",modifier=Modifier.padding(horizontal=12.dp),fontSize=12.sp)
      Slider(position.coerceIn(0f,maxPosition),onPosition,valueRange=0f..maxPosition,enabled=positionEnabled,modifier=Modifier.width(200.dp).padding(horizontal=12.dp))
     }
    }
   }
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
    Column(Modifier.weight(1f).padding(end=8.dp)){
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Volume",fontSize=11.sp,color=c.onSurfaceVariant);Text(db,fontSize=11.sp,color=c.onSurface)}
     Slider(gain.coerceIn(0f,1f),onGain,enabled=enabled,colors=SliderDefaults.colors(thumbColor=c.primary,activeTrackColor=c.primary,inactiveTrackColor=c.outline.copy(alpha=.55f)),modifier=Modifier.fillMaxWidth().height(40.dp).semantics{contentDescription="Volume de $name"})
    }
    PanKnob(pan,enabled,c.primary,onPan)
   }
   Row(Modifier.fillMaxWidth().padding(end=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
    Text("Mix",fontSize=10.sp,color=c.onSurfaceVariant)
    Box{
     OutlinedButton(onClick={routeOpen=true},enabled=enabled,modifier=Modifier.width(76.dp).height(36.dp).semantics{contentDescription="Canal de mix da pista $name"},contentPadding=PaddingValues(horizontal=4.dp),shape=RoundedCornerShape(6.dp)){
      Text(if(route==0)"M ▾" else "%02d ▾".format(route),fontSize=12.sp,color=if(enabled)c.primary else c.onSurfaceVariant)
     }
     DropdownMenu(routeOpen,{routeOpen=false},modifier=Modifier.heightIn(max=320.dp).widthIn(min=210.dp),containerColor=c.surface,shape=RoundedCornerShape(12.dp),tonalElevation=0.dp,shadowElevation=6.dp){
      Text("Canal de saída",fontSize=12.sp,color=c.primary,fontWeight=FontWeight.Bold,modifier=Modifier.padding(12.dp))
      channels.forEachIndexed{i,ch->
       val tint=if(ch.color==0L)c.primary else Color(ch.color)
       DropdownMenuItem(modifier=Modifier.padding(horizontal=5.dp,vertical=1.dp).background(if(i==route)c.primaryContainer else c.surface,RoundedCornerShape(7.dp)),text={Text(ch.name,maxLines=1,overflow=TextOverflow.Ellipsis,color=c.onSurface)},leadingIcon={Box(Modifier.size(32.dp).background(tint.copy(alpha=.2f),RoundedCornerShape(6.dp)),contentAlignment=Alignment.Center){Text(if(i==0)"M" else "%02d".format(i),color=tint,fontSize=11.sp,fontWeight=FontWeight.Bold)}},trailingIcon={if(i==route)Text("✓",color=c.primary)},onClick={onRoute(i);routeOpen=false})
      }
     }
    }
    Text(channels.getOrNull(route)?.name.orEmpty(),fontSize=10.sp,color=c.onSurface,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
    TextButton(onClick=onChannelFx,modifier=Modifier.height(36.dp),contentPadding=PaddingValues(horizontal=6.dp)){Text("FX canal ›",fontSize=10.sp)}
   }
  }
 }
}
