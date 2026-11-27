package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

@Composable fun FxKnob(label:String,value:Float,range:ClosedFloatingPointRange<Float>,unit:String,enabled:Boolean,onChange:(Float)->Unit){
 val c=MaterialTheme.colorScheme
 val fraction=((value-range.start)/(range.endInclusive-range.start)).coerceIn(0f,1f)
 val current by rememberUpdatedState(value);val callback by rememberUpdatedState(onChange)
 val display=String.format(java.util.Locale.ROOT,"%.1f",value)
 Column(Modifier.widthIn(min=76.dp),horizontalAlignment=Alignment.CenterHorizontally){
  Canvas(Modifier.size(64.dp).semantics {
   contentDescription=label;stateDescription="$display $unit"
   progressBarRangeInfo=ProgressBarRangeInfo(value,range)
   if(enabled)setProgress { callback(it.coerceIn(range.start,range.endInclusive));true }
  }.pointerInput(enabled,range){
   if(enabled){var acc=0f;detectVerticalDragGestures(onDragStart={acc=current}){change,delta->
    change.consume();acc=(acc-delta*(range.endInclusive-range.start)/(size.height*2f)).coerceIn(range.start,range.endInclusive);callback(acc)
   }}
  }){
   val r=size.minDimension*.5f;val center=Offset(size.width/2,size.height/2);val ring=r-5.dp.toPx()
   drawCircle(c.surfaceVariant,r-10.dp.toPx())
   drawArc(c.outline,135f,270f,false,Offset(center.x-ring,center.y-ring),Size(ring*2,ring*2),style=Stroke(3.dp.toPx(),cap=StrokeCap.Round))
   drawArc(c.primary.copy(alpha=if(enabled)1f else .35f),135f,270*fraction,false,Offset(center.x-ring,center.y-ring),Size(ring*2,ring*2),style=Stroke(4.dp.toPx(),cap=StrokeCap.Round))
   val theta=(135+270*fraction)*PI/180
   drawLine(c.onSurface,Offset(center.x+cos(theta).toFloat()*r*.25f,center.y+sin(theta).toFloat()*r*.25f),Offset(center.x+cos(theta).toFloat()*r*.67f,center.y+sin(theta).toFloat()*r*.67f),3.dp.toPx(),StrokeCap.Round)
  }
  Row(verticalAlignment=Alignment.CenterVertically){Text(label,fontSize=11.sp);HelpDot(label)};Text("$display $unit",fontSize=11.sp,color=c.primary)
 }
}
@Composable fun GainReductionMeter(value:Float?){
 val c=MaterialTheme.colorScheme
 Column(Modifier.fillMaxWidth().padding(vertical=6.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
   Text("Redução real · GR",fontSize=12.sp)
   Text(if(value==null)"—" else String.format(java.util.Locale.ROOT,"−%.1f dB",value),fontSize=12.sp,color=c.tertiary)
  }
  LinearProgressIndicator(progress={(value?:0f).coerceIn(0f,30f)/30f},modifier=Modifier.fillMaxWidth(),color=c.tertiary)
  if(value==null)Text("Aguardando sinal da pista",fontSize=10.sp,color=c.onSurfaceVariant)
 }
}
