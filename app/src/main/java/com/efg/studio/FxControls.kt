package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants

@Composable fun FxKnob(label:String,value:Float,range:ClosedFloatingPointRange<Float>,unit:String,enabled:Boolean,onChange:(Float)->Unit){
 val c=MaterialTheme.colorScheme
 val compact=LocalCompactPlugin.current
 val logarithmic=unit=="Hz"&&range.start>0f&&range.endInclusive/range.start>20f
 val fraction=AnalogKnobMath.fraction(value,range.start,range.endInclusive,logarithmic)
 val view=LocalView.current;val haptics by rememberUpdatedState(LocalKnobHaptics.current)
 val current by rememberUpdatedState(value);val callback by rememberUpdatedState(onChange)
 var editOpen by remember{mutableStateOf(false)};var typed by remember{mutableStateOf("")}
 val display=if(unit=="Hz"&&value>=1000f)String.format(java.util.Locale.ROOT,"%.2f k",value/1000f) else String.format(java.util.Locale.ROOT,"%.1f",value)
 Column(Modifier.widthIn(min=if(compact)60.dp else 76.dp),horizontalAlignment=Alignment.CenterHorizontally){
  Canvas(Modifier.size(if(compact)38.dp else 54.dp).semantics {
   contentDescription=label;stateDescription="$display $unit"
   progressBarRangeInfo=ProgressBarRangeInfo(value,range)
   if(enabled)setProgress { callback(it.coerceIn(range.start,range.endInclusive));true }
  }.pointerInput(enabled){if(enabled)detectTapGestures{typed=current.toString();editOpen=true}}.pointerInput(enabled,range){
   if(enabled){var acc=0f;var tick=0;detectVerticalDragGestures(onDragStart={acc=AnalogKnobMath.fraction(current,range.start,range.endInclusive,logarithmic);tick=AnalogKnobMath.detent(acc)}){change,delta->
    change.consume();acc=(acc-delta/(size.height*2f)).coerceIn(0f,1f);val next=AnalogKnobMath.detent(acc);if(next!=tick){if(haptics)view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);tick=next};callback(AnalogKnobMath.value(acc,range.start,range.endInclusive,logarithmic))
   }}
  }){
   drawAnalogKnob(fraction,c.primary,enabled)
  }
  Row(verticalAlignment=Alignment.CenterVertically){Text(label,fontSize=if(compact)10.sp else 11.sp,maxLines=1);if(!compact)HelpDot(label)};Text("$display $unit",fontSize=if(compact)10.sp else 11.sp,color=c.primary,modifier=Modifier.clickable(enabled=enabled){typed=value.toString();editOpen=true}.padding(if(compact)1.dp else 4.dp))
 }
 if(editOpen){val number=typed.replace(',','.').toFloatOrNull()?.takeIf{it.isFinite()&&it in range};AlertDialog(onDismissRequest={editOpen=false},title={Text(label+" · "+unit)},text={OutlinedTextField(typed,{typed=it.take(20)},singleLine=true,supportingText={Text(range.start.toString()+" – "+range.endInclusive+" "+unit)},isError=number==null)},confirmButton={TextButton(onClick={number?.let(callback);editOpen=false},enabled=number!=null){Text("Aplicar")}},dismissButton={TextButton(onClick={editOpen=false}){Text("Cancelar")}})}
}
@Composable fun GainReductionMeter(value:Float?){
 val c=MaterialTheme.colorScheme
 Column(Modifier.fillMaxWidth().padding(vertical=6.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
   Text("Redução real · GR",fontSize=12.sp)
   Text(if(value==null)"—" else String.format(java.util.Locale.ROOT,"−%.1f dB",value),fontSize=12.sp,color=c.primary)
  }
  LinearProgressIndicator(progress={(value?:0f).coerceIn(0f,30f)/30f},modifier=Modifier.fillMaxWidth(),color=c.primary)
  if(value==null)Text("Aguardando sinal da pista",fontSize=10.sp,color=c.onSurfaceVariant)
 }
}
