package com.efg.studio
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
@Composable fun MixAutomationDialog(channel:MixRack.Channel,cursor:Int,close:()->Unit,save:(MixRack.Channel)->Unit){
 var gain by remember{mutableStateOf(channel.gainAutomation)}
 var pan by remember{mutableStateOf(channel.panAutomation)}
 var isGain by remember{mutableStateOf(true)}
 var ms by remember{mutableStateOf(cursor.coerceIn(0,(Wav.MAX_MS-1)).toString())}
 var value by remember{mutableFloatStateOf(channel.gain)}
 val points=if(isGain)gain else pan
 val time=ms.toIntOrNull()?.takeIf{it in 0..(Wav.MAX_MS-1)}
 AlertDialog(onDismissRequest=close,title={Text("Automação · "+channel.name)},text={
  Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
   Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){FilterChip(isGain,{isGain=true;value=channel.gain},{Text("Volume")});FilterChip(!isGain,{isGain=false;value=channel.pan},{Text("Pan")})}
   Text("Pontos lineares no tempo do projeto. A curva substitui o controle manual. Sem pontos, volta ao ajuste manual.",fontSize=11.sp)
   OutlinedTextField(ms,{ms=it.filter{c->c.isDigit()}.take(7)},label={Text("Posição em milissegundos")},singleLine=true,modifier=Modifier.fillMaxWidth())
   Text(if(isGain)"Volume "+(value*100).toInt()+"%" else "Pan "+(value*100).toInt()+"%")
   Slider(value.coerceIn(if(isGain)0f else -1f,if(isGain)2f else 1f),{value=it},valueRange=if(isGain)0f..2f else -1f..1f)
   OutlinedButton(onClick={val p=MixAutomation.Point(time!!,value);if(isGain)gain=MixAutomation.put(gain,p)else pan=MixAutomation.put(pan,p)},enabled=time!=null&&(points.size<MixAutomation.LIMIT||points.any{it.ms==time})){Text("Adicionar / atualizar ponto")}
   for(p in points){Row(Modifier.fillMaxWidth()){Text(TimelineMath.clock(p.ms)+" · "+(p.value*100).toInt()+"%",Modifier.weight(1f),fontSize=12.sp);TextButton(onClick={ms=p.ms.toString();value=p.value}){Text("Editar")};TextButton(onClick={if(isGain)gain=gain.filter{it.ms!=p.ms}else pan=pan.filter{it.ms!=p.ms}}){Text("×")}}}
   if(points.isNotEmpty())TextButton(onClick={if(isGain)gain=emptyList()else pan=emptyList()}){Text("Limpar curva")}
  }
 },confirmButton={TextButton(onClick={save(channel.copy(gainAutomation=gain,panAutomation=pan))}){Text("Salvar")}},dismissButton={TextButton(onClick=close){Text("Cancelar")}})
}
