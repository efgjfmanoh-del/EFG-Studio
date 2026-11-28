package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun GlobalPlayhead(modifier:Modifier=Modifier,header:Dp=76.dp,anchor:Float=TimelineMath.ANCHOR){
 val tint=Color(0xFFF2F5F7)
 Canvas(modifier){
  val left=header.toPx();val x=left+(size.width-left).coerceAtLeast(0f)*anchor;val tip=5.dp.toPx()
  drawLine(tint,Offset(x,tip),Offset(x,(size.height-tip).coerceAtLeast(tip)),1.5.dp.toPx())
  drawPath(Path().apply{moveTo(x-tip,0f);lineTo(x+tip,0f);lineTo(x,tip*1.6f);close()},tint)
  drawCircle(tint,2.dp.toPx(),Offset(x,(size.height-tip).coerceAtLeast(tip)))
 }
}
@Composable private fun ScrubLayer(cursor:Int,window:Int,span:Int,enabled:Boolean,modifier:Modifier,onSeek:(Int)->Unit){
 val cur by rememberUpdatedState(cursor);val win by rememberUpdatedState(window);val range by rememberUpdatedState(span);val seek by rememberUpdatedState(onSeek)
 Box(modifier.pointerInput(enabled){if(enabled)detectTapGestures{p->seek(TimelineMath.atX(p.x,size.width.toFloat(),win,range))}}
  .pointerInput(enabled){if(enabled){var delta=0f;var origin=0;var width=1f;var n=1
   detectHorizontalDragGestures(onDragStart={origin=cur;delta=0f;width=size.width.toFloat();n=range}){c,dx->c.consume();delta+=dx;seek(TimelineMath.pan(origin,delta,width,n))}
  }})
}
@Composable fun TimelineScrubArea(cursor:Int,window:Int,span:Int,enabled:Boolean,modifier:Modifier=Modifier,onSeek:(Int)->Unit){
 ScrubLayer(cursor,window,span,enabled,modifier,onSeek)
}
@Composable fun TimelineRuler(window:Int,span:Int,cursor:Int,enabled:Boolean,modifier:Modifier=Modifier,onSeek:(Int)->Unit){
 val c=MaterialTheme.colorScheme
 Box(modifier.background(StudioTimelineInk.ruler,RoundedCornerShape(6.dp))){
  Canvas(Modifier.fillMaxSize()){
   for(i in 0..40){val x=size.width*i/40;val ms=window+span*i/40
    if(ms>=0)drawLine(StudioTimelineInk.muted,Offset(x,size.height-if(i%10==0)12.dp.toPx()else 5.dp.toPx()),Offset(x,size.height),1.dp.toPx())
   }
  }
  Row(Modifier.fillMaxWidth().padding(horizontal=2.dp,vertical=3.dp),horizontalArrangement=Arrangement.SpaceBetween){
   for(i in 0..4){val ms=window+span*i/4;Text(if(ms<0)"" else String.format(java.util.Locale.ROOT,"%02d:%02d",ms/60000,ms/1000%60),fontSize=9.sp,color=StudioTimelineInk.muted)}
  }
  ScrubLayer(cursor,window,span,enabled,Modifier.matchParentSize(),onSeek)
 }
}
@Composable fun ClipActions(modifier:Modifier=Modifier,canEdit:Boolean,canCut:Boolean,canCopy:Boolean,onCut:()->Unit,onCopy:()->Unit,onRemove:()->Unit,onRename:()->Unit,onClose:()->Unit){
 var menu by remember{mutableStateOf(false)}
 Row(modifier.background(MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(7.dp)).horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
  TextButton(onClick=onCut,enabled=canCut,contentPadding=PaddingValues(horizontal=6.dp)){Text("✂ Cortar",fontSize=11.sp)}
  TextButton(onClick=onCopy,enabled=canCopy,contentPadding=PaddingValues(horizontal=6.dp)){Text("Duplicar",fontSize=11.sp)}
  Box{
   TextButton(onClick={menu=true},enabled=canEdit,contentPadding=PaddingValues(horizontal=6.dp)){Text("⋮")}
   DropdownMenu(menu,{menu=false}){DropdownMenuItem(text={Text("Renomear")},onClick={menu=false;onRename()});DropdownMenuItem(text={Text("Remover clipe")},onClick={menu=false;onRemove()})}
  }
  TextButton(onClick=onClose,contentPadding=PaddingValues(horizontal=6.dp)){Text("×")}
 }
}

/** Neutral work surface remains the same across application themes. */
object StudioTimelineInk {
 val background=Color(0xFF20252A)
 val ruler=Color(0xFF292F35)
 val grid=Color(0xFF394149)
 val muted=Color(0xFFB8C0C8)
 val text=Color(0xFFF2F5F7)
}
/** Parent observes Initial pass; two pointers own the gesture until all lift.
 * No seek, trim or move is triggered by the pinch itself. */
@Composable fun Modifier.timelinePinch(onScale:(Float)->Unit):Modifier{
 val scale by rememberUpdatedState(onScale)
 return pointerInput(Unit){
  awaitEachGesture {
   var pinching=false
   do {
    val event=awaitPointerEvent(PointerEventPass.Initial)
    if(event.changes.count{it.pressed}>=2)pinching=true
    if(pinching){
     if(event.changes.count{it.pressed&&it.previousPressed}>=2){
      val factor=event.calculateZoom()
      if(factor.isFinite()&&factor>0f&&factor!=1f)scale(factor)
     }
     event.changes.forEach{it.consume()}
    }
   }while(event.changes.any{it.pressed})
  }
 }
}
@Composable fun StudioMetaBar(clock:String,bpm:Int,key:String,zoom:Float,project:String,onMusic:()->Unit,onZoom:(Float)->Unit){
 val c=MaterialTheme.colorScheme
 val shape=RoundedCornerShape(12.dp)
 Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)){
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
   Text(clock,fontWeight=FontWeight.Bold,fontSize=15.sp,maxLines=1,modifier=Modifier.weight(1f))
   listOf("BPM $bpm","Tom "+TimelineMath.keyLabel(key)).forEach{label->
    Box(Modifier.border(1.dp,c.outline,shape).background(c.surface,shape).clickable(onClick=onMusic).padding(horizontal=8.dp,vertical=8.dp),contentAlignment=Alignment.Center){Text(label,fontSize=11.sp,maxLines=1,color=c.onSurface)}
   }
   Row(Modifier.border(1.dp,c.outline,shape).background(c.surface,shape),verticalAlignment=Alignment.CenterVertically){
    Box(Modifier.size(30.dp,36.dp).clickable{onZoom(1f/1.5f)}.semantics{contentDescription="Diminuir zoom"},contentAlignment=Alignment.Center){Text("−",color=c.primary,fontSize=18.sp)}
    Text(String.format(java.util.Locale.ROOT,"%.1f×",zoom),fontSize=10.sp)
    Box(Modifier.size(30.dp,36.dp).clickable{onZoom(1.5f)}.semantics{contentDescription="Aumentar zoom"},contentAlignment=Alignment.Center){Text("+",color=c.primary,fontSize=18.sp)}
   }
  }
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   Text("Zoom: dois dedos",fontSize=10.sp,color=c.onSurfaceVariant,modifier=Modifier.weight(1f))
   Text(project,fontSize=10.sp,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
  }
 }
}
@Composable fun StudioTrackHeader(index:Int,name:String,kind:String,tint:Color,selected:Boolean,muted:Boolean,solo:Boolean,enabled:Boolean,onSelect:()->Unit,onMute:()->Unit,onSolo:()->Unit){
 val c=MaterialTheme.colorScheme
 val shape=RoundedCornerShape(7.dp)
 Row(Modifier.width(104.dp).fillMaxHeight().background(c.surface,shape).border(1.dp,if(selected)tint else c.outline,shape).padding(3.dp),verticalAlignment=Alignment.CenterVertically){
  Box(Modifier.width(3.dp).fillMaxHeight().background(tint,RoundedCornerShape(3.dp)))
  Spacer(Modifier.width(3.dp))
  Canvas(Modifier.size(15.dp)){
   if(kind=="mic"){
    drawRoundRect(tint,Offset(size.width*.34f,0f),androidx.compose.ui.geometry.Size(size.width*.32f,size.height*.58f),androidx.compose.ui.geometry.CornerRadius(size.width*.16f))
    drawArc(tint,0f,180f,false,Offset(size.width*.16f,size.height*.23f),androidx.compose.ui.geometry.Size(size.width*.68f,size.height*.52f),style=androidx.compose.ui.graphics.drawscope.Stroke(1.4.dp.toPx()))
    drawLine(tint,Offset(size.width*.5f,size.height*.75f),Offset(size.width*.5f,size.height),1.3.dp.toPx())
   }else for(i in 0..4){val h=size.height*listOf(.35f,.65f,1f,.65f,.35f)[i];val x=size.width*(i+.5f)/5;drawLine(tint,Offset(x,(size.height-h)/2),Offset(x,(size.height+h)/2),1.6.dp.toPx(),androidx.compose.ui.graphics.StrokeCap.Round)}
  }
  Spacer(Modifier.width(3.dp))
  Column(Modifier.weight(1f)){
   Column(Modifier.fillMaxWidth().clickable(onClick=onSelect)){
    Text(String.format(java.util.Locale.ROOT,"%02d",index),fontSize=9.sp,color=tint,fontWeight=FontWeight.Bold)
    Text(name,fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis,color=c.onSurface)
   }
   Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){
    listOf(Triple("M",muted,onMute),Triple("S",solo,onSolo)).forEach{(label,on,action)->
     Box(Modifier.weight(1f).height(25.dp).background(if(on)tint.copy(alpha=.45f)else c.background, RoundedCornerShape(5.dp)).border(1.dp,c.outline,RoundedCornerShape(5.dp)).clickable(enabled=enabled,onClick=action).semantics{contentDescription=if(label=="M")"Mute $name" else "Solo $name";stateDescription=if(on)"Ativo" else "Desligado"},contentAlignment=Alignment.Center){Text(label,fontSize=11.sp,color=c.onSurface)}
    }
   }
  }
 }
}
