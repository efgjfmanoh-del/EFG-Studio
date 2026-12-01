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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun ReturnPointLine(modifier:Modifier,header:Dp,fraction:Float){
 Canvas(modifier){if(fraction !in 0f..1f)return@Canvas;val x=TimelineMath.surfaceAnchorX(size.width,header.toPx(),fraction);val ink=Color(0xFFFFCE70);drawLine(ink,Offset(x,0f),Offset(x,size.height),1.4.dp.toPx(),pathEffect=androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(),4.dp.toPx())));drawCircle(ink,3.dp.toPx(),Offset(x,4.dp.toPx()))}
}
@Composable fun GlobalPlayhead(modifier:Modifier=Modifier,header:Dp=76.dp,anchor:Float=TimelineMath.ANCHOR){
 val tint=Color(0xFFF2F5F7)
 Canvas(modifier){
  if(anchor !in 0f..1f)return@Canvas
  val x=TimelineMath.surfaceAnchorX(size.width,header.toPx(),anchor);val tip=5.dp.toPx()
  drawLine(tint,Offset(x,tip),Offset(x,(size.height-tip).coerceAtLeast(tip)),1.5.dp.toPx())
  drawPath(Path().apply{moveTo(x-tip,0f);lineTo(x+tip,0f);lineTo(x,tip*1.6f);close()},tint)
  drawCircle(tint,2.dp.toPx(),Offset(x,(size.height-tip).coerceAtLeast(tip)))
 }
}
/** A tap explicitly seeks; a drag only moves the visible timeline. */
@Composable fun TimelineScrubArea(window:Int,span:Int,duration:Int,enabled:Boolean,modifier:Modifier=Modifier,header:Dp=0.dp,onPan:(Int)->Unit,onSeek:(Int)->Unit){
 val win by rememberUpdatedState(window);val range by rememberUpdatedState(span);val limit by rememberUpdatedState(duration)
 val pan by rememberUpdatedState(onPan);val seek by rememberUpdatedState(onSeek)
 Box(modifier.pointerInput(enabled,header){if(enabled)detectTapGestures{p->seek(TimelineMath.surfaceAtX(p.x,size.width.toFloat(),header.toPx(),win,range))}}
  .pointerInput(enabled,header){if(enabled){var delta=0f;var origin=0;var width=1f;var n=1
   detectHorizontalDragGestures(onDragStart={origin=win;delta=0f;width=TimelineMath.surfaceWidth(size.width.toFloat(),header.toPx());n=range}){c,dx->c.consume();delta+=dx;pan(TimelineMath.browseWindow(origin,delta,width,n,limit))}
  }})
}
@Composable fun TimelineRuler(window:Int,span:Int,cursor:Int,enabled:Boolean,modifier:Modifier=Modifier,musicalBpm:Int?=null,exactBpm:Double=musicalBpm?.toDouble()?:120.0,meter:Int=4,offsetSeconds:Double=0.0,duration:Int=Wav.MAX_MS,onPan:(Int)->Unit,onSeek:(Int)->Unit){
 val c=MaterialTheme.colorScheme
 Box(modifier.clipToBounds()){
  Canvas(Modifier.fillMaxSize()){
   if(musicalBpm!=null){MusicalGrid.ticks(window,span,musicalBpm,exactBpm,meter,offsetSeconds).forEach{tick->val x=((tick.ms-window)/span*size.width).toFloat();drawLine(StudioTimelineInk.muted,Offset(x,size.height-if(tick.bar)14.dp.toPx()else 6.dp.toPx()),Offset(x,size.height),1.dp.toPx())}}else TimelineMath.timeTicks(window,span).forEach{tick->
    val x=(tick.ms-window).toFloat()/span*size.width
    drawLine(StudioTimelineInk.muted,Offset(x,size.height-if(tick.major)12.dp.toPx()else 5.dp.toPx()),Offset(x,size.height),1.dp.toPx())
   }
  }
  if(musicalBpm==null)BoxWithConstraints(Modifier.fillMaxWidth().padding(top=3.dp)){
   TimelineMath.timeTicks(window,span).filter{it.major}.forEach{tick->
    val x=maxWidth*((tick.ms-window).toFloat()/span)
    if(x<=maxWidth-28.dp)Text(if(span<4000)String.format(java.util.Locale.ROOT,"%d.%02d",tick.ms/1000,tick.ms%1000/10)else String.format(java.util.Locale.ROOT,"%02d:%02d",tick.ms/60000,tick.ms/1000%60),modifier=Modifier.offset(x=x),fontSize=9.sp,color=StudioTimelineInk.muted,maxLines=1)
   }
  }else BoxWithConstraints(Modifier.fillMaxWidth().padding(top=3.dp)){
   val ticks=MusicalGrid.ticks(window,span,musicalBpm,exactBpm,meter,offsetSeconds).filter{it.bar};val interval=60000.0*meter/exactBpm
   val stride=kotlin.math.ceil(36.0/maxOf(1.0,maxWidth.value*interval/span)).toLong().coerceAtLeast(1)
   ticks.filter{it.beat/meter%stride==0L}.forEach{tick->Text((tick.beat/meter+1).toString(),modifier=Modifier.offset(x=maxWidth*((tick.ms-window)/span).toFloat()),fontSize=9.sp,color=StudioTimelineInk.muted,maxLines=1)}
  }
  TimelineScrubArea(window,span,duration,enabled,Modifier.matchParentSize(),onPan=onPan,onSeek=onSeek)
 }
}
@Composable fun StudioGlyph(kind:String,ink:Color,modifier:Modifier=Modifier){
 Canvas(modifier.size(23.dp)){
   val w=size.width;val h=size.height;val stroke=1.8.dp.toPx()
   fun line(x:Float,y:Float,X:Float,Y:Float)=drawLine(ink,Offset(x*w,y*h),Offset(X*w,Y*h),stroke,androidx.compose.ui.graphics.StrokeCap.Round)
   fun rect(x:Float,y:Float,X:Float,Y:Float)=drawRoundRect(ink,Offset(x*w,y*h),androidx.compose.ui.geometry.Size((X-x)*w,(Y-y)*h),androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),style=androidx.compose.ui.graphics.drawscope.Stroke(stroke))
   fun circle(x:Float,y:Float,r:Float)=drawCircle(ink,r*w,Offset(x*w,y*h),style=androidx.compose.ui.graphics.drawscope.Stroke(stroke))
   when(kind){
    "lock","unlock"->{rect(.22f,.43f,.78f,.91f);if(kind=="lock"){drawArc(ink,180f,180f,false,Offset(.32f*w,.12f*h),androidx.compose.ui.geometry.Size(.36f*w,.54f*h),style=androidx.compose.ui.graphics.drawscope.Stroke(stroke))}else{drawArc(ink,180f,180f,false,Offset(.38f*w,.07f*h),androidx.compose.ui.geometry.Size(.36f*w,.45f*h),style=androidx.compose.ui.graphics.drawscope.Stroke(stroke));line(.38f,.29f,.38f,.43f)};circle(.5f,.65f,.04f)}
    "cut"->{circle(.22f,.74f,.14f);circle(.72f,.74f,.14f);line(.31f,.63f,.82f,.13f);line(.63f,.63f,.12f,.13f)}
    "copy"->{rect(.12f,.12f,.65f,.65f);rect(.37f,.37f,.88f,.88f)}
    "trash"->{line(.17f,.25f,.83f,.25f);line(.35f,.12f,.65f,.12f);rect(.26f,.29f,.74f,.9f);line(.42f,.4f,.42f,.77f);line(.58f,.4f,.58f,.77f)}
    "eq"->{line(.1f,.75f,.9f,.75f);drawPath(Path().apply{moveTo(.08f*w,.7f*h);cubicTo(.35f*w,.7f*h,.36f*w,.15f*h,.55f*w,.23f*h);quadraticTo(.7f*w,.35f*h,.92f*w,.63f*h)},ink,style=androidx.compose.ui.graphics.drawscope.Stroke(stroke))}
    "compress"->{line(.12f,.85f,.5f,.36f);line(.5f,.36f,.9f,.25f);line(.12f,.85f,.12f,.1f);line(.12f,.85f,.9f,.85f)}
    "mic"->{rect(.36f,.08f,.64f,.55f);line(.2f,.45f,.2f,.65f);line(.8f,.45f,.8f,.65f);drawArc(ink,0f,180f,false,Offset(.2f*w,.38f*h),androidx.compose.ui.geometry.Size(.6f*w,.5f*h),style=androidx.compose.ui.graphics.drawscope.Stroke(stroke));line(.5f,.86f,.5f,.97f)}
    "wave"->{for(i in 1..7){val x=i/8f;val a=if(i%2==0).36f else .14f;line(x,.5f-a,x,.5f+a)}}
    "echo"->{circle(.25f,.5f,.16f);circle(.55f,.5f,.11f);circle(.82f,.5f,.06f)}
    "noise"->{line(.12f,.78f,.88f,.78f);for(i in 1..6){val x=i/7f;line(x,.68f,x,if(i%2==0).2f else .43f)}}
    "normalize"->{line(.1f,.15f,.9f,.15f);line(.1f,.85f,.9f,.85f);for(i in 1..5){val x=i/6f;val a=if(i==3).28f else .12f;line(x,.5f-a,x,.5f+a)}}
    "gain"->{line(.12f,.5f,.88f,.5f);circle(.53f,.5f,.12f);line(.5f,.15f,.5f,.3f)}
    "fade"->{line(.12f,.85f,.43f,.2f);line(.43f,.2f,.6f,.2f);line(.6f,.2f,.88f,.85f)}
    "move"->{line(.1f,.5f,.9f,.5f);line(.1f,.5f,.28f,.32f);line(.1f,.5f,.28f,.68f);line(.9f,.5f,.72f,.32f);line(.9f,.5f,.72f,.68f)}
    "undo","redo"->{val flip=kind=="redo"
     fun x(v:Float):Float=if(flip)1f-v else v
     line(x(.15f),.39f,x(.35f),.18f);line(x(.15f),.39f,x(.35f),.6f);drawPath(Path().apply{moveTo(x(.15f)*w,.39f*h);lineTo(x(.58f)*w,.39f*h);quadraticTo(x(.95f)*w,.39f*h,x(.8f)*w,.78f*h)},ink,style=androidx.compose.ui.graphics.drawscope.Stroke(stroke))}
    "cloud"->{drawPath(Path().apply{moveTo(.2f*w,.78f*h);cubicTo(-.07f*w,.7f*h,.02f*w,.37f*h,.26f*w,.37f*h);cubicTo(.3f*w,.02f*h,.77f*w,.02f*h,.79f*w,.42f*h);cubicTo(1.05f*w,.4f*h,1.04f*w,.78f*h,.8f*w,.78f*h);close()},ink,style=androidx.compose.ui.graphics.drawscope.Stroke(stroke))}
    "download"->{line(.5f,.12f,.5f,.7f);line(.28f,.48f,.5f,.7f);line(.72f,.48f,.5f,.7f);line(.18f,.86f,.82f,.86f)}
    "settings"->{circle(.5f,.5f,.23f);circle(.5f,.5f,.07f);for(i in 0..7){val a=i*Math.PI/4;val x=kotlin.math.cos(a).toFloat();val y=kotlin.math.sin(a).toFloat();line(.5f+x*.25f,.5f+y*.25f,.5f+x*.42f,.5f+y*.42f)}}
    "play"->{drawPath(Path().apply{moveTo(.28f*w,.12f*h);lineTo(.88f*w,.5f*h);lineTo(.28f*w,.88f*h);close()},ink)}
    "stop"->{drawRoundRect(ink,Offset(.2f*w,.2f*h),androidx.compose.ui.geometry.Size(.6f*w,.6f*h),androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))}
    "pause"->{line(.32f,.17f,.32f,.83f);line(.68f,.17f,.68f,.83f)}
    "back"->{line(.2f,.5f,.85f,.5f);line(.2f,.5f,.48f,.22f);line(.2f,.5f,.48f,.78f)}
    "rewind"->{line(.16f,.17f,.16f,.83f);drawPath(Path().apply{moveTo(.28f*w,.5f*h);lineTo(.85f*w,.14f*h);lineTo(.85f*w,.86f*h);close()},ink)}
    else->{line(.2f,.2f,.8f,.8f);line(.8f,.2f,.2f,.8f)}
   }
  }
}
@Composable fun StudioIconButton(kind:String,label:String,enabled:Boolean=true,action:()->Unit){
 val c=MaterialTheme.colorScheme
 Box(Modifier.size(38.dp,40.dp).clickable(enabled=enabled,onClick=action).semantics{contentDescription=label;role=Role.Button},contentAlignment=Alignment.Center){
  StudioGlyph(kind,if(enabled)c.primary else c.onSurfaceVariant.copy(alpha=.45f))
 }
}
@Composable private fun ClipActionKey(kind:String,label:String,enabled:Boolean,action:()->Unit){
 val c=MaterialTheme.colorScheme
 Column(Modifier.widthIn(min=54.dp).heightIn(min=55.dp).background(c.surface,RoundedCornerShape(8.dp)).border(1.dp,c.outline,RoundedCornerShape(8.dp)).clickable(enabled=enabled,role=Role.Button,onClick=action).padding(horizontal=5.dp,vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
  StudioGlyph(kind,if(enabled)c.primary else c.onSurfaceVariant.copy(alpha=.45f))
  Text(label,fontSize=10.sp,maxLines=1,color=if(enabled)c.onSurface else c.onSurfaceVariant)
 }
}
@Composable fun ClipActions(modifier:Modifier=Modifier,name:String,tint:Color,canEdit:Boolean,canCut:Boolean,canCopy:Boolean,onCut:()->Unit,onCopy:()->Unit,onRemove:()->Unit,onNormalize:()->Unit,onGain:()->Unit,onMove:()->Unit,onFade:()->Unit,onNoise:()->Unit,onClose:()->Unit,canGain:Boolean=canEdit){
 val c=MaterialTheme.colorScheme
 Column(modifier.background(c.background,RoundedCornerShape(12.dp)).border(1.dp,c.outline,RoundedCornerShape(12.dp)).padding(5.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){StudioGlyph("wave",tint);Spacer(Modifier.width(5.dp));Text(name,fontWeight=FontWeight.Bold,fontSize=12.sp,color=tint,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f));Text("Clipe selecionado",fontSize=10.sp,color=c.onSurfaceVariant);StudioIconButton("close","Fechar edição",true,onClose)}
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
   ClipActionKey("cut","Cortar",canCut,onCut)
   ClipActionKey("copy","Copiar",canCopy,onCopy)
   ClipActionKey("trash","Excluir",canEdit,onRemove)
   ClipActionKey("normalize","Normalizar",canEdit,onNormalize)
   ClipActionKey("gain","Ganho",canGain,onGain)
   ClipActionKey("move","Mover",canEdit,onMove)
   ClipActionKey("fade","Fades",canEdit,onFade)
   ClipActionKey("noise","Ruído",canEdit,onNoise)
  }
 }
}

/** Neutral work surface remains the same across application themes. */
object StudioTimelineInk {
 val background=Color(0xFF000000)
 val ruler=Color(0xFF080808)
 val grid=Color(0xFF252525)
 val muted=Color(0xFFB8C0C8)
 val text=Color(0xFFF2F5F7)
}
/** Parent observes Initial pass; two pointers own the gesture until all lift.
 * No seek, trim or move is triggered by the pinch itself. */
@Composable fun Modifier.timelinePinch(enabled:Boolean=true,header:Dp=0.dp,onScale:(Float)->Unit):Modifier{
 val scale by rememberUpdatedState(onScale)
 return pointerInput(enabled,header){
  if(!enabled)return@pointerInput
  awaitEachGesture {
   var pinching=false;var fromPanel=false
   val boundary=header.toPx()
   do {
    val event=awaitPointerEvent(PointerEventPass.Initial)
    if(!pinching&&event.changes.any{it.pressed&&!it.previousPressed&&it.position.x<boundary})fromPanel=true
    if(!fromPanel&&event.changes.count{it.pressed}>=2)pinching=true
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
/** Compact shortcuts use the project's shared state, not a second preference store. */
@Composable private fun RhythmShortcut(label:String,description:String,active:Boolean,enabled:Boolean,buttonRole:Role,onClick:()->Unit){
 val c=MaterialTheme.colorScheme
 val shape=RoundedCornerShape(8.dp)
 val ink=if(!enabled)c.onSurfaceVariant.copy(alpha=.55f)else if(active)c.primary else c.onSurfaceVariant
 Box(Modifier.heightIn(min=44.dp).widthIn(min=44.dp).clickable(enabled=enabled,role=buttonRole,onClick=onClick).semantics{
  contentDescription=description
  stateDescription=if(active)"Ativo" else "Desligado"
 }.padding(vertical=4.dp).background(if(active)c.primaryContainer else c.surface,shape).border(1.dp,if(active)c.primary else c.outline,shape).padding(horizontal=6.dp,vertical=7.dp),contentAlignment=Alignment.Center){
  Text(label,fontSize=10.sp,maxLines=1,color=ink,fontWeight=if(active)FontWeight.SemiBold else FontWeight.Normal)
 }
}

@Composable fun StudioMetaBar(clock:String,bpm:Int,key:String,zoom:Float,project:String,onMusic:()->Unit,onZoom:(Float)->Unit,canUndo:Boolean,canRedo:Boolean,onUndo:()->Unit,onRedo:()->Unit,rhythmEnabled:Boolean,metronome:Boolean,snapMode:MusicalGrid.Snap,musicalRuler:Boolean,onMetronome:()->Unit,onSnap:(MusicalGrid.Snap)->Unit,onRuler:()->Unit,meter:Int=4,wide:Boolean=false,onKey:()->Unit=onMusic,onIncident:(()->Unit)?=null,returnPoint:Int?=null,returnEnabled:Boolean=true,onReturnToggle:()->Unit={}){
 val c=MaterialTheme.colorScheme
 val shape=RoundedCornerShape(12.dp)
 @Composable fun MusicBar(modifier:Modifier){
  Row(modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
   Column(Modifier.weight(1f).clickable(enabled=returnEnabled,onClick=onReturnToggle).semantics{contentDescription=if(returnPoint==null)"Fixar ponto de retorno em $clock" else "Liberar ponto de retorno";stateDescription=returnPoint?.let{TimelineMath.clock(it)}?:"Livre"}){
    Row(verticalAlignment=Alignment.CenterVertically){Text(clock,fontWeight=FontWeight.Bold,fontSize=14.sp,maxLines=1,modifier=Modifier.weight(1f));StudioGlyph(if(returnPoint!=null)"lock" else "unlock",if(returnPoint!=null)Color(0xFFFFCE70) else c.onSurfaceVariant,Modifier.size(15.dp))}
    if(returnPoint!=null)Text("Retorno "+TimelineMath.clock(returnPoint),fontSize=9.sp,maxLines=1,color=Color(0xFFFFCE70))
   }
   listOf("BPM $bpm","Tom "+TimelineMath.keyLabel(key)).forEachIndexed{i,label->
    Box(Modifier.border(1.dp,c.outline,shape).background(c.surface,shape).clickable(onClick=if(i==0)onMusic else onKey).padding(horizontal=8.dp,vertical=8.dp),contentAlignment=Alignment.Center){Text(label,fontSize=11.sp,maxLines=1,color=c.onSurface)}
   }
   Row(Modifier.border(1.dp,c.outline,shape).background(c.surface,shape),verticalAlignment=Alignment.CenterVertically){
    Box(Modifier.size(30.dp,36.dp).clickable{onZoom(1f/1.5f)}.semantics{contentDescription="Diminuir zoom"},contentAlignment=Alignment.Center){Text("−",color=c.primary,fontSize=18.sp)}
    Text(String.format(java.util.Locale.ROOT,"%.1f×",zoom),fontSize=10.sp)
    Box(Modifier.size(30.dp,36.dp).clickable{onZoom(1.5f)}.semantics{contentDescription="Aumentar zoom"},contentAlignment=Alignment.Center){Text("+",color=c.primary,fontSize=18.sp)}
   }
  }
 }
 @Composable fun RhythmBar(modifier:Modifier){
  Row(modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   StudioIconButton("undo","Desfazer edição",canUndo,onUndo)
   StudioIconButton("redo","Refazer edição",canRedo,onRedo)
   if(onIncident!=null)StudioIconButton("noise","Marcar chiado ou estalo",true,onIncident)
   Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
    RhythmShortcut(if(metronome)"Metr. ON" else "Metr. OFF","Metrônomo",metronome,rhythmEnabled,Role.Switch,onMetronome)
    var snapOpen by remember{mutableStateOf(false)}
    LaunchedEffect(rhythmEnabled){if(!rhythmEnabled)snapOpen=false}
    Box{
     RhythmShortcut("Snap "+snapMode.label+" ▾","Snap de edição: "+snapMode.label,snapMode!=MusicalGrid.Snap.OFF,rhythmEnabled,Role.Button){snapOpen=true}
     DropdownMenu(snapOpen&&rhythmEnabled,{snapOpen=false}){
      MusicalGrid.Snap.entries.forEach{mode->
       DropdownMenuItem(text={Text(if(mode==snapMode)"✓ "+mode.label else mode.label)},onClick={snapOpen=false;if(rhythmEnabled)onSnap(mode)},enabled=rhythmEnabled)
      }
     }
    }
    RhythmShortcut("$meter/4","Régua por compassos",musicalRuler,rhythmEnabled,Role.Switch,onRuler)
    Text(project,fontSize=10.sp,color=c.onSurfaceVariant,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.widthIn(max=90.dp))
   }
  }
 }
 if(wide)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){MusicBar(Modifier.weight(1f));RhythmBar(Modifier.weight(1.15f))}
 else Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)){MusicBar(Modifier.fillMaxWidth());RhythmBar(Modifier.fillMaxWidth())}
}
@Composable fun StudioAddTrack(enabled:Boolean,buttonSize:Dp=48.dp,onClick:()->Unit){
 val c=MaterialTheme.colorScheme
 Box(Modifier.size(buttonSize).clickable(enabled=enabled,role=Role.Button,onClick=onClick).semantics{contentDescription="Adicionar pista"},contentAlignment=Alignment.Center){
  Box(Modifier.size(32.dp).background(c.surface,RoundedCornerShape(8.dp)).border(1.dp,c.outline,RoundedCornerShape(8.dp)),contentAlignment=Alignment.Center){
   Canvas(Modifier.size(16.dp)){val ink=if(enabled)c.primary else c.onSurfaceVariant.copy(alpha=.4f);drawLine(ink,Offset(size.width*.15f,size.height*.5f),Offset(size.width*.85f,size.height*.5f),2.dp.toPx(),androidx.compose.ui.graphics.StrokeCap.Round);drawLine(ink,Offset(size.width*.5f,size.height*.15f),Offset(size.width*.5f,size.height*.85f),2.dp.toPx(),androidx.compose.ui.graphics.StrokeCap.Round)}
  }
 }
}
@Composable fun StudioTrackHeader(index:Int,name:String,kind:String,tint:Color,selected:Boolean,muted:Boolean,solo:Boolean,enabled:Boolean,onSelect:()->Unit,onMute:()->Unit,onSolo:()->Unit,canImport:Boolean,onImport:()->Unit,onRename:()->Unit,onMix:()->Unit,onFx:()->Unit,onEdit:()->Unit,canEdit:Boolean,panelWidth:Dp=104.dp,peak:PeakMeter.Reading?=null,metersLive:Boolean=false,onDelete:()->Unit={},canDelete:Boolean=false,pan:Float=0f,onPan:(Float)->Unit={},routeLabel:String="M",fxCount:Int=0){
 val c=MaterialTheme.colorScheme
 val shape=RoundedCornerShape(7.dp)
 Row(Modifier.width(panelWidth).clipToBounds().fillMaxHeight().background(c.surface,shape).border(1.dp,if(selected)tint else c.outline,shape).padding(3.dp),verticalAlignment=Alignment.CenterVertically){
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
  Column(Modifier.weight(1f).fillMaxHeight(),verticalArrangement=Arrangement.Center){
   Row(verticalAlignment=Alignment.CenterVertically){
    Column(Modifier.weight(1f).clickable(onClick=onSelect)){
     Text(String.format(java.util.Locale.ROOT,"%02d",index),fontSize=9.sp,color=tint,fontWeight=FontWeight.Bold)
     Text(name,fontSize=11.sp,fontWeight=if(selected)FontWeight.Bold else FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis,color=c.onSurface)
    }
    var open by remember{mutableStateOf(false)}
    Box{Text("▾",fontSize=15.sp,color=c.primary,modifier=Modifier.clickable{open=true}.padding(3.dp).semantics{contentDescription="Opções de $name"})
     DropdownMenu(open,{open=false}){
      DropdownMenuItem(text={Text("Importar áudio")},enabled=canImport,onClick={open=false;onImport()})
      DropdownMenuItem(text={Text("Renomear")},enabled=enabled,onClick={open=false;onRename()})
      DropdownMenuItem(text={Text("Mix da pista")},onClick={open=false;onMix()})
      DropdownMenuItem(text={Text("Plugins da pista")},onClick={open=false;onFx()})
      DropdownMenuItem(text={Text("Editar clipe")},enabled=canEdit,onClick={open=false;onEdit()})
      DropdownMenuItem(text={Text("Excluir pista")},enabled=canDelete,onClick={open=false;onDelete()})
     }
    }
   }
   var panOpen by remember{mutableStateOf(false)}
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(2.dp),verticalAlignment=Alignment.CenterVertically){
    Box(Modifier.weight(1f).height(24.dp).background(c.background,RoundedCornerShape(4.dp)).clickable(onClick=onMix).semantics{contentDescription="Canal de saída de "+name},contentAlignment=Alignment.Center){Text(routeLabel,fontSize=10.sp,color=c.primary,maxLines=1)}
    Box(Modifier.weight(1f).height(24.dp).background(if(fxCount>0)tint.copy(alpha=.18f)else c.background,RoundedCornerShape(4.dp)).clickable(onClick=onFx).semantics{contentDescription="Efeitos de "+name},contentAlignment=Alignment.Center){Text(if(fxCount>0)"FX "+fxCount else "FX",fontSize=10.sp,color=c.primary,maxLines=1)}
   }
   Text("PAN "+(pan*100).toInt()+"%",fontSize=9.sp,color=c.onSurfaceVariant,maxLines=1,modifier=Modifier.clickable(enabled=enabled){panOpen=true})
   if(panOpen)AlertDialog(onDismissRequest={panOpen=false},title={Text("Pan · "+name)},text={FxKnob("Pan",pan*100f,-100f..100f,"%",enabled){onPan(it/100f)}},confirmButton={TextButton(onClick={panOpen=false}){Text("Fechar")}})
   Spacer(Modifier.height(2.dp))
   Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){
    listOf(Triple("M",muted,onMute),Triple("S",solo,onSolo)).forEach{(label,on,action)->
     Box(Modifier.weight(1f).height(32.dp).background(if(on)tint.copy(alpha=.45f)else c.background, RoundedCornerShape(5.dp)).border(1.dp,c.outline,RoundedCornerShape(5.dp)).clickable(enabled=enabled,onClick=action).semantics{contentDescription=if(label=="M")"Mute $name" else "Solo $name";stateDescription=if(on)"Ativo" else "Desligado"},contentAlignment=Alignment.Center){Text(label,fontSize=11.sp,color=c.onSurface)}
    }
   }
  }
  Spacer(Modifier.width(2.dp))
  PlaylistPeakStrip(peak,metersLive,Modifier.width(32.dp).fillMaxHeight())
 }
}
