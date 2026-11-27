package com.efg.studio
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object NoticeTone {
 fun classify(message:String):String{
  val s=message.lowercase(java.util.Locale.ROOT)
  return when {
   s.startsWith("erro")||s.startsWith("áudio:")||"não foi possível" in s||"indisponível" in s||"não autorizado" in s->"error"
   "limite" in s||"excederia" in s||"posicione" in s||"finalize" in s->"warning"
   "salvo" in s||"importado" in s||"exportado" in s||"duplicado" in s||"preservado" in s->"success"
   else->"info"
  }
 }
}
@Composable fun StudioSectionLabel(title:String,detail:String){
 val c=MaterialTheme.colorScheme
 Row(Modifier.fillMaxWidth().padding(top=8.dp,bottom=2.dp),verticalAlignment=Alignment.CenterVertically){
  Text(title,fontSize=14.sp,fontWeight=FontWeight.Bold,color=c.onSurface,modifier=Modifier.weight(1f));Text(detail,fontSize=11.sp,color=c.onSurfaceVariant)
 }
}
@Composable fun StudioNotice(message:String,ongoing:Boolean,dismiss:()->Unit){
 val c=MaterialTheme.colorScheme;val kind=NoticeTone.classify(message)
 val tone=when(kind){"error"->c.error;"warning"->androidx.compose.ui.graphics.Color(0xFFE7B65A);else->c.primary}
 Row(Modifier.fillMaxWidth().padding(vertical=3.dp).background(c.surface,RoundedCornerShape(8.dp)).border(1.dp,c.outline,RoundedCornerShape(8.dp)).padding(start=8.dp,end=3.dp),verticalAlignment=Alignment.CenterVertically){
  if(ongoing)CircularProgressIndicator(Modifier.size(16.dp),strokeWidth=2.dp,color=tone)else Text(when(kind){"error","warning"->"!";"success"->"✓";else->"i"},fontWeight=FontWeight.Bold,color=tone,fontSize=15.sp)
  Column(Modifier.weight(1f).padding(horizontal=8.dp,vertical=6.dp)){Text(when(kind){"error"->"Atenção";"warning"->"Aviso";"success"->"Concluído";else->if(ongoing)"Em andamento" else "Estúdio"},fontSize=10.sp,color=tone,fontWeight=FontWeight.Bold);Text(message,fontSize=11.sp,color=c.onSurface)}
  if(!ongoing)TextButton(onClick=dismiss,contentPadding=PaddingValues(0.dp),modifier=Modifier.width(34.dp)){Text("×",fontSize=18.sp)}
 }
}
@Composable fun SpectrumLegend(active:Boolean){
 val c=MaterialTheme.colorScheme
 Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
  Box(Modifier.size(9.dp).background(androidx.compose.ui.graphics.Color(BrandThemes.SPECTRUM_INPUT),RoundedCornerShape(2.dp)));Text("Entrada",fontSize=10.sp,color=c.onSurfaceVariant)
  Box(Modifier.size(9.dp).background(c.primary,RoundedCornerShape(2.dp)));Text("Saída",fontSize=10.sp,color=c.onSurfaceVariant)
  Spacer(Modifier.weight(1f));Text(if(active)"FFT ao vivo" else "Sem sinal",fontSize=10.sp,color=if(active)c.primary else c.onSurfaceVariant)
 }
}
