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

@Composable fun NotePatternPanel(projectId:String,bpm:Int,initial:NotePattern.State,enabled:Boolean,onSave:(NotePattern.State)->Unit,onRender:(NotePattern.State)->Unit,modifier:Modifier=Modifier){
 val c=MaterialTheme.colorScheme
 var state by remember(projectId){mutableStateOf(initial)}
 var velocity by remember(projectId){mutableIntStateOf(100)}
 fun edit(next:NotePattern.State){state=next;onSave(next)}
 val names=listOf("C","C♯","D","D♯","E","F","F♯","G","G♯","A","A♯","B")
 Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(7.dp)){
  Text("EFG Piano Roll",fontWeight=FontWeight.Bold,fontSize=20.sp)
  Text("16 passos · 1/16 · "+bpm+" BPM · instrumentos sintetizados",fontSize=12.sp,color=c.onSurfaceVariant)
  Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("Sine","Harmônico","Pluck").forEachIndexed{i,n->FilterChip(state.instrument==i,{edit(state.copy(instrument=i))},{Text(n)},enabled=enabled)}}
  Row(verticalAlignment=Alignment.CenterVertically){Text("Oitava "+state.octave,Modifier.weight(1f));TextButton({edit(state.copy(octave=(state.octave-1).coerceAtLeast(2)))},enabled=enabled){Text("−")};TextButton({edit(state.copy(octave=(state.octave+1).coerceAtMost(6)))},enabled=enabled){Text("+")}}
  Row(verticalAlignment=Alignment.CenterVertically){Text("Compassos "+state.bars,Modifier.weight(1f));TextButton({edit(state.copy(bars=(state.bars-1).coerceAtLeast(1)))},enabled=enabled){Text("−")};TextButton({edit(state.copy(bars=(state.bars+1).coerceAtMost(8)))},enabled=enabled){Text("+")}}
  Text("Velocity de novas notas: "+velocity)
  Slider(velocity.toFloat(),{velocity=it.toInt().coerceIn(1,127)},valueRange=1f..127f,enabled=enabled)
  Text("Swing: "+(state.swing*100).toInt()+"%")
  Slider(state.swing,{edit(state.copy(swing=it))},valueRange=0f.. .45f,enabled=enabled)
  Row(Modifier.fillMaxWidth()){
   Column(Modifier.width(40.dp)){Spacer(Modifier.height(26.dp));for(k in 11 downTo 0)Box(Modifier.height(36.dp),contentAlignment=Alignment.CenterStart){Text(names[k]+state.octave,fontSize=11.sp)}}
   Column(Modifier.weight(1f).horizontalScroll(rememberScrollState())){
    Row{for(s in 0..15)Box(Modifier.size(36.dp,26.dp),contentAlignment=Alignment.Center){Text((s+1).toString(),fontSize=10.sp)}}
    for(k in 11 downTo 0)Row{
     for(s in 0..15){val v=state.notes[k][s];val shape=RoundedCornerShape(4.dp)
      Box(Modifier.size(36.dp).padding(1.dp).background(if(v>0)c.primary.copy(alpha=.4f+.6f*v/127)else c.surface,shape).border(1.dp,if(s%4==0)c.primary else c.outline,shape).clickable(enabled=enabled){edit(state.copy(notes=state.notes.mapIndexed{i,row->if(i==k)row.mapIndexed{j,n->if(j==s){if(n>0)0 else velocity}else n}else row}))}.semantics{contentDescription=names[k]+state.octave+" passo "+(s+1);stateDescription=if(v>0)"Velocity "+v else "Vazio"},contentAlignment=Alignment.Center){if(v>0)Text(v.toString(),fontSize=9.sp,color=c.onPrimary)}
     }
    }
   }
  }
  OutlinedButton(onClick={edit(state.copy(notes=NotePattern.State().notes))},enabled=enabled){Text("Limpar notas")}
  Button(onClick={onRender(state)},enabled=enabled&&state.notes.any{it.any{v->v>0}},modifier=Modifier.fillMaxWidth()){Text("Gerar pista de instrumento WAV")}
  Text("Notas editáveis salvas no projeto. Render na agulha; não é MIDI USB nem piano roll de duração livre.",fontSize=11.sp,color=c.onSurfaceVariant)
 }
}
