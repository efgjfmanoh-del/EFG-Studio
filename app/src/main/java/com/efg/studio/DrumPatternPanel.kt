package com.efg.studio
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun DrumPatternPanel(bpm:Int,enabled:Boolean,projectId:String,initial:DrumSettings,onSave:(DrumSettings)->Unit,onRender:(DrumSettings)->Unit,modifier:Modifier=Modifier){
 val c=MaterialTheme.colorScheme
 var pattern by remember(projectId){mutableStateOf(initial.pattern)}
 var bars by remember(projectId){mutableIntStateOf(initial.bars)}
 var swing by remember(projectId){mutableFloatStateOf(initial.swing)}
 var velocity by remember(projectId){mutableStateOf(initial.velocity)}
 fun settings()=DrumSettings(pattern,bars,swing,velocity)
 Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
  Text("EFG Drum Machine",fontSize=22.sp,fontWeight=FontWeight.Bold)
  Text("16 passos · "+bpm+" BPM · sons sintetizados localmente",fontSize=12.sp,color=c.onSurfaceVariant)
  Row(verticalAlignment=Alignment.CenterVertically){Text("Compassos: "+bars,modifier=Modifier.weight(1f));TextButton(onClick={bars=(bars-1).coerceAtLeast(1);onSave(settings())},enabled=enabled){Text("−")};TextButton(onClick={bars=(bars+1).coerceAtMost(8);onSave(settings())},enabled=enabled){Text("+")}}
  Text("Swing: "+(swing*100).toInt()+"% · atraso dos passos pares")
  Slider(swing,{swing=it;onSave(settings())},valueRange=0f.. .45f,enabled=enabled)
  for(v in 0..3){
   Text(DrumPattern.names[v]+" · Velocity "+velocity[v],fontWeight=FontWeight.Bold,fontSize=13.sp)
   Slider(velocity[v].toFloat(),{val x=it.toInt().coerceIn(1,127);velocity=velocity.mapIndexed{i,n->if(i==v)x else n};onSave(settings())},valueRange=1f..127f,enabled=enabled)
   for(row in 0..1)Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
    for(k in 0..7){val s=row*8+k;val active=pattern[v][s]
     Box(Modifier.weight(1f).height(44.dp).background(if(active)c.primary else c.surface,RoundedCornerShape(6.dp)).border(1.dp,if(s%4==0)c.primary else c.outline,RoundedCornerShape(6.dp)).clickable(enabled=enabled){pattern=pattern.mapIndexed{vi,x->if(vi==v)x.mapIndexed{si,b->if(si==s)!b else b}else x};onSave(settings())}.semantics{contentDescription=DrumPattern.names[v]+" passo "+(s+1);stateDescription=if(active)"Ativo" else "Desligado"},contentAlignment=Alignment.Center){Text((s+1).toString(),fontSize=10.sp,color=if(active)c.onPrimary else c.onSurface)}
    }
   }
  }
  OutlinedButton(onClick={pattern=List(4){List(16){false}};onSave(settings())},enabled=enabled){Text("Limpar padrão")}
  Button(onClick={onRender(settings())},enabled=enabled&&pattern.any{it.any{b->b}},modifier=Modifier.fillMaxWidth()){Text("Gerar pista de bateria WAV")}
  Text("Renderiza o padrão na posição atual da agulha, sem alterar pistas existentes. Edite e processe a nova pista pelo Estúdio.",fontSize=11.sp,color=c.onSurfaceVariant)
 }
}
