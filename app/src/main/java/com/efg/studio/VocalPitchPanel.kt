package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

@Composable fun VocalPitchPanel(result:VocalPitch.Result?,lane:String,enabled:Boolean,onAnalyze:()->Unit,modifier:Modifier=Modifier){
 val c=MaterialTheme.colorScheme
 Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text("EFG Tune · Análise F0",fontSize=20.sp,fontWeight=FontWeight.Bold)
  Text("Análise monofônica offline da pista selecionada, até 60 s. Não corrige a afinação.",fontSize=12.sp,color=c.onSurfaceVariant)
  Button(onClick=onAnalyze,enabled=enabled,modifier=Modifier.fillMaxWidth()){Text("Analisar vocal selecionado")}
  result?.let{r->
   Text("Última análise: "+lane+" · "+r.analyzedMs/1000f+" s")
   if(r.frames.isEmpty())Text("Nenhuma região tonal confiável detectada.")
   else{
    val notes=r.frames.map{it.midi};val lo=notes.minOrNull()!!;val hi=max(lo+1,notes.maxOrNull()!!)
    val mid=r.frames.map{it.hz}.sorted()[r.frames.size/2]
    Text("F0 mediana: "+String.format(java.util.Locale.ROOT,"%.1f Hz",mid)+" · "+VocalPitch.note((69+12*log2(mid/440)).roundToInt()))
    Text("Extensão: "+VocalPitch.note(lo)+" – "+VocalPitch.note(hi)+" · "+r.frames.size+"/"+r.windows+" janelas tonais",fontSize=12.sp)
    Canvas(Modifier.fillMaxWidth().height(180.dp).background(c.surface,RoundedCornerShape(8.dp))){
     for(m in lo..hi){val y=size.height*(hi-m+.5f)/(hi-lo+1);drawLine(c.outline.copy(alpha=.4f),Offset(0f,y),Offset(size.width,y))}
     r.frames.forEach{f->val x=size.width*f.ms/r.analyzedMs.coerceAtLeast(1);val note=69+12*log2(f.hz/440);val y=(size.height*(hi-note+.5)/(hi-lo+1)).toFloat().coerceIn(0f,size.height);drawCircle(c.primary.copy(alpha=f.confidence.toFloat()),2.dp.toPx(),Offset(x,y))}
    }
    Text("Notas mais frequentes: "+notes.groupingBy{it}.eachCount().entries.sortedByDescending{it.value}.take(5).joinToString(" · "){VocalPitch.note(it.key)},fontSize=12.sp)
   }
   Text("Estimativas podem errar oitava, ruído e vozes sobrepostas. Não altera WAV.",fontSize=11.sp,color=c.onSurfaceVariant)
  }
 }
}
