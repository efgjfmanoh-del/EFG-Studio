package com.efg.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*
import java.util.Locale

/** EFG original face: signed pitch rail, live target, pitch-class keyboard and sound controls. */
@Composable fun TuneInsertPanel(s:Inserts.Slot,key:String,enabled:Boolean,reading:TuneInsert.Reading?=null,analyzing:Boolean=false,dryMonitor:Boolean=false,output:TuneOutputMeter.Reading?=null,change:((Inserts.Slot)->Inserts.Slot)->Unit){
 val on=enabled&&s.enabled;val auto=s.c>=.5f;val effective=TuneInsert.resolve(s,key);val set=TuneInsert.settings(effective)
 val accent=MaterialTheme.colorScheme.primary;val fg=MaterialTheme.colorScheme.onSurface;val muted=MaterialTheme.colorScheme.onSurfaceVariant
 var advanced by remember{mutableStateOf(false)}
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(7.dp)){
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){Text("EFG  /  TUNE",fontWeight=FontWeight.Black,fontSize=20.sp,color=accent);Text("VOCAL PITCH ENGINE",fontSize=10.sp,letterSpacing=2.sp,color=muted)}
   Text(if(!s.enabled)"BYPASS" else if(reading!=null)"●  VOZ" else "○  SEM VOZ",color=if(reading!=null&&s.enabled)accent else muted,fontSize=11.sp)
  }
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){TuneInsert.Character.entries.forEach{mode->
   FilterChip(abs(s.mix-mode.amount)<.001f&&abs(s.attack-mode.speed)<.01f&&s.blend>=.999f&&s.tuneHumanize==0f&&s.tuneExpression==0f,{change{TuneInsert.character(it,mode)}},{Text(mode.label)},enabled=on)
  }}
  Surface(shape=RoundedCornerShape(15.dp),color=MaterialTheme.colorScheme.surfaceContainerLowest,border=androidx.compose.foundation.BorderStroke(1.dp,accent.copy(alpha=.42f))){
   Column(Modifier.fillMaxWidth().padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(3.dp)){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("ENTRADA",fontSize=10.sp,color=muted);Text("ALVO TONAL",fontSize=10.sp,color=accent)}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
     Text(reading?.let{VocalPitch.note(it.inputMidi.roundToInt())}?:"—",fontSize=27.sp,fontWeight=FontWeight.Bold,color=fg)
     Text("→",fontSize=24.sp,color=muted)
     Text(reading?.let{VocalPitch.note(it.targetMidi)}?:"—",fontSize=44.sp,fontWeight=FontWeight.Black,color=accent)
    }
    val cents=reading?.let{(it.inputMidi-it.targetMidi)*100.0}
    PitchRail(cents,accent,muted)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("−200¢",fontSize=10.sp,color=muted);Text("0",fontSize=10.sp,color=accent);Text("+200¢",fontSize=10.sp,color=muted)}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
     Text(reading?.let{String.format(Locale.ROOT,"%.1f Hz",it.inputHz)}?:"Sem leitura",fontSize=11.sp,color=muted)
     Text(reading?.let{String.format(Locale.ROOT,"Comando %+.0f¢",it.correctionCents)}?:"Aguardando",fontSize=11.sp,color=accent)
    }
    HorizontalDivider(color=muted.copy(alpha=.20f))
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
     Column{Text("SAÍDA MEDIDA · YIN",fontSize=10.sp,color=muted);Text(output?.let{String.format(Locale.ROOT,"%.1f Hz · %+.0f¢",it.hz,it.cents)}?:"Sem nota estável",fontSize=11.sp,color=fg)}
     Text(output?.let{VocalPitch.note(it.midi.roundToInt())}?:"—",fontSize=30.sp,fontWeight=FontWeight.Black,color=accent)
    }
    Text(if(!analyzing)"Ative Analisar este FX" else "Trilho: entrada versus alvo. Saída: frequência do áudio pós-FX, janela 50 ms.",fontSize=10.sp,color=muted)
    if(reading!=null&&abs(reading.inputMidi-reading.targetMidi)>2.0)Text("Alvo além do limite atual de correção (±2 semitons).",fontSize=10.sp,color=MaterialTheme.colorScheme.error)
   }
  }
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   Text(if(auto)"Tom do projeto · "+key else "Tom manual · "+TuneCorrection.roots[set.root]+" "+set.scale.label,Modifier.weight(1f),fontSize=12.sp,fontWeight=FontWeight.SemiBold)
   Text("AUTO",fontSize=10.sp,color=muted);Switch(auto,{v->change{if(v)it.copy(c=1f,tuneExcluded=0)else effective.copy(c=0f,tuneExcluded=0)}},enabled=on)
  }
  if(!auto){
   Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){TuneCorrection.Scale.entries.forEach{scale->FilterChip(set.scale==scale,{change{it.copy(b=scale.ordinal.toFloat(),tuneExcluded=0)}},{Text(scale.label)},enabled=on)}}
   if(set.scale!=TuneCorrection.Scale.CHROMATIC)Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(3.dp)){TuneCorrection.roots.forEachIndexed{i,label->FilterChip(set.root==i,{change{it.copy(a=i.toFloat(),tuneExcluded=0)}},{Text(label)},enabled=on)}}
  }
  Text("MAPA TONAL  /  toque para excluir ou restaurar notas",fontSize=10.sp,color=muted)
  TuneKeyboard(set,reading,on){pc->change{TuneInsert.toggleNote(it,TuneInsert.resolve(it,key),pc)}}
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Entrada: contorno  ·  Alvo: destaque",Modifier.weight(1f),fontSize=10.sp,color=muted);TextButton(onClick={change{it.copy(tuneExcluded=0)}},enabled=on&&s.tuneExcluded!=0,contentPadding=PaddingValues(3.dp)){Text("Restaurar",fontSize=11.sp)}}
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
   TuneDial("RESPOSTA",s.attack,250f,"ms",on,Modifier.weight(1f)){v->change{it.copy(attack=v)}}
   TuneDial("CORREÇÃO",s.mix*100,100f,"%",on,Modifier.weight(1f)){v->change{it.copy(mix=v/100)}}
  }
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Timbre",Modifier.weight(1f),fontWeight=FontWeight.SemiBold);Switch(s.extra>=.5f,{v->change{it.copy(extra=if(v)1f else 0f)}},enabled=on);TextButton(onClick={advanced=!advanced}){Text(if(advanced)"Menos ▴" else "Avançado ▾")}}
  if(advanced){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
    TuneDial("SUSTENTAÇÃO",s.tuneHumanize*100,100f,"%",on,Modifier.weight(1f)){v->change{it.copy(tuneHumanize=v/100)}}
    TuneDial("EXPRESSÃO",s.tuneExpression*100,100f,"%",on,Modifier.weight(1f)){v->change{it.copy(tuneExpression=v/100)}}
   }
   Text("Sustentação suaviza notas longas. Expressão reduz a correção em desvios maiores. Timbre: compensação espectral experimental.",fontSize=11.sp,color=muted)
  }
  if(dryMonitor)Text("Retorno limpo ativo: desative para ouvir FX.",color=MaterialTheme.colorScheme.error,fontSize=11.sp)
  if(s.blend<.999f)Text("Mix do slot abaixo de 100%: voz original misturada.",fontSize=11.sp,color=muted)
  if(auto&&set.scale==TuneCorrection.Scale.CHROMATIC)Text("Tom indefinido: escolha a tonalidade do beat.",fontSize=11.sp,color=muted)
  Text("Mono vocal · original seco · atraso nominal 16 ms",fontSize=10.sp,color=muted)
 }
}

@Composable private fun PitchRail(cents:Double?,accent:Color,muted:Color){
 Canvas(Modifier.fillMaxWidth().height(40.dp)){
  val mid=size.width/2;val left=8.dp.toPx();val width=size.width-2*left;val y=size.height*.68f
  for(i in 0..40){val x=left+width*i/40;val major=i%5==0;drawLine(if(i==20)accent else muted.copy(alpha=if(major).55f else .22f),Offset(x,y-if(major)13.dp.toPx() else 6.dp.toPx()),Offset(x,y+5.dp.toPx()),strokeWidth=if(i==20)2.dp.toPx() else 1.dp.toPx(),cap=StrokeCap.Round)}
  if(cents!=null){val x=left+width*((cents.coerceIn(-200.0,200.0)+200)/400).toFloat();drawLine(accent.copy(alpha=.42f),Offset(mid,y),Offset(x,y),strokeWidth=5.dp.toPx(),cap=StrokeCap.Round);drawCircle(accent,5.dp.toPx(),Offset(x,y));drawLine(accent,Offset(x,0f),Offset(x,y-7.dp.toPx()),strokeWidth=2.dp.toPx())}
 }
}

@Composable private fun TuneKeyboard(set:TuneCorrection.Settings,reading:TuneInsert.Reading?,enabled:Boolean,toggle:(Int)->Unit){
 val accent=MaterialTheme.colorScheme.primary;val outline=MaterialTheme.colorScheme.outline
 val active=TuneCorrection.activeSteps(set)
 val input=reading?.inputMidi?.roundToInt()?.let{Math.floorMod(it,12)}
 val goal=reading?.targetMidi?.let{Math.floorMod(it,12)}
 val whites=listOf(0,2,4,5,7,9,11);val blacks=listOf(1 to 1,3 to 2,6 to 4,8 to 5,10 to 6)
 BoxWithConstraints(Modifier.fillMaxWidth().height(96.dp)){
  val unit=maxWidth/7
  @Composable fun Key(pc:Int,black:Boolean,modifier:Modifier){
   val step=Math.floorMod(pc-set.root,12);val allowed=step in active;val eligible=step in set.scale.steps
   val bg=if(goal==pc)accent else if(black)Color(0xFF17232A) else if(allowed)Color(0xFFE0E9E6) else Color(0xFF637174)
   val text=if(goal==pc)MaterialTheme.colorScheme.onPrimary else if(black||!allowed)Color.White else Color(0xFF132A29)
   Box(modifier.padding(horizontal=1.dp).background(bg,RoundedCornerShape(bottomStart=4.dp,bottomEnd=4.dp)).border(if(input==pc)2.dp else .5.dp,if(input==pc)Color(0xFFFFC46B) else outline,RoundedCornerShape(bottomStart=4.dp,bottomEnd=4.dp)).clickable(enabled=enabled&&eligible){toggle(pc)},contentAlignment=Alignment.BottomCenter){
    Text(TuneCorrection.roots[pc],Modifier.padding(bottom=5.dp),fontSize=10.sp,fontWeight=FontWeight.Bold,color=text.copy(alpha=if(eligible)1f else .55f))
   }
  }
  Row(Modifier.fillMaxSize()){whites.forEach{pc->Key(pc,false,Modifier.weight(1f).fillMaxHeight())}}
  blacks.forEach{(pc,boundary)->Key(pc,true,Modifier.offset(x=unit*boundary.toFloat()-unit*.31f).width(unit*.62f).height(59.dp))}
 }
}

@Composable private fun TuneDial(label:String,value:Float,max:Float,unit:String,enabled:Boolean,modifier:Modifier,onChange:(Float)->Unit){
 val accent=MaterialTheme.colorScheme.primary;val track=MaterialTheme.colorScheme.surfaceVariant
 Surface(modifier,shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.surfaceContainer,border=androidx.compose.foundation.BorderStroke(.5.dp,MaterialTheme.colorScheme.outline)){
  Column(Modifier.padding(7.dp),horizontalAlignment=Alignment.CenterHorizontally){
   Text(label,fontSize=10.sp,fontWeight=FontWeight.Bold)
   Box(Modifier.size(74.dp),contentAlignment=Alignment.Center){
    Canvas(Modifier.fillMaxSize()){
     val inset=5.dp.toPx();val arc=Size(size.width-2*inset,size.height-2*inset)
     drawArc(track,135f,270f,false,Offset(inset,inset),arc,style=Stroke(5.dp.toPx(),cap=StrokeCap.Round))
     drawArc(accent,135f,270f*(value/max).coerceIn(0f,1f),false,Offset(inset,inset),arc,style=Stroke(5.dp.toPx(),cap=StrokeCap.Round))
    }
    Text(value.roundToInt().toString(),fontSize=23.sp,fontWeight=FontWeight.Black,color=accent)
   }
   Text(unit,fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
   Slider(value.coerceIn(0f,max),onChange,enabled=enabled,valueRange=0f..max,modifier=Modifier.fillMaxWidth().height(34.dp))
  }
 }
}
