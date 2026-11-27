package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

@Composable fun FxGraph(slot:Inserts.Slot,spectrum:FloatArray?,editable:Boolean,onBell:(Float,Float)->Unit){
 val c=MaterialTheme.colorScheme;val accent=c.primary;val latest by rememberUpdatedState(onBell)
 val frequency=slot.kind in listOf(Inserts.Kind.EQ,Inserts.Kind.PARAMETRIC,Inserts.Kind.FILTER)
 val bell=slot.kind==Inserts.Kind.PARAMETRIC
 val drag=if(bell&&editable)Modifier.pointerInput(slot.id){detectDragGestures{change,_->
  change.consume();val x=(change.position.x/size.width).coerceIn(0f,1f);val y=(change.position.y/size.height).coerceIn(0f,1f)
  latest((20.0*1000.0.pow(x.toDouble())).toFloat(),18f-36f*y)
 }}else Modifier
 Column(Modifier.fillMaxWidth().background(c.background,RoundedCornerShape(8.dp)).padding(8.dp)){
  Text(when(slot.kind){Inserts.Kind.COMP->"Curva estática · entrada / saída";Inserts.Kind.DRIVE->"Curva de saturação";else->"Resposta do filtro · espectro pós-inserts"},fontSize=11.sp,color=c.onSurfaceVariant)
  Canvas(Modifier.fillMaxWidth().height(180.dp).then(drag)){
   val w=size.width;val h=size.height;val grid=c.outline.copy(alpha=.38f)
   fun xHz(hz:Double)=(ln(hz/20)/ln(1000.0)*w).toFloat()
   fun yDb(db:Double)=((18-db.coerceIn(-18.0,18.0))/36*h).toFloat()
   for(i in 0..6){val y=h*i/6;drawLine(grid,Offset(0f,y),Offset(w,y))}
   if(frequency){
    listOf(20,50,100,200,500,1000,2000,5000,10000,20000).forEach{val x=xHz(it.toDouble());drawLine(grid,Offset(x,0f),Offset(x,h))}
    if(spectrum!=null&&spectrum.isNotEmpty()){
     val p=Path().apply{moveTo(0f,h)}
     for(i in 1 until spectrum.size){val hz=i*48000.0/FxAnalysis.N;if(hz>20000)break;val x=xHz(hz);val y=h*(1-(spectrum[i]+90f).coerceIn(0f,90f)/90f);p.lineTo(x,y)}
     p.lineTo(w,h);p.close();drawPath(p,accent.copy(alpha=.24f))
    }
    val line=Path()
    for(i in 0..160){val x=w*i/160;val hz=20*1000.0.pow(i/160.0);val y=yDb(FxAnalysis.response(slot,hz));if(i==0)line.moveTo(x,y)else line.lineTo(x,y)}
    drawPath(line,accent,style=androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx()))
    if(bell){val center=Offset(xHz(slot.a.toDouble()),yDb(slot.b.toDouble()));drawCircle(accent,8.dp.toPx(),center);drawCircle(c.onPrimary,3.dp.toPx(),center)}
   }else if(slot.kind==Inserts.Kind.COMP){
    for(i in 0..6){val x=w*i/6;drawLine(grid,Offset(x,0f),Offset(x,h))}
    drawLine(c.onSurfaceVariant.copy(alpha=.5f),Offset(0f,h),Offset(w,0f))
    val p=Path();for(i in 0..100){val input=-60+60*i/100f
     val output=if(!slot.enabled)input else (if(input>slot.a)slot.a+(input-slot.a)/slot.b.coerceIn(1f,20f)else input)+slot.c
     val y=h*(1-(output+60).coerceIn(0f,60f)/60);val x=w*i/100
     if(i==0)p.moveTo(x,y)else p.lineTo(x,y)}
    drawPath(p,accent,style=androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx()))
   }else{
    drawLine(grid,Offset(0f,h),Offset(w,0f));val p=Path()
    val amount=1+slot.a.coerceIn(0f,1f)*4
    for(i in 0..100){val x=i/50.0-1;val y=if(slot.enabled&&slot.a>0)tanh(x*amount)/tanh(amount.toDouble())else x
     val yy=(h*(1-y)/2).toFloat();val xx=w*i/100;if(i==0)p.moveTo(xx,yy)else p.lineTo(xx,yy)}
    drawPath(p,accent,style=androidx.compose.ui.graphics.drawscope.Stroke(2.5.dp.toPx()))
   }
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
   (if(frequency)listOf("20 Hz","100","1k","10k","20k")else if(slot.kind==Inserts.Kind.COMP)listOf("−60 dB","−30","0 dB")else listOf("−1","0","+1")).forEach{Text(it,fontSize=10.sp,color=c.onSurfaceVariant)}
  }
  if(frequency)Text(if(spectrum==null)"Espectro: aguardando áudio da pista" else "FFT real · 2048 amostras · pré-fader",fontSize=10.sp,color=c.onSurfaceVariant)
  if(bell)Text("Arraste o ponto para frequência e ganho. Q no controle abaixo.",fontSize=11.sp,color=accent)
 }
}
