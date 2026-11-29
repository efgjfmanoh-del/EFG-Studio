package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

@Composable private fun AnalogGr(value:Float?,amber:Boolean){
 val ink=if(amber)Color(0xFF382013)else Color(0xFFD7E2E8)
 val backing=if(amber)Color(0xFFEAB66D)else Color(0xFF10151A)
 Box(Modifier.fillMaxWidth().height(110.dp).background(backing,RoundedCornerShape(5.dp)).border(2.dp,Color(0xFF55565A),RoundedCornerShape(5.dp))){
  Canvas(Modifier.fillMaxSize()){
   val cx=size.width/2;val cy=size.height*.90f;val r=min(size.width*.44f,size.height*.72f)
   fun pt(db:Float,rad:Float):Offset{val ang=(-150f+(30-db.coerceIn(0f,30f))*4)*PI.toFloat()/180;return Offset(cx+cos(ang)*rad,cy+sin(ang)*rad)}
   for(n in 0..30){drawLine(if(n<3)Color(0xFFDD4538)else ink,pt(n.toFloat(),r),pt(n.toFloat(),r-if(n%5==0)11.dp.toPx()else 5.dp.toPx()),1.dp.toPx())}
   drawLine(ink,Offset(cx,cy),pt(value?:0f,r*.94f),2.dp.toPx());drawCircle(ink,4.dp.toPx(),Offset(cx,cy))
  }
  Row(Modifier.fillMaxWidth().padding(7.dp),horizontalArrangement=Arrangement.SpaceBetween){listOf("30","20","10","5","0").forEach{Text(it,fontSize=10.sp,color=ink)}}
  Text(if(value==null)"GR —" else String.format(java.util.Locale.ROOT,"GR −%.1f dB",value),Modifier.align(Alignment.Center).padding(top=22.dp),fontWeight=FontWeight.Bold,color=ink,fontSize=12.sp)
 }
}
@Composable fun AnalogCompressorPanel(s:Inserts.Slot,gr:Float?,enabled:Boolean,change:((Inserts.Slot)->Inserts.Slot)->Unit){
 val fet=s.kind==Inserts.Kind.FET;val mu=s.kind==Inserts.Kind.VARIMU
 val accent=if(fet)Color(0xFFFF665A)else if(mu)Color(0xFFEAB66D)else Color(0xFF65C889)
 val base=if(mu)Color(0xFF34261C)else Color(0xFF20262B)
 val name=if(fet)"FET · FAST RESPONSE" else if(mu)"VARI-MU · TUBE GLUE" else "VCA · BUS CONTROL"
 Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(base,Color(0xFF101417))),RoundedCornerShape(8.dp)).border(1.dp,accent.copy(alpha=.65f),RoundedCornerShape(8.dp)).padding(7.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
  Text(name,color=accent,fontWeight=FontWeight.Bold,fontSize=16.sp)
  if(fet||mu)AnalogGr(gr,mu)else GainReductionMeter(gr)
  Surface(color=MaterialTheme.colorScheme.surfaceContainerLowest,shape=RoundedCornerShape(6.dp)){
   Column(Modifier.fillMaxWidth().padding(4.dp)){
    if(fet){
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){FxKnob("Input",s.a,-12f..24f,"dB",enabled){v->change{it.copy(a=v)}};FxKnob("Output",s.c,-12f..18f,"dB",enabled){v->change{it.copy(c=v)}}}
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){listOf(4f,8f,12f,20f).forEach{ratio->FilterChip(s.b==ratio,{change{it.copy(b=ratio)}},label={Text(ratio.toInt().toString()+":1",fontSize=10.sp)},enabled=enabled)}}
    }else{
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){FxKnob("Threshold",s.a,-48f..0f,"dB",enabled){v->change{it.copy(a=v)}};if(!mu)FxKnob("Ratio",s.b,1f..20f,":1",enabled){v->change{it.copy(b=v)}};FxKnob("Makeup",if(mu)s.b else s.c,-12f..18f,"dB",enabled){v->change{if(mu)it.copy(b=v)else it.copy(c=v)}}}
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){FxKnob("Attack",s.attack,if(fet).02f..1f else .1f..100f,"ms",enabled){v->change{it.copy(attack=v)}};FxKnob("Release",s.release,10f..1500f,"ms",enabled){v->change{it.copy(release=v)}};FxKnob("Mix",s.mix*100f,0f..100f,"%",enabled){v->change{it.copy(mix=v/100f)}}}
    if(!fet&&!mu)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){FilterChip(s.extra==0f,{change{it.copy(extra=0f)}},label={Text("Hard knee")},enabled=enabled);FilterChip(s.extra>0f,{change{it.copy(extra=6f)}},label={Text("Soft knee")},enabled=enabled)}
   }
  }
  Text(if(fet)"Detector de pico · resposta rápida"else if(mu)"Ratio progressivo · memória e cor valvulada"else "Detector RMS · controle estéreo",fontSize=10.sp,color=accent)
 }
}

@Composable private fun SignalLevels(pre:SignalMeter.Level?,post:SignalMeter.Level?){
 val c=MaterialTheme.colorScheme
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
  listOf("IN" to pre,"OUT" to post).forEach{(label,m)->Column(Modifier.weight(1f)){
   val db=m?.let{max(it.peakL,it.peakR)}
   Text(label+" · "+(db?.let{String.format(java.util.Locale.ROOT,"%.1f dBFS",it)}?:"—"),fontSize=10.sp,color=c.onSurfaceVariant)
   LinearProgressIndicator(progress={((db?:-60f)+60).coerceIn(0f,60f)/60f},modifier=Modifier.fillMaxWidth(),color=if((db?:-60f)>=0f)c.error else c.primary)
  }}
 }
}
@Composable fun DigitalCompressorPanel(s:Inserts.Slot,pre:FloatArray?,post:FloatArray?,gr:Float?,input:SignalMeter.Level?,output:SignalMeter.Level?,enabled:Boolean,change:((Inserts.Slot)->Inserts.Slot)->Unit){
 val c=MaterialTheme.colorScheme
 Column(Modifier.fillMaxWidth().background(c.surfaceContainerLowest,RoundedCornerShape(8.dp)).border(1.dp,c.outline,RoundedCornerShape(8.dp)).padding(6.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
  Text("CURVA E ESPECTRO · DIGITAL",fontWeight=FontWeight.Bold,fontSize=12.sp,color=c.primary)
  Canvas(Modifier.fillMaxWidth().height(154.dp)){
   val w=size.width;val h=size.height;val split=w*.50f;val gap=5.dp.toPx();val start=split+gap;val right=w-start
   for(k in 0..4){val y=k*h/4;drawLine(c.outline.copy(alpha=.4f),Offset(0f,y),Offset(w,y))}
   fun trace(a:FloatArray?,color:Color){if(a==null)return;val p=Path();var first=true;for(k in 1 until a.size){val hz=k*48000.0/FxAnalysis.N;if(hz>20000)break;val x=(ln(hz/20)/ln(1000.0)*split).toFloat();val y=h*(1-(a[k]+90).coerceIn(0f,90f)/90f);if(first){p.moveTo(x,y);first=false}else p.lineTo(x,y)};drawPath(p,color,style=Stroke(1.dp.toPx()))}
   trace(pre,Color(BrandThemes.SPECTRUM_INPUT));trace(post,c.primary)
   drawLine(c.outline,Offset(start,0f),Offset(start,h))
   drawLine(c.outline,Offset(start,h),Offset(w,0f))
   val path=Path();val knee=if(s.model=="glue")8f else if(s.model=="opto")6f else s.extra
   for(k in 0..100){val level=-60f+60f*k/100;val out=if(s.enabled)level-AnalogCompressor.gainReduction(level,s.a,s.b,knee)+s.c else level;val x=start+right*k/100;val y=h*(1-(out+60f).coerceIn(0f,60f)/60f);if(k==0)path.moveTo(x,y)else path.lineTo(x,y)}
   drawPath(path,c.primary,style=Stroke(2.dp.toPx()))
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("20 Hz — 20 kHz",fontSize=10.sp);Text("IN → OUT · dB",fontSize=10.sp)}
  SignalLevels(input,output);GainReductionMeter(gr)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){FxKnob("Threshold",s.a,-48f..0f,"dB",enabled){v->change{it.copy(a=v)}};FxKnob("Ratio",s.b,1f..20f,":1",enabled){v->change{it.copy(b=v)}};FxKnob("Makeup",s.c,-6f..12f,"dB",enabled){v->change{it.copy(c=v)}}}
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){FxKnob("Attack",s.attack,.1f..100f,"ms",enabled){v->change{it.copy(attack=v)}};FxKnob("Release",s.release,10f..1000f,"ms",enabled){v->change{it.copy(release=v)}};FxKnob("Mix",s.mix*100f,0f..100f,"%",enabled){v->change{it.copy(mix=v/100f)}}}
  if(s.model.isBlank())FxKnob("Knee",s.extra,0f..24f,"dB",enabled){v->change{it.copy(extra=v)}}
  Text("Sidechain pelas setas do mixer · sem lookahead",fontSize=10.sp,color=c.onSurfaceVariant)
 }
}
@Composable fun MultibandProPanel(s:Inserts.Slot,pre:FloatArray?,post:FloatArray?,gr:Map<String,Float>,enabled:Boolean,change:((Inserts.Slot)->Inserts.Slot)->Unit){
 val c=MaterialTheme.colorScheme;val colors=listOf(Color(0xFFB49DF8),Color(0xFF4FB0D8),Color(0xFF5ED0A5))
 var selected by remember(s.id){mutableIntStateOf(0)}
 val band=Inserts.bandDynamics(s,selected)
 fun edit(f:(Inserts.BandDynamics)->Inserts.BandDynamics){change{slot->slot.copy(compressionBands=List(3){i->val b=Inserts.bandDynamics(slot,i);if(i==selected)f(b)else b})}}
 Column(Modifier.fillMaxWidth().background(c.surfaceContainerLowest,RoundedCornerShape(8.dp)).border(1.dp,c.outline,RoundedCornerShape(8.dp)).padding(6.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
  Text("MULTIBAND · 3 BANDAS",fontSize=12.sp,fontWeight=FontWeight.Bold,color=c.primary)
  Canvas(Modifier.fillMaxWidth().height(145.dp)){
   fun x(hz:Double)=(ln(hz/20)/ln(1000.0)*size.width).toFloat()
   val edges=listOf(0f,x(s.extra.coerceIn(100f,500f).toDouble()),x(s.extra2.coerceIn(1500f,8000f).toDouble()),size.width)
   for(i in 0..2){val a=edges[i];val b=edges[i+1];drawRect(colors[i].copy(alpha=if(i==selected).22f else .10f),Offset(a,0f),Size(b-a,size.height));val reduction=(gr[s.id+"/"+i]?:0f).coerceIn(0f,30f);val y=size.height*reduction/30f;drawLine(colors[i],Offset(a,y),Offset(b,y),2.dp.toPx());if(i>0)drawLine(colors[i],Offset(a,0f),Offset(a,size.height))}
   fun trace(a:FloatArray?,color:Color){if(a==null)return;val path=Path();var first=true;for(i in 1 until a.size){val hz=i*48000.0/FxAnalysis.N;if(hz>20000)break;val y=size.height*(1-(a[i]+90).coerceIn(0f,90f)/90f);if(first){path.moveTo(x(hz),y);first=false}else path.lineTo(x(hz),y)};drawPath(path,color,style=Stroke(1.dp.toPx()))}
   trace(pre,Color(BrandThemes.SPECTRUM_INPUT));trace(post,c.primary)
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){listOf("LOW","MID","HIGH").forEachIndexed{i,n->FilterChip(selected==i,{selected=i},label={Text(n,color=colors[i],fontSize=10.sp)})}}
  Row(verticalAlignment=Alignment.CenterVertically){Text("Banda "+(selected+1),Modifier.weight(1f),fontSize=12.sp);Switch(band.enabled,{v->edit{it.copy(enabled=v)}},enabled=enabled)}
  GainReductionMeter(gr[s.id+"/"+selected])
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){FxKnob("Threshold",band.threshold,-48f..0f,"dB",enabled){v->edit{it.copy(threshold=v)}};FxKnob("Ratio",band.ratio,1f..20f,":1",enabled){v->edit{it.copy(ratio=v)}};FxKnob("Makeup",band.makeup,-6f..12f,"dB",enabled){v->edit{it.copy(makeup=v)}}}
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){FxKnob("Attack",band.attack,.1f..100f,"ms",enabled){v->edit{it.copy(attack=v)}};FxKnob("Release",band.release,10f..1000f,"ms",enabled){v->edit{it.copy(release=v)}};FxKnob("Mix",s.mix*100f,0f..100f,"%",enabled){v->change{it.copy(mix=v/100f)}}}
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){FxKnob("Low X",s.extra,100f..500f,"Hz",enabled){v->change{it.copy(extra=v)}};FxKnob("High X",s.extra2,1500f..8000f,"Hz",enabled){v->change{it.copy(extra2=v)}}}
  Text("FFT pré/pós · linhas coloridas: GR 0 a 30 dB",fontSize=10.sp,color=c.onSurfaceVariant)
 }
}
@Composable fun FrequencyDynamicsPanel(s:Inserts.Slot,pre:FloatArray?,post:FloatArray?,gr:Float?){
 val c=MaterialTheme.colorScheme
 Column(Modifier.fillMaxWidth().background(c.surfaceContainerLowest,RoundedCornerShape(8.dp)).padding(5.dp)){
  Text(if(s.kind==Inserts.Kind.DEESSER)"SIBILÂNCIA · "+s.a.toInt()+" Hz"else "BANDA DINÂMICA · "+s.a.toInt()+" Hz",fontWeight=FontWeight.Bold,fontSize=12.sp,color=c.primary)
  Canvas(Modifier.fillMaxWidth().height(135.dp)){
   fun x(hz:Double)=(ln(hz.coerceIn(20.0,20000.0)/20)/ln(1000.0)*size.width).toFloat()
   val hz=s.a.coerceIn(20f,18000f).toDouble();val q=if(s.kind==Inserts.Kind.DEESSER)1.4 else s.c.coerceIn(.1f,12f).toDouble()
   val left=x(hz/(1+1/q));val right=x(hz*(1+1/q))
   drawRect(c.primary.copy(alpha=.17f),Offset(left,0f),Size(right-left,size.height));drawLine(c.primary,Offset(x(hz),0f),Offset(x(hz),size.height))
   for(n in 0..4)drawLine(c.outline.copy(alpha=.4f),Offset(0f,size.height*n/4),Offset(size.width,size.height*n/4))
   fun trace(a:FloatArray?,color:Color){if(a==null)return;val path=Path();var first=true;for(i in 1 until a.size){val f=i*48000.0/FxAnalysis.N;if(f>20000)break;val y=size.height*(1-(a[i]+90).coerceIn(0f,90f)/90f);if(first){path.moveTo(x(f),y);first=false}else path.lineTo(x(f),y)};drawPath(path,color,style=Stroke(1.dp.toPx()))}
   trace(pre,Color(BrandThemes.SPECTRUM_INPUT));trace(post,c.primary)
  }
  Text("20 Hz — 20 kHz · zona do detector (aproximada)",fontSize=10.sp)
  GainReductionMeter(gr)
 }
}
@Composable fun PluginSignalCard(s:Inserts.Slot,pre:SignalMeter.Level?,post:SignalMeter.Level?){
 val c=MaterialTheme.colorScheme
 val label=when(s.kind){Inserts.Kind.DELAY->"ECHO · TEMPO E FEEDBACK";Inserts.Kind.REVERB->"AMBIÊNCIA · ROOM & DECAY";Inserts.Kind.CHORUS->"MODULAÇÃO ESTÉREO";Inserts.Kind.LIMITER->"CONTROLE DE PICOS";Inserts.Kind.SATURATOR->"COR E HARMÔNICOS";Inserts.Kind.WIDTH->"IMAGEM ESTÉREO";Inserts.Kind.TUNE->"AFINAÇÃO VOCAL";else->"SINAL"}
 Column(Modifier.fillMaxWidth().background(c.surfaceContainerLowest,RoundedCornerShape(8.dp)).border(1.dp,c.outline,RoundedCornerShape(8.dp)).padding(7.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
  Text(label,fontWeight=FontWeight.Bold,color=c.primary,fontSize=12.sp);SignalLevels(pre,post)
 }
}
