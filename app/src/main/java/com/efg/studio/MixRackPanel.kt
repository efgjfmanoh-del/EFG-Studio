package com.efg.studio
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

@Composable private fun RackFader(value:Float,enabled:Boolean,change:(Float)->Unit){
 val c=MaterialTheme.colorScheme;val callback by rememberUpdatedState(change)
 fun at(y:Float,h:Float)=((1-y/h.coerceAtLeast(1f))*2f).coerceIn(0f,2f)
 Canvas(Modifier.width(40.dp).height(148.dp).semantics{contentDescription="Fader de volume";progressBarRangeInfo=ProgressBarRangeInfo(value,0f..2f);if(enabled)setProgress{callback(it.coerceIn(0f,2f));true}}
  .pointerInput(enabled){if(enabled)detectTapGestures{callback(at(it.y,size.height.toFloat()))}}
  .pointerInput(enabled){if(enabled)detectDragGestures{p,_->p.consume();callback(at(p.position.y,size.height.toFloat()))}}){
   val x=size.width/2;val y=(1-value.coerceIn(0f,2f)/2)*size.height
   drawLine(c.outline,Offset(x,0f),Offset(x,size.height),4.dp.toPx())
   drawLine(c.primary,Offset(x,y),Offset(x,size.height),4.dp.toPx())
   drawRoundRect(c.onSurface,Offset(x-12.dp.toPx(),(y-8.dp.toPx()).coerceIn(0f,(size.height-16.dp.toPx()).coerceAtLeast(0f))),Size(24.dp.toPx(),16.dp.toPx()),androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
  }
}
private fun rackDb(g:Float)=if(g<=.00001f)"−∞" else String.format(java.util.Locale.ROOT,"%.1f",20*log10(g))
@Composable private fun RackMeter(m:MixRack.Meter?,modifier:Modifier=Modifier){
 val c=MaterialTheme.colorScheme
 Canvas(modifier.width(16.dp).height(148.dp)){
  for((i,v) in listOf(m?.peakL?:0f,m?.peakR?:0f).withIndex()){
   val d=if(v<=0f)-60f else (20*log10(v)).coerceIn(-60f,0f);val h=size.height*(d+60)/60
   val w=size.width*.39f;val x=i*size.width*.55f
   drawRect(c.background,Offset(x,0f),Size(w,size.height));drawRect(if(v>=1f)c.error else c.primary,Offset(x,size.height-h),Size(w,h))
  }
 }
}
@Composable fun MixRackPanel(state:MixRack.State,selected:Int,select:(Int)->Unit,meters:List<MixRack.Meter>,lanes:List<Pair<String,String>>,enabled:Boolean,modifier:Modifier=Modifier,change:(MixRack.State)->Unit,fx:(Int)->Unit,compact:Boolean=false){
 val c=MaterialTheme.colorScheme;val ch=state.channel(selected)
 var dockTab by remember{mutableStateOf("Canais")}
 var routesOpen by remember{mutableStateOf(true)};var tracksOpen by remember{mutableStateOf(false)}
 var rename by remember(selected){mutableStateOf(ch.name)}
 var destination by remember(selected){mutableStateOf("")}
 val colors=listOf(0L,0xFF33D69BL,0xFFF06A70L,0xFFE9B62FL,0xFF4FB0D8L,0xFFB49DF8L)
 fun edit(i:Int,f:(MixRack.Channel)->MixRack.Channel)=change(state.edit(i,f))
 @Composable fun Strip(i:Int){val b=state.channel(i);val tint=if(b.color==0L)c.primary else Color(b.color);val met=meters.getOrNull(i)
    key(i){Column(Modifier.width(80.dp).background(c.surface,RoundedCornerShape(8.dp)).border(1.dp,if(selected==i)c.primary else c.outline,RoundedCornerShape(8.dp)).padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally){
     Column(Modifier.fillMaxWidth().clickable{select(i)}.background(tint.copy(alpha=.2f),RoundedCornerShape(4.dp)).padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally){
      Text(if(i==0)"M" else "%02d".format(i),color=tint,fontWeight=FontWeight.Bold,fontSize=13.sp);Text(b.name,maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=11.sp)
     }
     Text(rackDb(b.gain)+" dB",fontSize=10.sp)
     Row(verticalAlignment=Alignment.CenterVertically){RackMeter(met);RackFader(b.gain,enabled){v->edit(i){it.copy(gain=v)}}}
     Text("GR "+(met?.let{String.format(java.util.Locale.ROOT,"%.1f",it.gr)}?:"—"),fontSize=10.sp,color=c.primary)
     Row{TextButton(onClick={edit(i){it.copy(mute=!it.mute)}},enabled=enabled,contentPadding=PaddingValues(0.dp),modifier=Modifier.weight(1f)){Text("M",color=if(b.mute)c.error else c.onSurface)};TextButton(onClick={edit(i){it.copy(solo=!it.solo)}},enabled=enabled&&i!=0,contentPadding=PaddingValues(0.dp),modifier=Modifier.weight(1f)){Text("S",color=if(b.solo)c.primary else c.onSurface)}}
     OutlinedButton(onClick={select(i);fx(i)},contentPadding=PaddingValues(0.dp),modifier=Modifier.fillMaxWidth()){Text("FX "+b.inserts.size,fontSize=11.sp)}
    }}
 }
 Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
  if(!compact){Row(verticalAlignment=Alignment.CenterVertically){Text("Mesa de mixagem",fontSize=19.sp,fontWeight=FontWeight.Bold);HelpDot("Roteamento","Associe pistas a canais. Sends pós-fader transportam áudio; sidechain alimenta o detector do compressor sem misturar o sinal. Ciclos são bloqueados.")}
  Text("Master + 16 canais · 10 inserts por canal",fontSize=11.sp,color=c.onSurfaceVariant)}
  if(compact){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){listOf("Canais","Sends","Roteamento").forEach{tab->FilterChip(selected=dockTab==tab,onClick={dockTab=tab},label={Text(tab,fontSize=11.sp)},modifier=Modifier.weight(1f))}}}
  if(!compact||dockTab=="Canais"){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
   Strip(0)
   Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
    for(i in 1 until MixRack.COUNT)Strip(i)
   }
  }
  }
  if(!compact||dockTab=="Canais")Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=c.surface)){
   Column(Modifier.padding(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
    Text(ch.name+" · canal "+selected,fontWeight=FontWeight.Bold)
    OutlinedTextField(rename,{rename=it.take(40)},label={Text("Nome / grupo")},singleLine=true,modifier=Modifier.fillMaxWidth(),enabled=enabled)
    TextButton(onClick={edit(selected){it.copy(name=rename.trim())}},enabled=enabled&&rename.isNotBlank()){Text("Salvar nome")}
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){colors.forEach{hex->Box(Modifier.size(30.dp).background(if(hex==0L)c.primary else Color(hex),RoundedCornerShape(5.dp)).border(if(ch.color==hex)3.dp else 1.dp,c.onSurface,RoundedCornerShape(5.dp)).clickable(enabled=enabled){edit(selected){it.copy(color=hex)}}.semantics{contentDescription="Cor do canal"})}}
    Row(verticalAlignment=Alignment.CenterVertically){FxKnob("Pan",ch.pan,-1f..1f,"",enabled){v->edit(selected){it.copy(pan=v)}};Column(Modifier.weight(1f)){Text("Peak L / R: "+(meters.getOrNull(selected)?.let{rackDb(it.peakL)+" / "+rackDb(it.peakR)}?:"—")+" dBFS",fontSize=11.sp);Text("Inserts "+ch.inserts.size+"/10");OutlinedButton(onClick={fx(selected)}){Text("Abrir cadeia FX")}}}
    ch.inserts.forEachIndexed{i,s->TextButton(onClick={fx(selected)},modifier=Modifier.fillMaxWidth()){Text((i+1).toString()+". "+s.kind.label+if(s.enabled)"" else " · bypass",fontSize=12.sp)}}
   }
  }
  if(!compact)TextButton(onClick={routesOpen=!routesOpen}){Text(if(routesOpen)"▾ Roteamento" else "› Roteamento")}
  if((!compact&&routesOpen)||(compact&&dockTab!="Canais")){
   if(compact){ProjectChoice("Canal selecionado",selected.toString(),state.channels.indices.map{it.toString() to state.channel(it).name},true){v->v.toIntOrNull()?.let(select)}}
   if(selected==0)Text("Master: saída final. Não envia áudio de volta aos canais.",fontSize=12.sp)
   else{
    Text("Sends pós-fader",fontWeight=FontWeight.Bold)
    Text(ch.name+" → "+if(ch.sends.isEmpty())"sem saída audível" else ch.sends.keys.sorted().joinToString(" · "){state.channel(it).name},fontSize=11.sp,color=c.primary)
    for((to,level) in ch.sends.toSortedMap()){
     Row(verticalAlignment=Alignment.CenterVertically){Text("→ "+state.channel(to).name,modifier=Modifier.weight(1f));TextButton(onClick={edit(selected){it.copy(sends=it.sends-to)}},enabled=enabled){Text("Remover")}}
     Slider(level,{v->edit(selected){it.copy(sends=it.sends+(to to v))}},enabled=enabled)
    }
    ProjectChoice("Adicionar destino",destination,listOf("" to "Selecione canal")+state.channels.indices.filter{it!=selected&&it !in ch.sends}.map{it.toString() to state.channel(it).name},enabled){v->destination=v;v.toIntOrNull()?.let{to->edit(selected){it.copy(sends=it.sends+(to to 1f))};destination=""}}
   }
   if(!compact||dockTab=="Roteamento")ProjectChoice("Sidechain do compressor",ch.sidechain?.toString().orEmpty(),listOf("" to "Interno")+ (1 until MixRack.COUNT).filter{it!=selected}.map{it.toString() to state.channel(it).name},enabled){v->edit(selected){it.copy(sidechain=v.toIntOrNull())}}
   Text("Para retorno de reverb/delay, ajuste Mix do plugin a 100% e regule o send. Para grupo, remova o envio direto ao Master.",fontSize=11.sp,color=c.onSurfaceVariant)
  }
  if(!compact||dockTab=="Roteamento")TextButton(onClick={tracksOpen=!tracksOpen}){Text(if(tracksOpen)"▾ Vincular pistas" else "› Vincular pistas")}
  if(tracksOpen&&(!compact||dockTab=="Roteamento"))lanes.forEach{(id,name)->ProjectChoice(name,state.assigned(id).toString(),state.channels.indices.map{it.toString() to state.channel(it).name},enabled){v->v.toIntOrNull()?.let{change(state.assign(id,it))}}}
 }
}
