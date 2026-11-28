package com.efg.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val safe=Color(0xFF27E86B)
private val warm=Color(0xFFFFDE3D)
private val hot=Color(0xFFFF7043)
private val alarm=Color(0xFFFF4058)
private fun ink(v:Float):Color=when{PeakMeter.db(v)>=-1f->hot;PeakMeter.db(v)>=-6f->warm;else->safe}
private fun peakLabel(r:PeakMeter.Reading?,live:Boolean)=if(r==null)"—" else PeakMeter.label(if(live)r.peak else r.held)
@Composable fun TrackPeakStrip(reading:PeakMeter.Reading?,live:Boolean,modifier:Modifier=Modifier,floatStage:Boolean=true,expanded:Boolean=false){
 val c=MaterialTheme.colorScheme
 val current=if(live)reading?.peak?:0f else 0f
 val held=reading?.held?:0f
 val alerted=reading?.alarm==true
 Column(modifier.padding(horizontal=2.dp,vertical=2.dp).semantics{contentDescription="Pico de amostra dBFS";stateDescription=peakLabel(reading,live)+"; máximo "+PeakMeter.label(held)+(if(alerted)if(floatStage)" acima de zero interno" else " clipping" else "")},horizontalAlignment=Alignment.CenterHorizontally){
  Text(if(alerted)if(floatStage)"OVER" else "CLIP" else "dBFS",fontSize=if(expanded)9.sp else 8.sp,lineHeight=if(expanded)11.sp else 10.sp,color=if(alerted)alarm else c.onSurfaceVariant,maxLines=1)
  Row(Modifier.weight(1f).fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   Canvas(Modifier.weight(1f).fillMaxHeight()){
    val gap=1.dp.toPx();val width=(size.width-gap)/2f
    if(width>0f)for(i in 0..1){
     val x=i*(width+gap);val v=if(!live)0f else if(i==0)reading?.left?:0f else reading?.right?:0f
     drawRect(Color(0xFF10171A),Offset(x,0f),Size(width,size.height))
     val h=size.height*PeakMeter.fraction(v)
     if(h>0f)drawRect(ink(v),Offset(x,size.height-h),Size(width,h))
     if(held>0f){val y=(size.height*(1f-PeakMeter.fraction(held))).coerceIn(0f,size.height);drawLine(if(alerted)alarm else Color.White,Offset(x,y),Offset(x+width,y),1.dp.toPx())}
    }
   }
   BoxWithConstraints(Modifier.width(if(expanded)18.dp else 15.dp).fillMaxHeight()){val usable=(maxHeight-(if(expanded)10.dp else 9.dp)).coerceAtLeast(0.dp);for(v in listOf(0,18,36,60))Text(if(v==0)"0" else "−"+v,modifier=Modifier.align(Alignment.TopEnd).offset(y=usable*(v/60f)),fontSize=if(expanded)8.sp else 7.sp,lineHeight=if(expanded)10.sp else 8.sp,color=c.onSurfaceVariant,maxLines=1)}
  }
  Text(peakLabel(reading,live),fontSize=if(expanded)10.sp else 9.sp,lineHeight=if(expanded)12.sp else 11.sp,fontWeight=FontWeight.Bold,color=if(alerted)alarm else if(live)ink(current)else c.onSurfaceVariant,maxLines=1)
  Text(if(reading==null)"PK —" else "PK "+PeakMeter.label(held),fontSize=if(expanded)8.sp else 6.5.sp,lineHeight=if(expanded)10.sp else 8.sp,color=if(alerted)alarm else c.onSurfaceVariant,maxLines=1)
 }
}
@Composable fun HorizontalPeakReadout(label:String,reading:PeakMeter.Reading?,live:Boolean,modifier:Modifier=Modifier,floatStage:Boolean=false){
 val c=MaterialTheme.colorScheme;val alerted=reading?.alarm==true;val v=if(live)reading?.peak?:0f else 0f
 Column(modifier.semantics{contentDescription=label+" dBFS";stateDescription=peakLabel(reading,live)+"; pico "+PeakMeter.label(reading?.held?:0f)}){
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,fontSize=9.sp,color=c.onSurfaceVariant,modifier=Modifier.weight(1f),maxLines=1);Text(if(alerted)if(floatStage)"OVER" else "CLIP" else peakLabel(reading,live),fontSize=10.sp,fontWeight=FontWeight.Bold,color=if(alerted)alarm else c.onSurface,maxLines=1)}
  Canvas(Modifier.fillMaxWidth().height(4.dp)){
   drawRect(Color(0xFF10171A));drawRect(ink(v),size=Size(size.width*PeakMeter.fraction(v),size.height))
   val held=reading?.held?:0f;if(held>0f){val x=size.width*PeakMeter.fraction(held);drawLine(if(alerted)alarm else Color.White,Offset(x,0f),Offset(x,size.height),1.dp.toPx())}
  }
  Text("PK "+(reading?.let{PeakMeter.label(it.held)}?:"—"),fontSize=8.sp,color=if(alerted)alarm else c.onSurfaceVariant,maxLines=1)
 }
}

/** Each lit segment represents a measured level on a -60..0 dBFS scale.
 * Inactive upper segments remain dark; red never lights merely as decoration. */
private fun segmentInk(i:Int,n:Int):Color {
 val db=-60f+60f*(i+1)/n
 return when{db>=-3f->alarm;db>=-12f->warm;else->safe}
}
@Composable fun SegmentedPeakBar(amplitude:Float,held:Float,modifier:Modifier=Modifier,vertical:Boolean=false,segments:Int=20,alerted:Boolean=false){
 Canvas(modifier){
  val lit=PeakMeter.segmentCount(amplitude,segments)
  val extent=if(vertical)size.height else size.width
  val step=extent/segments;val gap=minOf(1.2.dp.toPx(),step*.3f)
  for(i in 0 until segments){
   val offset=if(vertical)Offset(0f,size.height-(i+1)*step+gap/2)else Offset(i*step+gap/2,0f)
   val cell=if(vertical)Size(size.width,(step-gap).coerceAtLeast(0f))else Size((step-gap).coerceAtLeast(0f),size.height)
   drawRect(if(i<lit)segmentInk(i,segments)else Color(0xFF253943),offset,cell)
  }
  if(held>0f){
   val f=PeakMeter.fraction(held)
   if(vertical){val y=(size.height*(1-f)).coerceIn(0f,size.height);drawLine(if(alerted)alarm else Color.White,Offset(0f,y),Offset(size.width,y),1.dp.toPx())}
   else{val x=size.width*f;drawLine(if(alerted)alarm else Color.White,Offset(x,0f),Offset(x,size.height),1.dp.toPx())}
  }
 }
}
@Composable fun PlaylistPeakStrip(reading:PeakMeter.Reading?,live:Boolean,modifier:Modifier=Modifier){
 val c=MaterialTheme.colorScheme
 val current=if(live)reading?.peak?:0f else 0f
 val held=reading?.held?:0f;val over=reading?.alarm==true
 Column(modifier.padding(vertical=3.dp).semantics{contentDescription="Medidor de pico da pista em dBFS";stateDescription=peakLabel(reading,live)+"; máximo "+PeakMeter.label(held)+(if(over)"; excesso interno"else "")},horizontalAlignment=Alignment.CenterHorizontally){
  Text(if(over)"OVER" else "dBFS",fontSize=8.sp,lineHeight=9.sp,color=if(over)alarm else c.onSurfaceVariant,maxLines=1)
  SegmentedPeakBar(current,held,Modifier.weight(1f).width(14.dp),vertical=true,segments=16,alerted=over)
  Text(peakLabel(reading,live),fontSize=10.sp,lineHeight=11.sp,fontWeight=FontWeight.Bold,color=if(over)alarm else c.onSurface,maxLines=1)
  Text(if(reading==null)"PK —"else "PK "+PeakMeter.label(held),fontSize=7.sp,lineHeight=8.sp,color=if(over)alarm else c.onSurfaceVariant,maxLines=1)
 }
}
