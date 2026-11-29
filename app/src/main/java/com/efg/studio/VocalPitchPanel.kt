package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

@Composable internal fun VocalPitchPanel(result:VocalPitch.Result?,lane:String,enabled:Boolean,onAnalyze:()->Unit,modifier:Modifier=Modifier,songKey:String="",clipId:String="",canCorrect:Boolean=false,canRestore:Boolean=false,onCorrect:(TuneCorrection.Settings)->Unit={},onRestore:()->Unit={},liveEnabled:Boolean=false,liveReading:LivePitchTracker.Reading?=null,onLiveEnabled:(Boolean)->Unit={},liveTuneEnabled:Boolean=false,canToggleLiveTune:Boolean=false,onLiveTuneEnabled:(Boolean)->Unit={},onLiveSettings:(TuneCorrection.Settings)->Unit={},activeTarget:Int?=null,initialLiveSettings:TuneCorrection.Settings=TuneCorrection.Settings()){
 val c=MaterialTheme.colorScheme
 Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Text("EFG Tune · Vocal",fontSize=20.sp,fontWeight=FontWeight.Bold)
  var settings by remember(clipId,songKey){mutableStateOf(if(liveTuneEnabled)initialLiveSettings else TuneCorrection.fromKey(songKey))}
  LaunchedEffect(settings){onLiveSettings(settings)}
  val canAdjust=canCorrect||liveTuneEnabled
  Text("Correção offline inicial · vocal mono até 60 s · mesma duração e posição · WAV original preservado.",fontSize=12.sp,color=c.onSurfaceVariant)
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){Text("Análise tonal ao vivo",fontWeight=FontWeight.Bold);Text("Somente análise · não altera o retorno nem o WAV",fontSize=11.sp,color=c.onSurfaceVariant)}
   Switch(checked=liveEnabled,onCheckedChange=onLiveEnabled)
  }
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){Text("Retorno afinado · experimental",fontWeight=FontWeight.Bold);Text("Só fones/USB, com monitoramento FX. Ative antes da sessão.",fontSize=11.sp,color=c.onSurfaceVariant)}
   Switch(checked=liveTuneEnabled,onCheckedChange=onLiveTuneEnabled,enabled=canToggleLiveTune)
  }
  if(liveTuneEnabled)Text("Atraso nominal do algoritmo: 16 ms (taps móveis), além do hardware. Retorno limpo ignora o efeito. WAV sempre seco.",fontSize=11.sp,color=c.onSurfaceVariant)
  if(liveEnabled||liveTuneEnabled){
   val pitch=liveReading
   if(pitch==null)Text("Aguardando voz tonal · inicie REC ou monitoramento",fontSize=12.sp,color=c.onSurfaceVariant)
   else{
    val target=activeTarget?:TuneCorrection.targetMidi(pitch.midi,settings)
    Text(VocalPitch.note(pitch.midi.roundToInt())+" · "+String.format(java.util.Locale.ROOT,"%.1f Hz",pitch.hz),fontSize=24.sp,fontWeight=FontWeight.Bold,color=c.primary)
    Text((if(activeTarget!=null)"Alvo aplicado: " else "Alvo estimado: ")+VocalPitch.note(target)+" · "+String.format(java.util.Locale.ROOT,"%+.1f cents",100*(pitch.midi-target)),fontSize=12.sp)
    Text("Periodicidade: "+(pitch.confidence*100).roundToInt()+"% · análise "+String.format(java.util.Locale.ROOT,"%.2f ms",pitch.elapsedMs),fontSize=11.sp)
   }
   Text("Janela 50 ms / passo 25 ms · tempo de análise não é latência física",fontSize=11.sp,color=c.onSurfaceVariant)
  }
  Text("Escala",fontWeight=FontWeight.Bold)
  Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){TuneCorrection.Scale.entries.forEach{scale->FilterChip(selected=settings.scale==scale,onClick={settings=settings.copy(scale=scale)},label={Text(scale.label)},enabled=canAdjust)}}
  if(settings.scale!=TuneCorrection.Scale.CHROMATIC)Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){TuneCorrection.roots.forEachIndexed{i,n->FilterChip(selected=settings.root==i,onClick={settings=settings.copy(root=i)},label={Text(n)},enabled=canAdjust)}}
  Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
   FilterChip(selected=false,onClick={settings=settings.copy(amount=.55f,speedMs=120f)},label={Text("Natural")},enabled=canAdjust)
   FilterChip(selected=false,onClick={settings=settings.copy(amount=.85f,speedMs=50f)},label={Text("Melódico")},enabled=canAdjust)
   FilterChip(selected=false,onClick={settings=settings.copy(amount=1f,speedMs=5f)},label={Text("Rápido")},enabled=canAdjust)
  }
  if(liveTuneEnabled)Text(if(settings.speedMs<=15f)"Transição rápida: alvo imediato." else "Transição estável: evita alternância entre notas próximas; confirma nova nota em duas análises.",fontSize=11.sp,color=c.onSurfaceVariant)
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){FxKnob("Intensidade",settings.amount*100,0f..100f,"%",canAdjust){settings=settings.copy(amount=it/100)};FxKnob("Resposta",settings.speedMs,5f..250f,"ms",canAdjust){settings=settings.copy(speedMs=it)}}
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){Text("Preservar formantes");Text("Compensação espectral experimental",fontSize=11.sp,color=c.onSurfaceVariant)}
   Switch(checked=settings.preserveFormants,onCheckedChange={settings=settings.copy(preserveFormants=it)},enabled=canCorrect)
  }
  Button(onClick={onCorrect(settings)},enabled=canCorrect&&settings.amount>0f,modifier=Modifier.fillMaxWidth()){Text("Aplicar correção vocal")}
  if(canRestore)OutlinedButton(onClick=onRestore,modifier=Modifier.fillMaxWidth()){Text("Restaurar áudio original")}
  Text("Pare a reprodução para aplicar. O retorno ao vivo usa um algoritmo experimental separado, sem compensação de formantes. Preservação de formantes experimental; compare com o original.",fontSize=11.sp,color=c.onSurfaceVariant)
  HorizontalDivider()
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
