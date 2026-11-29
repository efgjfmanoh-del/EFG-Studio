package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*
@Composable fun TuneGraphDialog(name:String,notes:List<TuneGraph.Note>,duration:Int,close:()->Unit,apply:(List<TuneGraph.Edit>)->Unit){
 if(notes.isEmpty())return
 val c=MaterialTheme.colorScheme
 var index by remember(notes){mutableIntStateOf(0)}
 val targets=remember(notes){mutableStateMapOf<Int,Int>()}
 val selected=notes[index];val target=targets[index]?:selected.midi
 val lo=notes.minOf{it.midi}-2;val hi=notes.maxOf{it.midi}+2
 val latestIndex by rememberUpdatedState(index)
 val viewStart=(selected.firstMs-1500).coerceIn(0,(duration-3000).coerceAtLeast(0))
 val viewEnd=min(duration.coerceAtLeast(1),viewStart+3000)
 val span=(viewEnd-viewStart).coerceAtLeast(1)
 fun edit(value:Int){val next=value.coerceIn(selected.midi-2,selected.midi+2);if(next==selected.midi)targets.remove(index)else targets[index]=next}
 AlertDialog(onDismissRequest=close,title={Text("EFG Tune Graph",fontWeight=FontWeight.Bold)},text={
  Column(Modifier.fillMaxWidth().heightIn(max=480.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text(name,fontWeight=FontWeight.SemiBold)
   Text("Toque em uma nota ou use as setas. Ajuste até 2 semitons.",fontSize=12.sp)
   Canvas(Modifier.fillMaxWidth().height(190.dp).background(c.surfaceVariant,RoundedCornerShape(8.dp)).pointerInput(notes,viewStart,span){
    detectTapGestures{p->
     val ms=viewStart+(p.x/size.width*span).toInt()
     val clicked=notes.indices.minByOrNull{k->val n=notes[k];when{ms<n.firstMs->n.firstMs-ms;ms>n.lastMs->ms-n.lastMs;else->0}}
     if(clicked!=null)index=clicked else index=latestIndex
    }
   }){
    fun y(m:Int)=size.height*(hi-m+.5f)/(hi-lo+1)
    fun x(ms:Int)=size.width*(ms-viewStart)/span
    for(m in lo..hi)drawLine(c.outline.copy(alpha=.22f),Offset(0f,y(m)),Offset(size.width,y(m)))
    for(k in notes.indices){
     val n=notes[k];if(n.lastMs<viewStart||n.firstMs>viewEnd)continue
     val left=x(n.firstMs).coerceIn(0f,size.width);val right=x(n.lastMs+25).coerceIn(0f,size.width)
     val adjusted=targets[k]?:n.midi
     if(adjusted!=n.midi)drawLine(c.onSurfaceVariant.copy(alpha=.5f),Offset(left,y(n.midi)),Offset(right,y(n.midi)),strokeWidth=3.dp.toPx())
     drawLine(if(k==index)c.primary else if(adjusted!=n.midi)c.tertiary else c.onSurfaceVariant,Offset(left,y(adjusted)),Offset(right,y(adjusted)),strokeWidth=if(k==index)7.dp.toPx()else 4.dp.toPx())
    }
   }
   Text(String.format(java.util.Locale.ROOT,"%.2f–%.2f s · nota %d/%d",viewStart/1000f,viewEnd/1000f,index+1,notes.size),fontSize=11.sp)
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
    OutlinedButton(onClick={index--},enabled=index>0){Text("‹")}
    Column(horizontalAlignment=Alignment.CenterHorizontally){Text(VocalPitch.note(selected.midi)+" → "+VocalPitch.note(target),fontWeight=FontWeight.Bold);Text(String.format(java.util.Locale.ROOT,"%.2f s",selected.firstMs/1000f),fontSize=11.sp)}
    OutlinedButton(onClick={index++},enabled=index<notes.lastIndex){Text("›")}
   }
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){OutlinedButton(onClick={edit(target-1)},enabled=target>selected.midi-2){Text("−1")};TextButton(onClick={edit(selected.midi)}){Text("Reset")};OutlinedButton(onClick={edit(target+1)},enabled=target<selected.midi+2){Text("+1")}}
   Text("Notas alteradas: "+targets.size,fontSize=12.sp)
   Text("Aplicação offline em cópia do clipe. O original poderá ser restaurado no Analisador de tom. Inserts continuam ativos: desligue o Tune para ouvir só a edição manual.",fontSize=11.sp,color=c.onSurfaceVariant)
  }
 },confirmButton={TextButton(enabled=targets.isNotEmpty(),onClick={apply(targets.entries.sortedBy{it.key}.map{TuneGraph.Edit(notes[it.key],it.value)})}){Text("Aplicar notas")}},dismissButton={TextButton(onClick=close){Text("Cancelar")}})
}
