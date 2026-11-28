package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*
data class ChannelClipView(val name:String,val start:Int,val trimIn:Int,val trimOut:Int,val length:Int,val waveform:Waveform.Envelope?,val color:Color)
@Composable fun ChannelTimelinePreview(channel:String,clips:List<ChannelClipView>,cursor:Int,enabled:Boolean,onSeek:(Int)->Unit){
 val c=MaterialTheme.colorScheme;val span=15000
 var window by remember(channel){mutableIntStateOf(TimelineMath.followWindow(0,cursor,span))}
 var follow by remember(channel){mutableStateOf(true)}
 LaunchedEffect(cursor,follow){if(follow)window=TimelineMath.followWindow(window,cursor,span)}
 val win by rememberUpdatedState(window);val seek by rememberUpdatedState(onSeek)
 Column(Modifier.fillMaxWidth().background(StudioTimelineInk.background).padding(4.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){Text(channel+" · "+TimelineMath.clock(cursor),fontSize=10.sp,color=Color.White,modifier=Modifier.weight(1f),maxLines=1);TextButton(onClick={follow=true;window=TimelineMath.followWindow(window,cursor,span)},contentPadding=PaddingValues(0.dp),modifier=Modifier.height(24.dp)){Text("Seguir",fontSize=10.sp)}}
  Canvas(Modifier.fillMaxWidth().height(54.dp).pointerInput(enabled){if(enabled)detectTapGestures{pt->seek(TimelineMath.atX(pt.x,size.width.toFloat(),win,span));follow=true}}.pointerInput(channel){
   var origin=0;var delta=0f
   detectHorizontalDragGestures(onDragStart={origin=win;delta=0f;follow=false}){p,dx->p.consume();delta+=dx;window=TimelineMath.pan(origin,delta,size.width.toFloat(),span)}
  }){
   val w=size.width;val h=size.height
   for(t in TimelineMath.timeTicks(window,span))if(t.major)drawLine(Color(0xFF38444A),Offset((t.ms-window)*w/span,0f),Offset((t.ms-window)*w/span,h))
   val rows=clips.size.coerceIn(1,4);val rowH=h/rows
   for((index,clip) in clips.withIndex()){
    val x=(clip.start/48f-window)*w/span;val width=clip.length/48f*w/span;val row=index%rows
    val col=clip.waveform?.let{Waveform.viewport(it,clip.trimIn,clip.trimOut,x,width,ceil(w).toInt())}?:continue
    val mid=(row+.5f)*rowH;val amplitude=rowH*.45f;val path=Path();val end=col.high.lastIndex
    fun px(i:Int)=col.left+(col.right-col.left)*i/end.coerceAtLeast(1)
    path.moveTo(px(0),mid-col.high[0]*amplitude);for(i in 1..end)path.lineTo(px(i),mid-col.high[i]*amplitude);for(i in end downTo 0)path.lineTo(px(i),mid-col.low[i]*amplitude);path.close();drawPath(path,clip.color.copy(alpha=.85f))
   }
   val x=(cursor-window)*w/span;if(x in 0f..w)drawLine(Color.White,Offset(x,0f),Offset(x,h),1.5.dp.toPx())
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(TimelineMath.clock(window),fontSize=9.sp,color=Color.LightGray);Text(TimelineMath.clock(window+span),fontSize=9.sp,color=Color.LightGray)}
 }
}
