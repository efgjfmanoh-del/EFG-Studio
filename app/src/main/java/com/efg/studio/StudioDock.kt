package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable private fun DockGlyph(kind:String,ink:Color,modifier:Modifier=Modifier){
 Canvas(modifier.size(22.dp)){
  val w=size.width;val h=size.height;val stroke=1.9.dp.toPx()
  fun line(x:Float,y:Float,a:Float,b:Float)=drawLine(ink,Offset(x*w,y*h),Offset(a*w,b*h),stroke,StrokeCap.Round)
  when(kind){
   "mix"->{for(i in 0..2){val x=.2f+i*.3f;val y=listOf(.36f,.68f,.45f)[i];line(x,.12f,x,.88f);drawRoundRect(ink,Offset((x-.11f)*w,(y-.08f)*h),Size(.22f*w,.16f*h),CornerRadius(2.dp.toPx()))}}
   "headphones"->{drawArc(ink,180f,180f,false,Offset(.12f*w,.12f*h),Size(.76f*w,.76f*h),style=Stroke(stroke));line(.12f,.5f,.12f,.78f);line(.88f,.5f,.88f,.78f);drawRoundRect(ink,Offset(.12f*w,.53f*h),Size(.24f*w,.35f*h),CornerRadius(3.dp.toPx()));drawRoundRect(ink,Offset(.64f*w,.53f*h),Size(.24f*w,.35f*h),CornerRadius(3.dp.toPx()))}
   "rewind"->{line(.13f,.16f,.13f,.84f);drawPath(Path().apply{moveTo(.28f*w,.5f*h);lineTo(.84f*w,.14f*h);lineTo(.84f*w,.86f*h);close()},ink)}
   "record"->drawCircle(ink,.33f*w,Offset(.5f*w,.5f*h))
   "stop"->drawRoundRect(ink,Offset(.22f*w,.22f*h),Size(.56f*w,.56f*h),CornerRadius(2.dp.toPx()))
   "play"->drawPath(Path().apply{moveTo(.26f*w,.12f*h);lineTo(.86f*w,.5f*h);lineTo(.26f*w,.88f*h);close()},ink)
   "pause"->{line(.32f,.18f,.32f,.82f);line(.68f,.18f,.68f,.82f)}
  }
 }
}
@Composable private fun DockKey(kind:String,label:String,enabled:Boolean,active:Boolean=false,modifier:Modifier=Modifier,onClick:()->Unit){
 val c=MaterialTheme.colorScheme
 val shape=RoundedCornerShape(if(kind=="record"||kind=="play")24.dp else 8.dp)
 val accent=when(kind){"record"->Color(0xFFB83A49);"play"->c.primary;else->c.primaryContainer}
 val fill=when{!enabled->c.surface;kind=="record"||kind=="play"||active->accent;else->c.surface}
 val ink=when{!enabled->c.onSurfaceVariant.copy(alpha=.5f);kind=="record"->Color.White;kind=="play"->c.onPrimary;active->c.onPrimaryContainer;else->c.primary}
 Column(modifier.heightIn(min=48.dp).clipDock(shape,fill,if(active)c.primary else Color.Transparent,enabled,label,onClick).padding(vertical=4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
  DockGlyph(kind,ink)
  if(kind=="record")Text(label,fontSize=10.sp,maxLines=1,color=ink,fontWeight=FontWeight.Bold)
 }
}
private fun Modifier.clipDock(shape:RoundedCornerShape,fill:Color,border:Color,enabled:Boolean,label:String,onClick:()->Unit)=this.background(fill,shape).border(1.dp,border,shape).clickable(enabled=enabled,role=Role.Button,onClick=onClick).semantics{contentDescription=label}

@Composable fun StudioTransportDock(mixActive:Boolean,canRewind:Boolean,canRecord:Boolean,canStop:Boolean,canPlay:Boolean,canPause:Boolean,recording:Boolean,onMix:()->Unit,onRewind:()->Unit,onRecord:()->Unit,onStop:()->Unit,onPlay:()->Unit,onPause:()->Unit){
 val c=MaterialTheme.colorScheme
 Row(Modifier.fillMaxWidth().padding(top=3.dp,bottom=4.dp).background(c.surface,RoundedCornerShape(14.dp)).border(1.dp,c.outline,RoundedCornerShape(14.dp)).padding(4.dp),horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically){
  DockKey("mix","Mix",true,mixActive,Modifier.weight(1f),onMix)
  DockKey("rewind","Início",canRewind,false,Modifier.weight(1f),onRewind)
  DockKey("record",if(recording)"REC ●" else "REC",canRecord,recording,Modifier.weight(1.14f),onRecord)
  DockKey("stop","Stop",canStop,false,Modifier.weight(1f),onStop)
  DockKey("play","Play",canPlay,false,Modifier.weight(1.08f),onPlay)
  DockKey("pause","Pause",canPause,false,Modifier.weight(1f),onPause)
 }
}
@Composable fun StudioMonitorDock(requested:Boolean,active:Boolean,dry:Boolean,canToggle:Boolean,canMode:Boolean,showMeters:Boolean,showInput:Boolean,outputLevel:Float,inputLevel:Float,xruns:Int,onToggle:()->Unit,onDry:(Boolean)->Unit,peaks:PeakMeter.Frame=PeakMeter.Frame()){
 val c=MaterialTheme.colorScheme
 val shape=RoundedCornerShape(12.dp)
 var modeOpen by remember{mutableStateOf(false)}
 LaunchedEffect(canMode){if(!canMode)modeOpen=false}
 Column(Modifier.fillMaxWidth().background(c.surface,shape).border(1.dp,c.outline,shape).padding(horizontal=6.dp,vertical=3.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
  Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
   Row(Modifier.weight(1f).heightIn(min=44.dp).clickable(enabled=canToggle,role=Role.Switch,onClick=onToggle).semantics{contentDescription="Monitoramento";stateDescription=if(active)"Ativo" else if(requested)"Aguardando fones" else "Desligado"},verticalAlignment=Alignment.CenterVertically){
    DockGlyph("headphones",if(active)c.primary else c.onSurfaceVariant)
    Spacer(Modifier.width(5.dp))
    Column{Text(if(active)"Monitor ON" else if(requested)"Aguardando fones" else "Monitor OFF",fontSize=11.sp,maxLines=1,color=if(active)c.primary else c.onSurface,fontWeight=FontWeight.Medium);Text("Fones / USB",fontSize=9.sp,color=c.onSurfaceVariant)}
   }
   Box{
    Box(Modifier.heightIn(min=44.dp).clickable(enabled=canMode,onClick={modeOpen=true}).semantics{contentDescription="Modo de monitoramento"}.padding(horizontal=6.dp),contentAlignment=Alignment.Center){
     Text(if(dry)"Limpo ▾" else "FX ▾",fontSize=11.sp,color=c.primary)
    }
    DropdownMenu(modeOpen&&canMode,{modeOpen=false}){
     DropdownMenuItem(text={Text(if(dry)"✓ Limpo · −12 dB" else "Limpo · −12 dB")},onClick={modeOpen=false;onDry(true)})
     DropdownMenuItem(text={Text(if(!dry)"✓ FX · pista / Mix / Master" else "FX · pista / Mix / Master")},onClick={modeOpen=false;onDry(false)})
    }
   }
   Column(horizontalAlignment=Alignment.End){Text("48 kHz",fontSize=10.sp,color=c.onSurfaceVariant);Text("16 bit",fontSize=9.sp,color=c.onSurfaceVariant)}
  }
  Row(Modifier.fillMaxWidth().height(27.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
   HorizontalPeakReadout("MIC IN",peaks.input,showMeters&&showInput,Modifier.weight(1f),false)
   Column(horizontalAlignment=Alignment.End){Text(if(xruns<0)"XRuns —" else "XRuns "+xruns,fontSize=9.sp,color=if(xruns>0)c.error else c.onSurfaceVariant)
    if(peaks.output?.alarm==true)Text("OUT CLIP",fontSize=9.sp,color=c.error)else Text("dBFS",fontSize=9.sp,color=c.onSurfaceVariant)}
  }
 }
}

/** Independent, always visible stereo master display above the transport. */
@Composable fun StudioMasterDock(reading:PeakMeter.Reading?,live:Boolean,outputClip:Boolean){
 val c=MaterialTheme.colorScheme;val clip=reading?.alarm==true;val held=reading?.held?:0f
 val value=if(reading==null)"—" else PeakMeter.label(if(live)reading.peak else held)
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp).background(c.surface,RoundedCornerShape(12.dp)).border(1.dp,c.outline,RoundedCornerShape(12.dp)).padding(horizontal=7.dp,vertical=5.dp).semantics{contentDescription="Master estéreo dBFS";stateDescription=value+"; pico "+PeakMeter.label(held)+(if(clip||outputClip)"; clipping"else "")},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
  DockGlyph("mix",c.primary,Modifier.size(18.dp))
  Text("Master",fontWeight=FontWeight.Bold,fontSize=12.sp,color=c.onSurface)
  Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
   for(i in 0..1){Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
    Text(if(i==0)"L"else "R",fontSize=9.sp,color=c.onSurfaceVariant)
    SegmentedPeakBar(if(live)(if(i==0)reading?.left else reading?.right)?:0f else 0f,held,Modifier.weight(1f).height(7.dp),segments=30,alerted=clip)
   }}
  }
  Column(Modifier.width(65.dp),horizontalAlignment=Alignment.End){
   Text(if(clip)"CLIP "+value else value+" dBFS",fontSize=10.sp,fontWeight=FontWeight.Bold,color=if(clip)c.error else c.onSurface,maxLines=1)
   Text(if(outputClip)"OUT CLIP"else "PK "+(reading?.let{PeakMeter.label(it.held)}?:"—"),fontSize=8.sp,color=if(outputClip||clip)c.error else c.onSurfaceVariant,maxLines=1)
  }
 }
}
