package com.efg.studio
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
@Composable fun ArrangementPanel(markers:List<SongArrangement.Marker>,cursor:Int,enabled:Boolean,onAdd:(String)->Unit,onRename:(String,String)->Unit,onJump:(Int)->Unit,onRemove:(String)->Unit,modifier:Modifier=Modifier){
 val c=MaterialTheme.colorScheme
 var editing by remember{mutableStateOf<SongArrangement.Marker?>(null)}
 var removing by remember{mutableStateOf<SongArrangement.Marker?>(null)}
 var add by remember{mutableStateOf(false)}
 var name by remember{mutableStateOf("")}
 Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text("Arranjo da música",fontWeight=FontWeight.Bold,fontSize=22.sp)
  Text("Marcadores salvos por projeto · "+TimelineMath.clock(cursor),fontSize=12.sp,color=c.onSurfaceVariant)
  Button(onClick={name="";add=true},enabled=enabled&&markers.size<SongArrangement.MAX,modifier=Modifier.fillMaxWidth()){Text("+ Marcar posição da agulha")}
  if(markers.isEmpty())Text("Adicione Introdução, Verso, Refrão, Ponte e outras seções na posição desejada.",color=c.onSurfaceVariant)
  SongArrangement.ordered(markers).forEach{mark->
   Column(Modifier.fillMaxWidth().background(c.surface,RoundedCornerShape(10.dp)).border(1.dp,c.outline,RoundedCornerShape(10.dp)).padding(10.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(mark.name,fontWeight=FontWeight.Bold);Text(TimelineMath.clock(mark.ms),fontSize=12.sp,color=c.primary)};TextButton(onClick={onJump(mark.ms)},enabled=enabled){Text("Ir")}}
    Row{TextButton(onClick={editing=mark;name=mark.name},enabled=enabled){Text("Renomear")};TextButton(onClick={removing=mark},enabled=enabled){Text("Remover")}}
   }
  }
 }
 if(add||editing!=null)AlertDialog(onDismissRequest={add=false;editing=null},title={Text(if(add)"Nova seção" else "Renomear seção")},text={Column{
  OutlinedTextField(name,{name=it.take(48)},label={Text("Nome")},singleLine=true)
  if(add)Row(Modifier.horizontalScroll(rememberScrollState())){listOf("Intro","Verso","Refrão","Ponte","Outro").forEach{v->TextButton(onClick={name=v}){Text(v)}}}
 }},confirmButton={TextButton(onClick={val marker=editing;if(marker==null)onAdd(name)else onRename(marker.id,name);add=false;editing=null},enabled=enabled&&name.isNotBlank()){Text("Salvar")}},dismissButton={TextButton(onClick={add=false;editing=null}){Text("Cancelar")}})
 removing?.let{mark->AlertDialog(onDismissRequest={removing=null},title={Text("Remover marcador?")},text={Text("Nenhum áudio será alterado.")},confirmButton={TextButton(onClick={onRemove(mark.id);removing=null},enabled=enabled){Text("Remover")}},dismissButton={TextButton(onClick={removing=null}){Text("Cancelar")}})}
}
