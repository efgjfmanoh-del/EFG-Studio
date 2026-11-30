package com.efg.studio
import androidx.compose.foundation.*
import kotlinx.coroutines.launch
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
@Composable private fun RackPan(value:Float,enabled:Boolean,change:(Float)->Unit){
 val c=MaterialTheme.colorScheme;val callback by rememberUpdatedState(change)
 fun at(x:Float,w:Float)=(x/w.coerceAtLeast(1f)*2f-1f).coerceIn(-1f,1f)
 Column(Modifier.fillMaxWidth().height(22.dp).semantics{contentDescription="Pan do canal";progressBarRangeInfo=ProgressBarRangeInfo(value,-1f..1f);if(enabled)setProgress{callback(it.coerceIn(-1f,1f));true}},horizontalAlignment=Alignment.CenterHorizontally){
  Text("PAN "+(value*100).roundToInt()+"%",fontSize=9.sp,lineHeight=10.sp,maxLines=1)
  Canvas(Modifier.fillMaxWidth().weight(1f).pointerInput(enabled){if(enabled)detectTapGestures(onDoubleTap={callback(0f)},onTap={callback(at(it.x,size.width.toFloat()))})}.pointerInput(enabled){if(enabled)detectDragGestures{p,_->p.consume();callback(at(p.position.x,size.width.toFloat()))}}){
   val y=size.height/2;val x=(value.coerceIn(-1f,1f)+1)*size.width/2
   drawLine(c.outline,Offset(0f,y),Offset(size.width,y),2.dp.toPx())
   drawLine(c.onSurfaceVariant,Offset(size.width/2,0f),Offset(size.width/2,size.height),1.dp.toPx())
   drawCircle(c.primary,3.dp.toPx(),Offset(x.coerceIn(3.dp.toPx(),(size.width-3.dp.toPx()).coerceAtLeast(3.dp.toPx())),y))
  }
 }
}
private fun rackDb(g:Float)=if(g<=.00001f)"−∞" else String.format(java.util.Locale.ROOT,"%.1f",20*log10(g))
@Composable fun MixRackPanel(state:MixRack.State,selected:Int,select:(Int)->Unit,meters:List<MixRack.Meter>,lanes:List<Pair<String,String>>,enabled:Boolean,modifier:Modifier=Modifier,change:(MixRack.State)->Unit,fx:(Int)->Unit,compact:Boolean=false,masterPeak:PeakMeter.Reading?=null,metersLive:Boolean=false,rackPeaks:List<PeakMeter.Reading> = emptyList(),channelPreview:(@Composable ()->Unit)?=null,inlineControls:Boolean=false){
 val c=MaterialTheme.colorScheme;val ch=state.channel(selected)
 var routeError by remember{mutableStateOf<String?>(null)}
 var routeTarget by remember{mutableIntStateOf(-1)}
 var details by remember{mutableStateOf(false)}
 var renameOpen by remember{mutableStateOf(false)}
 var rename by remember(selected,ch.name){mutableStateOf(ch.name)}
 val scroll=rememberScrollState()
 val scope=rememberCoroutineScope();val densityForJump=LocalDensity.current
 var channelPicker by remember{mutableStateOf(false)}
 val stripWidth=if(inlineControls)76.dp else if(compact)88.dp else 92.dp
 val gap=4.dp

 val colors=listOf(0L,0xFF33D69BL,0xFFF06A70L,0xFFE9B62FL,0xFF4FB0D8L,0xFFB49DF8L)
 fun edit(i:Int,f:(MixRack.Channel)->MixRack.Channel)=change(state.edit(i,f))
 fun route(to:Int,sc:Boolean){try{change(state.connect(selected,to,sc))}catch(e:IllegalArgumentException){routeError=e.message?:"Rota inválida"}}
 @Composable fun Strip(i:Int,dense:Boolean,faderHeight:androidx.compose.ui.unit.Dp){
  val b=state.channel(i);val tint=if(b.color==0L)c.primary else Color(b.color);val met=meters.getOrNull(i)
  val send=i in ch.sends;val side=b.sidechain==selected&&selected!=0
  key(i){Column(Modifier.width(stripWidth).background(c.surface,RoundedCornerShape(7.dp)).border(1.dp,if(selected==i)c.primary else c.outline,RoundedCornerShape(7.dp)).padding(3.dp),horizontalAlignment=Alignment.CenterHorizontally){
   Column(Modifier.fillMaxWidth().clickable{select(i)}.background(tint.copy(alpha=.16f),RoundedCornerShape(4.dp)).padding(3.dp),horizontalAlignment=Alignment.CenterHorizontally){
    Text(if(i==0)"M" else "%02d".format(i),color=tint,fontWeight=FontWeight.Bold,fontSize=if(dense)10.sp else 12.sp,lineHeight=if(dense)12.sp else 15.sp)
    Text(b.name,maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=10.sp,lineHeight=12.sp)
   }
   Text(rackDb(b.gain)+" dB",fontSize=10.sp,lineHeight=12.sp)
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){
    if(inlineControls){
     val peak=if(i==0)masterPeak else rackPeaks.getOrNull(i)
     Row(Modifier.width(27.dp).height(faderHeight),horizontalArrangement=Arrangement.spacedBy(2.dp)){
      SegmentedPeakBar(if(metersLive)peak?.left?:0f else 0f,peak?.held?:0f,Modifier.weight(1f).fillMaxHeight(),vertical=true,segments=12,alerted=peak?.alarm==true)
      SegmentedPeakBar(if(metersLive)peak?.right?:0f else 0f,peak?.held?:0f,Modifier.weight(1f).fillMaxHeight(),vertical=true,segments=12,alerted=peak?.alarm==true)
     }
    }else TrackPeakStrip(if(i==0)masterPeak else rackPeaks.getOrNull(i),metersLive,Modifier.width(44.dp).height(faderHeight+30.dp),floatStage=i!=0,expanded=true)
    RackFader(b.gain,enabled,{v->edit(i){it.copy(gain=v)}},height=faderHeight)
   }
   if(inlineControls){
    val peak=if(i==0)masterPeak else rackPeaks.getOrNull(i)
    Text((peak?.let{PeakMeter.label(if(metersLive)it.peak else it.held)}?:"—")+" dBFS",fontSize=9.sp,lineHeight=10.sp,maxLines=1,color=c.onSurfaceVariant)
    RackPan(b.pan,enabled){value->edit(i){it.copy(pan=value)}}
   }else Text("GR "+(met?.let{String.format(java.util.Locale.ROOT,"%.1f dB",it.gr)}?:"—"),fontSize=10.sp,lineHeight=12.sp,color=c.onSurfaceVariant,maxLines=1)
   Row{listOf("M","S").forEach{label->val active=if(label=="M")b.mute else b.solo;Box(Modifier.weight(1f).height(if(inlineControls)20.dp else if(dense)24.dp else if(compact)26.dp else 32.dp).padding(1.dp).background(if(active)c.primary.copy(alpha=.35f)else c.background,RoundedCornerShape(4.dp)).clickable(enabled=enabled&&(label=="M"||i!=0)){edit(i){if(label=="M")it.copy(mute=!it.mute)else it.copy(solo=!it.solo)}},contentAlignment=Alignment.Center){Text(label,fontSize=11.sp)}}}
   Box(Modifier.fillMaxWidth().height(if(inlineControls)18.dp else 24.dp).clickable(enabled=enabled){edit(i){it.copy(fxBypass=!it.fxBypass)}},contentAlignment=Alignment.Center){Text(if(b.fxBypass)"FX OFF" else "FX ON",fontSize=10.sp,color=if(b.fxBypass)c.onSurfaceVariant else c.primary)}
   @Composable fun Plugin(modifier:Modifier){Box(modifier.fillMaxWidth().height(if(inlineControls)22.dp else if(dense)28.dp else if(compact)24.dp else 30.dp).clickable{select(i);fx(i)},contentAlignment=Alignment.Center){Text(if(b.inserts.isEmpty())"+ Plugin" else "FX "+b.inserts.size+"  +",fontSize=10.sp,color=c.primary,maxLines=1)}}
   @Composable fun Route(modifier:Modifier){Box(modifier){
    Box(Modifier.fillMaxWidth().height(if(inlineControls)22.dp else if(dense)28.dp else if(compact)28.dp else 36.dp).clickable(enabled=enabled&&selected!=0&&i!=selected){routeTarget=i}.semantics{contentDescription=if(i==selected)"Origem selecionada" else "Conectar a "+b.name},contentAlignment=Alignment.Center){Text(if(i==selected)"↓" else "↑",fontSize=if(dense)20.sp else 24.sp,color=if(i==selected||send)c.primary else if(side)Color(0xFFB49DF8)else c.onSurfaceVariant)}
    DropdownMenu(routeTarget==i,{routeTarget=-1}){
     DropdownMenuItem(text={Text(if(send)"Remover envio" else "Rotear áudio")},onClick={routeTarget=-1;if(send)edit(selected){it.copy(sends=it.sends-i)}else route(i,false)})
     DropdownMenuItem(text={Text(if(side)"Remover sidechain" else "Sidechain")},onClick={routeTarget=-1;if(side)edit(i){it.copy(sidechain=null)}else route(i,true)})
     if(send)DropdownMenuItem(text={Text("Ajustar nível do envio")},onClick={routeTarget=-1;details=true})
     if(b.sidechain!=null&&!side)Text("Sidechain atual: "+state.channel(b.sidechain).name,modifier=Modifier.padding(8.dp),fontSize=11.sp)
    }
   }}
   if(dense||inlineControls)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Plugin(Modifier.weight(1.7f));Route(Modifier.weight(1f))}
   else{Plugin(Modifier.fillMaxWidth());Route(Modifier.fillMaxWidth())}
  }}
 }
 BoxWithConstraints(modifier.fillMaxWidth()){
  val dense=inlineControls||StudioLayoutPolicy.denseMixer(maxHeight.value)
  val faderHeight=(if(inlineControls)StudioLayoutPolicy.inlineFaderHeight(maxHeight.value) else StudioLayoutPolicy.mixerFaderHeight(maxHeight.value-(if(channelPreview!=null)80f else 24f),compact)).dp
  Column(Modifier.fillMaxWidth().then(if(inlineControls)Modifier else Modifier.verticalScroll(rememberScrollState())),verticalArrangement=Arrangement.spacedBy(3.dp)){
   Row(Modifier.fillMaxWidth().heightIn(min=if(inlineControls)22.dp else 32.dp),verticalAlignment=Alignment.CenterVertically){
    Text(if(selected==0)"MASTER" else "%02d · %s".format(selected,ch.name),fontSize=if(dense)12.sp else 15.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
    Box{Text("Canais ▾",fontSize=11.sp,color=c.primary,modifier=Modifier.clickable{channelPicker=true}.padding(6.dp));DropdownMenu(channelPicker,{channelPicker=false},modifier=Modifier.heightIn(max=320.dp)){state.channels.forEachIndexed{i,bus->DropdownMenuItem(text={Text((if(i==0)"M" else "%02d".format(i))+" · "+bus.name)},onClick={channelPicker=false;select(i);if(i>0){val offset=with(densityForJump){((stripWidth+gap)*(i-1).toFloat()).roundToPx()};scope.launch{scroll.animateScrollTo(offset.coerceIn(0,scroll.maxValue))}}})}}}
    Box(Modifier.height(if(inlineControls)22.dp else 32.dp).clickable{details=true}.padding(horizontal=7.dp),contentAlignment=Alignment.Center){Text("Detalhes",fontSize=11.sp,color=c.primary)}
    if(!dense)HelpDot("Roteamento","Selecione a origem e toque na seta de outro canal. Verde: envio de áudio. Roxo tracejado: sidechain.")
   }
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   val assigned=lanes.filter{state.assigned(it.first)==selected}.map{it.second}.distinct()
   Text(if(assigned.isEmpty())"Sem pistas diretas" else assigned.joinToString(" · "),fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f),color=c.onSurfaceVariant)
   Text("FX "+ch.inserts.size+" ›",fontSize=11.sp,color=c.primary,modifier=Modifier.clickable{fx(selected)}.padding(horizontal=5.dp,vertical=3.dp))
  }
  if(channelPreview!=null)channelPreview()
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(gap)){Strip(0,dense,faderHeight);Row(Modifier.weight(1f).horizontalScroll(scroll),horizontalArrangement=Arrangement.spacedBy(gap)){for(i in 1 until MixRack.COUNT)Strip(i,dense,faderHeight)}}
  val density=LocalDensity.current
  if(!dense)Canvas(Modifier.fillMaxWidth().height(26.dp)){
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
  }
 }
 if(details)AlertDialog(onDismissRequest={details=false},title={Text(ch.name+" · "+if(selected==0)"Master" else "Canal "+selected)},text={Column(Modifier.fillMaxWidth().heightIn(max=360.dp).verticalScroll(rememberScrollState())){
   Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={details=false;renameOpen=true},enabled=enabled){Text("Nome")};colors.forEach{hex->Box(Modifier.size(24.dp).padding(2.dp).background(if(hex==0L)c.primary else Color(hex),RoundedCornerShape(4.dp)).border(if(ch.color==hex)2.dp else 0.dp,c.onSurface,RoundedCornerShape(4.dp)).clickable(enabled=enabled){edit(selected){it.copy(color=hex)}})}}
   Row(verticalAlignment=Alignment.CenterVertically){FxKnob("Pan",ch.pan*100f,-100f..100f,"%",enabled){v->edit(selected){it.copy(pan=v/100f)}};Column(Modifier.weight(1f)){Text("Inserts "+ch.inserts.size+"/10",fontSize=12.sp);OutlinedButton(onClick={details=false;fx(selected)}){Text("Abrir cadeia FX",fontSize=11.sp)}}}
   if(selected!=0)for((to,level) in ch.sends.toSortedMap()){
    Row(verticalAlignment=Alignment.CenterVertically){Text("→ "+state.channel(to).name,modifier=Modifier.weight(1f),fontSize=11.sp);Text((level*100).roundToInt().toString()+"%",fontSize=10.sp);TextButton(onClick={edit(selected){it.copy(sends=it.sends-to)}},enabled=enabled){Text("×")}}
    FxKnob("Envio",level*100f,0f..100f,"%",enabled){v->edit(selected){it.copy(sends=it.sends+(to to v/100f))}}
   }
   ch.sidechain?.let{Text("Detector externo: "+state.channel(it).name,fontSize=11.sp,color=Color(0xFFB49DF8));FxKnob("Sidechain",ch.sidechainLevel*100f,0f..100f,"%",enabled){v->edit(selected){it.copy(sidechainLevel=v/100f)}}}
   if(selected!=0)Text("Destinos fora da tela: "+(ch.sends.keys.map{state.channel(it).name}+state.channels.filter{it.sidechain==selected}.map{"SC: "+it.name}).joinToString(" · "),fontSize=10.sp,color=c.onSurfaceVariant)
  }},confirmButton={TextButton(onClick={details=false}){Text("Fechar")}})
 if(renameOpen)AlertDialog(onDismissRequest={renameOpen=false},title={Text("Nome do canal")},text={OutlinedTextField(rename,{rename=it.take(40)},singleLine=true)},confirmButton={TextButton(onClick={if(rename.isNotBlank())edit(selected){it.copy(name=rename.trim())};renameOpen=false}){Text("Salvar")}})
 routeError?.let{error->AlertDialog(onDismissRequest={routeError=null},title={Text("Rota não aplicada")},text={Text(error)},confirmButton={TextButton(onClick={routeError=null}){Text("OK")}})}
}
