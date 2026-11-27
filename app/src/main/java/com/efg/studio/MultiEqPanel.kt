package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*
import java.util.UUID

@Composable fun MultiEqPanel(slot:Inserts.Slot,pre:FloatArray?,post:FloatArray?,enabled:Boolean,change:(List<MultiEq.Band>)->Unit){
 val c=MaterialTheme.colorScheme;val colors=listOf(Color(0xFFB49DF8),Color(0xFF4FB0D8),Color(0xFF5ED0A5),Color(0xFFFFC66D),Color(0xFFF0819D))
 var selected by remember(slot.id){mutableStateOf(slot.bands.firstOrNull()?.id.orEmpty())}
 var typeMenu by remember{mutableStateOf(false)}
 val bands by rememberUpdatedState(slot.bands);val edit by rememberUpdatedState(change)
 val active=slot.bands.firstOrNull{it.id==selected}?:slot.bands.firstOrNull()
 fun alter(id:String,f:(MultiEq.Band)->MultiEq.Band){change(slot.bands.map{if(it.id==id)f(it)else it})}
 Column(Modifier.fillMaxWidth().background(c.surfaceContainerLowest,RoundedCornerShape(8.dp)).border(1.dp,c.outline,RoundedCornerShape(8.dp)).padding(6.dp)){
  Text("Resposta EQ · Pré/pós deste plugin",fontSize=11.sp)
  Canvas(Modifier.fillMaxWidth().height(224.dp).pointerInput(slot.id,enabled){
   detectTapGestures(onTap={p->val nearest=bands.minByOrNull{b->val x=(ln(b.hz/20.0)/ln(1000.0)*size.width).toFloat();val y=size.height*(18-if(MultiEq.gainType(b.type))b.gain else 0f)/36;hypot(p.x-x,p.y-y)};if(nearest!=null)selected=nearest.id},onDoubleTap={p->if(enabled&&bands.size<MultiEq.MAX_BANDS){val hz=(20*1000.0.pow((p.x/size.width).coerceIn(0f,1f).toDouble())).toFloat();val gain=18-36*(p.y/size.height).coerceIn(0f,1f);val b=MultiEq.Band(UUID.randomUUID().toString(),hz=hz,gain=gain);selected=b.id;edit(bands+b)}})
  }.pointerInput(slot.id,enabled){
   if(enabled){var dragged="";detectDragGestures(onDragStart={p->
    val nearest=bands.minByOrNull{b->val x=(ln(b.hz/20.0)/ln(1000.0)*size.width).toFloat();val y=size.height*(18-if(MultiEq.gainType(b.type))b.gain else 0f)/36;hypot(p.x-x,p.y-y)}
    dragged=nearest?.id.orEmpty();selected=dragged
   }){p,_->p.consume();if(dragged.isNotEmpty()){
    val hz=(20*1000.0.pow((p.position.x/size.width).coerceIn(0f,1f).toDouble())).toFloat();val gain=18-36*(p.position.y/size.height).coerceIn(0f,1f)
    edit(bands.map{if(it.id==dragged)it.copy(hz=hz,gain=if(MultiEq.gainType(it.type))gain else it.gain)else it})
   }}}
  }){
   val w=size.width;val h=size.height
   fun x(hz:Double)=(ln(hz/20)/ln(1000.0)*w).toFloat()
   fun y(db:Double)=((18-db.coerceIn(-18.0,18.0))/36*h).toFloat()
   for(i in 0..6)drawLine(c.outline.copy(alpha=.4f),Offset(0f,h*i/6),Offset(w,h*i/6))
   listOf(20,50,100,200,500,1000,2000,5000,10000,20000).forEach{drawLine(c.outline.copy(alpha=.3f),Offset(x(it.toDouble()),0f),Offset(x(it.toDouble()),h))}
   fun trace(s:FloatArray?,color:Color,filled:Boolean=false){if(s==null)return;val p=Path();var first=true
    for(i in 1 until s.size){val hz=i*48000.0/FxAnalysis.N;if(hz>20000)break;val yy=h*(1-(s[i]+90).coerceIn(0f,90f)/90);if(first){p.moveTo(x(hz),yy);first=false}else p.lineTo(x(hz),yy)}
    if(filled&&!first){val area=Path();area.addPath(p);area.lineTo(w,h);area.lineTo(0f,h);area.close();drawPath(area,color.copy(alpha=.18f))};drawPath(p,color,style=Stroke(1.dp.toPx()))
   }
   trace(pre,Color(BrandThemes.SPECTRUM_INPUT).copy(alpha=.8f));trace(post,c.primary.copy(alpha=.9f),true)
   val p=Path();for(i in 0..160){val hz=20*1000.0.pow(i/160.0);val yy=y(if(slot.enabled)MultiEq.response(slot.bands,hz)else 0.0);if(i==0)p.moveTo(0f,yy)else p.lineTo(w*i/160,yy)}
   drawPath(p,c.primary,style=Stroke(2.5.dp.toPx()))
   slot.bands.forEachIndexed{i,b->val at=Offset(x(b.hz.toDouble()),y(if(MultiEq.gainType(b.type))b.gain.toDouble()else 0.0));val col=colors[i%colors.size].copy(alpha=if(b.enabled)1f else .4f);drawCircle(col,if(b.id==active?.id)9.dp.toPx()else 6.dp.toPx(),at);if(b.id==active?.id)drawCircle(c.onPrimary,3.dp.toPx(),at)}
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){listOf("20 Hz","100","1k","10k","20k").forEach{Text(it,fontSize=10.sp)}}
  SpectrumLegend(pre!=null&&post!=null)
  Text("Curva ±18 dB · espectro −90 a 0 dBFS",fontSize=10.sp,color=c.onSurfaceVariant)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
   TextButton(onClick={val b=MultiEq.Band(UUID.randomUUID().toString());selected=b.id;change(slot.bands+b)},enabled=enabled&&slot.bands.size<MultiEq.MAX_BANDS){Text("+ Banda")}
   TextButton(onClick={if(active!=null){val n=slot.bands.filterNot{it.id==active.id};selected=n.firstOrNull()?.id.orEmpty();change(n)}},enabled=enabled&&active!=null){Text("Remover")}
   Text(slot.bands.size.toString()+"/24",fontSize=12.sp)
  }
  Text("Toque no nó para selecionar; dois toques criam banda.",fontSize=10.sp,color=c.onSurfaceVariant)
  if(active!=null){
   val i=slot.bands.indexOf(active)
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
    TextButton(onClick={selected=slot.bands[(i+slot.bands.size-1)%slot.bands.size].id}){Text("‹")}
    TextButton(onClick={typeMenu=true},enabled=enabled){Text((i+1).toString()+" · "+active.type.label+" ▾")}
    DropdownMenu(typeMenu,{typeMenu=false}){MultiEq.Type.values().forEach{t->DropdownMenuItem(text={Text(t.label)},onClick={alter(active.id){it.copy(type=t)};typeMenu=false})}}
    TextButton(onClick={selected=slot.bands[(i+1)%slot.bands.size].id}){Text("›")}
   }
   Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
    MultiEq.Type.values().forEach{t->FilterChip(selected=active.type==t,onClick={alter(active.id){it.copy(type=t)}},label={Text(t.label,fontSize=11.sp)},enabled=enabled)}
   }
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
    FxKnob("Freq",active.hz,20f..20000f,"Hz",enabled){v->alter(active.id){it.copy(hz=v)}}
    FxKnob("Gain",active.gain,-18f..18f,"dB",enabled&&active.type in listOf(MultiEq.Type.BELL,MultiEq.Type.LOW_SHELF,MultiEq.Type.HIGH_SHELF)){v->alter(active.id){it.copy(gain=v)}}
    FxKnob("Q",active.q,.1f..12f,"",enabled&&active.type !in listOf(MultiEq.Type.LOW_SHELF,MultiEq.Type.HIGH_SHELF)){v->alter(active.id){it.copy(q=v)}}
   }
   Row{Switch(active.enabled,{v->alter(active.id){it.copy(enabled=v)}},enabled=enabled);Text("Banda ativa")}
  }
 }
}
@Composable fun StereoSignalMeters(pre:SignalMeter.Level?,post:SignalMeter.Level?,scope:String="pista · pré/pós cadeia"){
 Column(Modifier.fillMaxWidth().padding(6.dp)){
  Text("Níveis · $scope · pré-fader",fontSize=12.sp)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
   listOf("Entrada" to pre,"Saída FX" to post).forEach{(title,m)->
    Column(Modifier.weight(1f)){
     Text(title,fontSize=12.sp)
     for((label,p,r) in listOf(Triple("L",m?.peakL,m?.rmsL),Triple("R",m?.peakR,m?.rmsR))){
      Text(if(p==null||r==null)"$label —" else String.format(java.util.Locale.ROOT,"%s %.1f / %.1f dBFS",label,p,r),fontSize=10.sp)
      LinearProgressIndicator(progress={((p?:-60f)+60).coerceIn(0f,60f)/60},modifier=Modifier.fillMaxWidth(),color=if((p?:-60f)>=0f)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
     }
    }
   }
  }
  Text("Peak / RMS · vermelho: ≥ 0 dBFS (risco de clip na conversão)",fontSize=10.sp)
 }
}
