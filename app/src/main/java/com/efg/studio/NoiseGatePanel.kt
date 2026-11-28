package com.efg.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

object GatePresets {
 data class Preset(val name:String,val threshold:Float,val range:Float,val hold:Float,val attack:Float,val release:Float,val hysteresis:Float)
 val all=listOf(Preset("Voz suave",-48f,18f,90f,2f,180f,5f),Preset("Vocal rap",-42f,30f,65f,1f,140f,4f),Preset("Gate firme",-36f,55f,50f,1f,110f,3f))
 fun apply(s:Inserts.Slot,p:Preset)=s.copy(a=p.threshold,b=p.range,c=p.hold,attack=p.attack,release=p.release,extra=p.hysteresis,mix=1f)
}
@Composable fun NoiseGatePanel(s:Inserts.Slot,enabled:Boolean,gr:Float?,pre:SignalMeter.Level?,post:SignalMeter.Level?,change:((Inserts.Slot)->Inserts.Slot)->Unit){
 val c=MaterialTheme.colorScheme;val on=enabled&&s.enabled
 val input=pre?.let{max(it.peakL,it.peakR)}
 val output=post?.let{max(it.peakL,it.peakR)}
 fun fmt(x:Float?)=x?.let{String.format(java.util.Locale.ROOT,"%.1f dB",it)}?:"—"
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){Text("EFG Noise Gate",fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));HelpDot("Noise Gate","Atenua o sinal abaixo do limiar; não remove ruído que coincide com a voz. Use Range moderado e Hold/Release para preservar finais de palavras.")}
  Text("Presets iniciais · ajuste o Threshold ao ruído real",fontSize=11.sp,color=c.onSurfaceVariant)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){GatePresets.all.forEach{p->OutlinedButton(onClick={change{GatePresets.apply(it,p)}},enabled=on,modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=2.dp)){Text(p.name,fontSize=10.sp)}}}
  Column(Modifier.fillMaxWidth().background(c.surfaceContainerLowest,RoundedCornerShape(8.dp)).padding(8.dp)){
   Text("Curva estática do gate · sem envelope temporal",fontSize=10.sp,color=c.onSurfaceVariant)
   Canvas(Modifier.fillMaxWidth().height(140.dp)){
    fun x(db:Float)=size.width*(db.coerceIn(-90f,0f)+90f)/90f
    fun y(db:Float)=size.height*(1f-(db.coerceIn(-90f,0f)+90f)/90f)
    for(i in 0..6){val p=i*size.width/6;val q=i*size.height/6;drawLine(c.outline.copy(alpha=.35f),Offset(p,0f),Offset(p,size.height));drawLine(c.outline.copy(alpha=.35f),Offset(0f,q),Offset(size.width,q))}
    drawLine(Color(0xFF90999F),Offset(0f,size.height),Offset(size.width,0f))
    val threshold=s.a.coerceIn(-80f,-10f);val close=threshold-s.extra.coerceIn(0f,12f)
    val atten=20f*log10((1-s.mix.coerceIn(0f,1f)+s.mix.coerceIn(0f,1f)*FxSuite.db(-s.b.coerceIn(0f,80f))).coerceAtLeast(.000001f))
    val p=Path();p.moveTo(x(-90f),y(-90f+atten));p.lineTo(x(threshold),y(threshold+atten));p.lineTo(x(threshold),y(threshold));p.lineTo(x(0f),y(0f));drawPath(p,c.primary,style=Stroke(2.dp.toPx()))
    drawLine(c.primary.copy(alpha=.5f),Offset(x(close),0f),Offset(x(close),size.height),1.dp.toPx())
    if(input!=null&&output!=null)drawCircle(c.primary,4.dp.toPx(),Offset(x(input),y(output)))
   }
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("−90 dB",fontSize=10.sp);Text("Entrada → 0 dBFS",fontSize=10.sp)}
   Text("Entrada: "+fmt(input)+"  ·  Saída: "+fmt(output),fontSize=11.sp)
   Text("Abre: "+fmt(s.a)+"  ·  Fecha: "+fmt(s.a-s.extra),fontSize=11.sp,color=c.onSurfaceVariant)
  }
  GainReductionMeter(gr)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
   FxKnob("Threshold",s.a,-80f..-10f,"dB",on){v->change{it.copy(a=v)}}
   FxKnob("Range",s.b,0f..80f,"dB",on){v->change{it.copy(b=v)}}
   FxKnob("Hysteresis",s.extra,0f..12f,"dB",on){v->change{it.copy(extra=v)}}
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
   FxKnob("Attack",s.attack,.1f..100f,"ms",on){v->change{it.copy(attack=v)}}
   FxKnob("Hold",s.c,0f..300f,"ms",on){v->change{it.copy(c=v)}}
   FxKnob("Release",s.release,10f..1000f,"ms",on){v->change{it.copy(release=v)}}
  }
  FxKnob("Mix",s.mix*100f,0f..100f,"%",on){v->change{it.copy(mix=v/100f)}}
  Text("Cinza: sinal sem gate · cor do tema: curva processada. Ponto ao vivo disponível ao selecionar Analisar neste FX.",fontSize=10.sp,color=c.onSurfaceVariant)
 }
}
