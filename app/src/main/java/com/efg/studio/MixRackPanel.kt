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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

@Composable private fun RackFader(value:Float,enabled:Boolean,change:(Float)->Unit,height: androidx.compose.ui.unit.Dp=148.dp){
 val c=MaterialTheme.colorScheme;val callback by rememberUpdatedState(change)
 fun at(y:Float,h:Float)=((1-y/h.coerceAtLeast(1f))*2f).coerceIn(0f,2f)
 Canvas(Modifier.width(34.dp).height(height).semantics{contentDescription="Fader de volume";progressBarRangeInfo=ProgressBarRangeInfo(value,0f..2f);if(enabled)setProgress{callback(it.coerceIn(0f,2f));true}}
  .pointerInput(enabled){if(enabled)detectTapGestures{callback(at(it.y,size.height.toFloat()))}}
  .pointerInput(enabled){if(enabled)detectDragGestures{p,_->p.consume();callback(at(p.position.y,size.height.toFloat()))}}){
   val x=size.width/2;val y=(1-value.coerceIn(0f,2f)/2)*size.height
   drawLine(c.outline,Offset(x,0f),Offset(x,size.height),4.dp.toPx())
   drawLine(c.primary,Offset(x,y),Offset(x,size.height),4.dp.toPx())
   val top=(y-8.dp.toPx()).coerceIn(0f,(size.height-16.dp.toPx()).coerceAtLeast(0f))
   drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFE5EBED),Color(0xFF829097),Color(0xFFC4CED3)),startY=top,endY=top+16.dp.toPx()),Offset(x-12.dp.toPx(),top),Size(24.dp.toPx(),16.dp.toPx()),androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
   drawLine(Color(0xFF38454B),Offset(x-8.dp.toPx(),top+8.dp.toPx()),Offset(x+8.dp.toPx(),top+8.dp.toPx()),1.dp.toPx())
  }
}
private fun rackDb(g:Float)=if(g<=.00001f)"−∞" else String.format(java.util.Locale.ROOT,"%.1f",20*log10(g))
@Composable private fun RackMeter(m:MixRack.Meter?,modifier:Modifier=Modifier,height:androidx.compose.ui.unit.Dp=148.dp){
 val c=MaterialTheme.colorScheme
 Canvas(modifier.width(14.dp).height(height)){
  for((i,v) in listOf(m?.peakL?:0f,m?.peakR?:0f).withIndex()){
   val d=if(v<=0f)-60f else (20*log10(v)).coerceIn(-60f,0f);val h=size.height*(d+60)/60
   val w=size.width*.39f;val x=i*size.width*.55f
   drawRoundRect(Color(0xFF20252A),Offset(x,0f),Size(w,size.height),androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()));if(h>0f)drawRoundRect(if(v>=1f)c.error else c.primary,Offset(x,size.height-h),Size(w,h),androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()))
  }
 }
}
@Composable fun MixRackPanel(state:MixRack.State,selected:Int,select:(Int)->Unit,meters:List<MixRack.Meter>,lanes:List<Pair<String,String>>,enabled:Boolean,modifier:Modifier=Modifier,change:(MixRack.State)->Unit,fx:(Int)->Unit,compact:Boolean=false,masterPeak:PeakMeter.Reading?=null,metersLive:Boolean=false){
 val c=MaterialTheme.colorScheme;val ch=state.channel(selected)
 var routeError by remember{mutableStateOf<String?>(null)}
 var routeTarget by remember{mutableIntStateOf(-1)}
 var details by remember{mutableStateOf(!compact)}
 var renameOpen by remember{mutableStateOf(false)}
 var rename by remember(selected,ch.name){mutableStateOf(ch.name)}
 val scroll=rememberScrollState()
 val stripWidth=if(compact)78.dp else 84.dp
 val gap=4.dp
 val faderHeight=if(compact)64.dp else 108.dp
 val colors=listOf(0L,0xFF33D69BL,0xFFF06A70L,0xFFE9B62FL,0xFF4FB0D8L,0xFFB49DF8L)
 fun edit(i:Int,f:(MixRack.Channel)->MixRack.Channel)=change(state.edit(i,f))
 fun route(to:Int,sc:Boolean){try{change(state.connect(selected,to,sc))}catch(e:IllegalArgumentException){routeError=e.message?:"Rota inválida"}}
 @Composable fun Strip(i:Int){
  val b=state.channel(i);val tint=if(b.color==0L)c.primary else Color(b.color);val met=meters.getOrNull(i)
  val send=i in ch.sends;val side=b.sidechain==selected&&selected!=0
  key(i){Column(Modifier.width(stripWidth).background(c.surface,RoundedCornerShape(7.dp)).border(1.dp,if(selected==i)c.primary else c.outline,RoundedCornerShape(7.dp)).padding(3.dp),horizontalAlignment=Alignment.CenterHorizontally){
   Column(Modifier.fillMaxWidth().clickable{select(i)}.background(tint.copy(alpha=.16f),RoundedCornerShape(4.dp)).padding(3.dp),horizontalAlignment=Alignment.CenterHorizontally){
    Text(if(i==0)"M" else "%02d".format(i),color=tint,fontWeight=FontWeight.Bold,fontSize=12.sp)
    Text(b.name,maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=10.sp)
   }
   Text(rackDb(b.gain)+" dB",fontSize=10.sp)
   Row(verticalAlignment=Alignment.CenterVertically){if(i==0)TrackPeakStrip(masterPeak,metersLive,Modifier.width(36.dp).height(faderHeight+24.dp),floatStage=false)else RackMeter(met,height=faderHeight);RackFader(b.gain,enabled,{v->edit(i){it.copy(gain=v)}},height=faderHeight)}
   Text("GR "+(met?.let{String.format(java.util.Locale.ROOT,"%.1f",it.gr)}?:"—"),fontSize=9.sp,color=c.onSurfaceVariant)
   Row{listOf("M","S").forEach{label->val active=if(label=="M")b.mute else b.solo;Box(Modifier.weight(1f).height(if(compact)26.dp else 32.dp).padding(1.dp).background(if(active)c.primary.copy(alpha=.35f)else c.background,RoundedCornerShape(4.dp)).clickable(enabled=enabled&&(label=="M"||i!=0)){edit(i){if(label=="M")it.copy(mute=!it.mute)else it.copy(solo=!it.solo)}},contentAlignment=Alignment.Center){Text(label,fontSize=11.sp)}}}
   Box(Modifier.fillMaxWidth().height(if(compact)24.dp else 30.dp).clickable{select(i);fx(i)},contentAlignment=Alignment.Center){Text(if(b.inserts.isEmpty())"+ Plugin" else "FX "+b.inserts.size+"  +",fontSize=10.sp,color=c.primary,maxLines=1)}
   Box{
    Box(Modifier.fillMaxWidth().height(if(compact)28.dp else 36.dp).clickable(enabled=enabled&&selected!=0&&i!=selected){routeTarget=i}.semantics{contentDescription=if(i==selected)"Origem selecionada" else "Conectar a "+b.name},contentAlignment=Alignment.Center){Text(if(i==selected)"↓" else "↑",fontSize=24.sp,color=if(i==selected||send)c.primary else if(side)Color(0xFFB49DF8)else c.onSurfaceVariant)}
    DropdownMenu(routeTarget==i,{routeTarget=-1}){
     DropdownMenuItem(text={Text(if(send)"Remover envio" else "Rotear áudio")},onClick={routeTarget=-1;if(send)edit(selected){it.copy(sends=it.sends-i)}else route(i,false)})
     DropdownMenuItem(text={Text(if(side)"Remover sidechain" else "Sidechain")},onClick={routeTarget=-1;if(side)edit(i){it.copy(sidechain=null)}else route(i,true)})
     if(send)DropdownMenuItem(text={Text("Ajustar nível do envio")},onClick={routeTarget=-1;details=true})
     if(b.sidechain!=null&&!side)Text("Sidechain atual: "+state.channel(b.sidechain).name,modifier=Modifier.padding(8.dp),fontSize=11.sp)
    }
   }
  }}
 }
 Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
  if(!compact)Row(verticalAlignment=Alignment.CenterVertically){Text("Mix · Master + 16",fontSize=16.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));HelpDot("Roteamento","Selecione a origem e toque na seta de outro canal. Verde: envio de áudio. Roxo tracejado: sidechain.")}
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(gap)){Strip(0);Row(Modifier.weight(1f).horizontalScroll(scroll),horizontalArrangement=Arrangement.spacedBy(gap)){for(i in 1 until MixRack.COUNT)Strip(i)}}
  val density=LocalDensity.current
  Canvas(Modifier.fillMaxWidth().height(26.dp)){
   val w=with(density){stripWidth.toPx()};val step=w+with(density){gap.toPx()}
   fun pos(i:Int)=if(i==0)w/2 else step*i+w/2-scroll.value
   fun line(to:Int,side:Boolean){
    val a=pos(selected);val b=pos(to)
    if(selected>0&&a<step||to>0&&b<step||a>size.width||b>size.width)return
    val p=Path();p.moveTo(a,0f);p.cubicTo(a,size.height,b,size.height,b,0f)
    val ink=if(side)Color(0xFFB49DF8)else Color(0xFF33D69B)
    drawPath(p,ink,style=Stroke(1.6.dp.toPx(),pathEffect=if(side)PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(),3.dp.toPx()))else null))
    drawCircle(ink,2.8.dp.toPx(),Offset(a,1f));drawCircle(ink,2.8.dp.toPx(),Offset(b,1f))
   }
   if(selected!=0){ch.sends.keys.forEach{line(it,false)};state.channels.indices.filter{state.channel(it).sidechain==selected}.forEach{line(it,true)}}
  }
  Row(verticalAlignment=Alignment.CenterVertically){Text(ch.name+" · "+if(selected==0)"Master" else "Canal "+selected,fontSize=12.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));TextButton(onClick={details=!details},contentPadding=PaddingValues(horizontal=4.dp)){Text(if(details)"Recolher" else "Detalhes",fontSize=11.sp)}}
  if(details){
   Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={renameOpen=true},enabled=enabled){Text("Nome")};colors.forEach{hex->Box(Modifier.size(24.dp).padding(2.dp).background(if(hex==0L)c.primary else Color(hex),RoundedCornerShape(4.dp)).border(if(ch.color==hex)2.dp else 0.dp,c.onSurface,RoundedCornerShape(4.dp)).clickable(enabled=enabled){edit(selected){it.copy(color=hex)}})}}
   Row(verticalAlignment=Alignment.CenterVertically){FxKnob("Pan",ch.pan,-1f..1f,"",enabled){v->edit(selected){it.copy(pan=v)}};Column(Modifier.weight(1f)){Text("Inserts "+ch.inserts.size+"/10",fontSize=12.sp);OutlinedButton(onClick={fx(selected)}){Text("Abrir cadeia FX",fontSize=11.sp)}}}
   if(selected!=0)for((to,level) in ch.sends.toSortedMap()){
    Row(verticalAlignment=Alignment.CenterVertically){Text("→ "+state.channel(to).name,modifier=Modifier.weight(1f),fontSize=11.sp);Text(rackDb(level)+" dB",fontSize=10.sp);TextButton(onClick={edit(selected){it.copy(sends=it.sends-to)}},enabled=enabled){Text("×")}}
    Slider(level,{v->edit(selected){it.copy(sends=it.sends+(to to v))}},enabled=enabled,modifier=Modifier.height(32.dp))
   }
   ch.sidechain?.let{Text("Detector externo: "+state.channel(it).name,fontSize=11.sp,color=Color(0xFFB49DF8))}
   if(selected!=0)Text("Destinos fora da tela: "+(ch.sends.keys.map{state.channel(it).name}+state.channels.filter{it.sidechain==selected}.map{"SC: "+it.name}).joinToString(" · "),fontSize=10.sp,color=c.onSurfaceVariant)
  }
 }
 if(renameOpen)AlertDialog(onDismissRequest={renameOpen=false},title={Text("Nome do canal")},text={OutlinedTextField(rename,{rename=it.take(40)},singleLine=true)},confirmButton={TextButton(onClick={if(rename.isNotBlank())edit(selected){it.copy(name=rename.trim())};renameOpen=false}){Text("Salvar")}})
 routeError?.let{error->AlertDialog(onDismissRequest={routeError=null},title={Text("Rota não aplicada")},text={Text(error)},confirmButton={TextButton(onClick={routeError=null}){Text("OK")}})}
}
