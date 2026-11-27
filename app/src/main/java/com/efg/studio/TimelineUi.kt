package com.efg.studio
import androidx.compose.foundation.Canvas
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
 val tint=MaterialTheme.colorScheme.onSurface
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
 Box(modifier.background(c.surface,RoundedCornerShape(4.dp))){
  Canvas(Modifier.fillMaxSize()){
   for(i in 0..40){val x=size.width*i/40;val ms=window+span*i/40
    if(ms>=0)drawLine(c.onSurfaceVariant,Offset(x,size.height-if(i%10==0)12.dp.toPx()else 5.dp.toPx()),Offset(x,size.height),1.dp.toPx())
   }
  }
  Row(Modifier.fillMaxWidth().padding(horizontal=2.dp,vertical=3.dp),horizontalArrangement=Arrangement.SpaceBetween){
   for(i in 0..4){val ms=window+span*i/4;Text(if(ms<0)"" else String.format(java.util.Locale.ROOT,"%02d:%02d",ms/60000,ms/1000%60),fontSize=9.sp,color=c.onSurfaceVariant)}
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
