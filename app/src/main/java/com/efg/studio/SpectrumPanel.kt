package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*
@Composable fun SpectrumPanel(pre:FloatArray?,post:FloatArray?,label:String="Espectro real da pista · pré/pós cadeia FX"){
 val c=MaterialTheme.colorScheme
 Column(Modifier.fillMaxWidth().background(c.surfaceContainerLowest,RoundedCornerShape(8.dp)).border(1.dp,c.outline,RoundedCornerShape(8.dp)).padding(6.dp)){
  Text(label,fontSize=11.sp)
  Canvas(Modifier.fillMaxWidth().height(120.dp)){
   val w=size.width;val h=size.height
   fun x(hz:Double)=(ln(hz/20)/ln(1000.0)*w).toFloat()
   for(i in 0..3)drawLine(c.outline.copy(alpha=.4f),Offset(0f,h*i/3),Offset(w,h*i/3))
   for(hz in listOf(20,50,100,200,500,1000,2000,5000,10000,20000))drawLine(c.outline.copy(alpha=.3f),Offset(x(hz.toDouble()),0f),Offset(x(hz.toDouble()),h))
   fun trace(values:FloatArray?,tint:Color,filled:Boolean=false){if(values==null)return;val p=Path();var first=true
    for(i in 1 until values.size){val hz=i*48000.0/FxAnalysis.N;if(hz>20000)break;val y=h*(1-(values[i]+90f).coerceIn(0f,90f)/90f)
     if(first){p.moveTo(x(hz),y);first=false}else p.lineTo(x(hz),y)}
    if(filled&&!first){val area=Path();area.addPath(p);area.lineTo(w,h);area.lineTo(0f,h);area.close();drawPath(area,tint.copy(alpha=.18f))};drawPath(p,tint,style=Stroke(1.5.dp.toPx()))
   }
   trace(pre,Color(BrandThemes.SPECTRUM_INPUT));trace(post,c.primary,true)
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){listOf("20 Hz","100","1k","10k","20k").forEach{Text(it,fontSize=10.sp)}}
  Text(if(pre==null||post==null)"Aguardando sinal" else "Cinza: entrada · cor do tema: saída · −90 a 0 dBFS",fontSize=10.sp,color=c.onSurfaceVariant)
 }
}
