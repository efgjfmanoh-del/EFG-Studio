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

@Composable fun DrumPatternPanel(bpm:Int,enabled:Boolean,projectId:String,onRender:(List<List<Boolean>>,Int)->Unit,modifier:Modifier=Modifier){
 val c=MaterialTheme.colorScheme
 var pattern by remember(projectId){mutableStateOf(List(4){v->List(16){s->when(v){0->s==0||s==8;1->s==4||s==12;2->s%2==0;else->false}}})}
 var bars by remember(projectId){mutableIntStateOf(2)}
 Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
  Text("EFG Drum Machine",fontSize=22.sp,fontWeight=FontWeight.Bold)
  Text("16 passos · "+bpm+" BPM · sons sintetizados localmente",fontSize=12.sp,color=c.onSurfaceVariant)
  Row(verticalAlignment=Alignment.CenterVertically){Text("Compassos: "+bars,modifier=Modifier.weight(1f));TextButton(onClick={bars=(bars-1).coerceAtLeast(1)},enabled=enabled){Text("−")};TextButton(onClick={bars=(bars+1).coerceAtMost(8)},enabled=enabled){Text("+")}}
  for(v in 0..3){
   Text(DrumPattern.names[v],fontWeight=FontWeight.Bold,fontSize=13.sp)
   for(row in 0..1)Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
    for(k in 0..7){val s=row*8+k;val active=pattern[v][s]
     Box(Modifier.weight(1f).height(44.dp).background(if(active)c.primary else c.surface,RoundedCornerShape(6.dp)).border(1.dp,if(s%4==0)c.primary else c.outline,RoundedCornerShape(6.dp)).clickable(enabled=enabled){pattern=pattern.mapIndexed{vi,x->if(vi==v)x.mapIndexed{si,b->if(si==s)!b else b}else x}}.semantics{contentDescription=DrumPattern.names[v]+" passo "+(s+1);stateDescription=if(active)"Ativo" else "Desligado"},contentAlignment=Alignment.Center){Text((s+1).toString(),fontSize=10.sp,color=if(active)c.onPrimary else c.onSurface)}
    }
   }
  }
  OutlinedButton(onClick={pattern=List(4){List(16){false}}},enabled=enabled){Text("Limpar padrão")}
  Button(onClick={onRender(pattern,bars)},enabled=enabled&&pattern.any{it.any{b->b}},modifier=Modifier.fillMaxWidth()){Text("Gerar pista de bateria WAV")}
  Text("Renderiza o padrão na posição atual da agulha, sem alterar pistas existentes. Edite e processe a nova pista pelo Estúdio.",fontSize=11.sp,color=c.onSurfaceVariant)
 }
}
