package com.efg.studio
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun SuitePanel(s:Inserts.Slot,enabled:Boolean,gr:Float?,bpm:Number,change:((Inserts.Slot)->Inserts.Slot)->Unit){
 val on=enabled&&s.enabled
 data class K(val label:String,val value:Float,val range:ClosedFloatingPointRange<Float>,val unit:String,val edit:(Float)->Inserts.Slot)
 fun a(n:String,r:ClosedFloatingPointRange<Float>,u:String)=K(n,s.a,r,u){s.copy(a=it)}
 fun b(n:String,r:ClosedFloatingPointRange<Float>,u:String)=K(n,s.b,r,u){s.copy(b=it)}
 fun c(n:String,r:ClosedFloatingPointRange<Float>,u:String)=K(n,s.c,r,u){s.copy(c=it)}
 fun extra(n:String,r:ClosedFloatingPointRange<Float>,u:String)=K(n,s.extra,r,u){s.copy(extra=it)}
 val attack=K("Attack",s.attack,.1f..100f,"ms"){s.copy(attack=it)}
 val release=K("Release",s.release,10f..1000f,"ms"){s.copy(release=it)}
 val mix=K("Mix",s.mix*100,0f..100f,"%"){s.copy(mix=it/100)}
 val knobs=when(s.kind){
  Inserts.Kind.DYNAMIC_EQ->listOf(a("Freq",20f..18000f,"Hz"),b("Threshold",-60f..0f,"dB"),c("Q",.1f..12f,""),extra("Range",0f..18f,"dB"),attack,release,mix)
  Inserts.Kind.DEESSER->listOf(a("Freq",2000f..12000f,"Hz"),b("Threshold",-60f..0f,"dB"),extra("Range",0f..18f,"dB"),attack,release,mix)
  Inserts.Kind.MULTIBAND->listOf(a("Threshold",-48f..0f,"dB"),b("Ratio",1f..20f,":1"),c("Makeup",-6f..12f,"dB"),extra("Low X",100f..500f,"Hz"),K("High X",s.extra2,1500f..8000f,"Hz"){s.copy(extra2=it)},attack,release,mix)
  Inserts.Kind.GATE->emptyList()
  Inserts.Kind.LIMITER->listOf(a("Ceiling",-12f..-.1f,"dBFS"),b("Input",0f..18f,"dB"),release)
  Inserts.Kind.REVERB->if(s.model==ReferenceMixPresets.AMBIENCE)listOf(K("Size",s.a*10,1f..10f,""){s.copy(a=it/10)},K("Width",s.extra*10,0f..10f,""){s.copy(extra=it/10)},c("Dampening",200f..16000f,"Hz"),b("Decay",.1f..5f,"s"),mix)else listOf(K("Room",s.a*100,10f..100f,"%"){s.copy(a=it/100)},b("Decay",.1f..5f,"s"),K("Damping",s.c*100,0f..95f,"%"){s.copy(c=it/100)},mix)
  Inserts.Kind.DELAY->(if(DelaySync.mode(s)==0)listOf(a("Time",10f..2000f,"ms"))else emptyList())+listOf(K("Feedback",s.b*100,0f..80f,"%"){s.copy(b=it/100)})+(if(s.model==ReferenceMixPresets.FILTERED_DELAY)listOf(K("High Pass",s.attack,20f..2000f,"Hz"){s.copy(attack=it)},K("Low Pass",s.release,1000f..20000f,"Hz"){s.copy(release=it)},K("Wet",s.mix*100,0f..100f,"%"){s.copy(mix=it/100)},c("Volume",-18f..6f,"dB"),K("Spread",s.extra*100,0f..100f,"%"){s.copy(extra=it/100)})else listOf(K("Damping",s.extra*100,0f..95f,"%"){s.copy(extra=it/100)},mix))
  Inserts.Kind.CHORUS->if(s.model==ReferenceMixPresets.STEREO_TREMOLO)listOf(a("Speed",0f..100f,"%"),c("Spread",0f..180f,"°"),b("Depth",0f..100f,"%"),mix)else listOf(a("Rate",.1f..5f,"Hz"),b("Depth",1f..12f,"ms"),mix)
  Inserts.Kind.SATURATOR->listOf(a("Drive",0f..24f,"dB"),b("Output",-18f..6f,"dB"),mix)
  Inserts.Kind.WIDTH->if(s.model==ReferenceMixPresets.GAIN)listOf(a("Gain",-24f..24f,"dB"))else listOf(K("Width",s.a*100,0f..200f,"%"){s.copy(a=it/100)},mix)
  else->emptyList()
 }
 if(s.kind in listOf(Inserts.Kind.MULTIBAND,Inserts.Kind.GATE,Inserts.Kind.LIMITER))GainReductionMeter(gr)
 if(s.kind==Inserts.Kind.DELAY){
  val sync=DelaySync.mode(s)!=0
  Text("Projeto: "+String.format(java.util.Locale.ROOT,"%.2f BPM",bpm.toDouble()),fontSize=12.sp)
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
   FilterChip(!sync,{change{it.copy(extra2=0f)}},{Text("MS")},enabled=on)
   FilterChip(sync,{if(!sync)change{it.copy(extra2=1f)}},{Text("BPM · Sync")},enabled=on)
  }
  if(sync){
   Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){DelaySync.labels.drop(1).forEachIndexed{i,label->FilterChip(DelaySync.mode(s)==i+1,{change{it.copy(extra2=(i+1).toFloat())}},{Text(label)},enabled=on)}}
   Text("Tempo: "+String.format(java.util.Locale.ROOT,"%.2f ms",DelaySync.resolve(s,bpm).a),fontSize=12.sp)
  }
  if(s.model==ReferenceMixPresets.FILTERED_DELAY)Text("Dry 100% · Wet independente · spread por diferença temporal estéreo",fontSize=11.sp) else Row{Switch(s.c>=.5f,{v->change{it.copy(c=if(v)1f else 0f)}},enabled=on);Text("Ping-pong")}
 }
 if(s.kind==Inserts.Kind.SATURATOR){
  Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("Soft","Round","Clip","Válvula","Console","Fita").forEachIndexed{i,n->FilterChip(selected=s.c.toInt()==i,onClick={change{it.copy(c=i.toFloat())}},label={Text(n)},enabled=on)}}
  if(s.c>=3f)Text("EFG Analog · curvas criativas com compensação aproximada de pequeno sinal. Não é emulação de circuito ou oversampling.",fontSize=11.sp)
 }
 if(s.kind==Inserts.Kind.MULTIBAND)Text("Três envelopes independentes · controles compartilhados",fontSize=11.sp)
 if(s.kind==Inserts.Kind.LIMITER)Text("Limitador de pico de amostra · não True Peak",fontSize=11.sp)
 if(s.kind==Inserts.Kind.DYNAMIC_EQ)Text("Uma banda dinâmica de atenuação · detector por frequência",fontSize=11.sp)
 if(s.kind==Inserts.Kind.REVERB||s.kind==Inserts.Kind.DELAY)Text("Processamento estéreo · cauda de até 8 s no render",fontSize=11.sp)
 knobs.chunked(3).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){row.forEach{k->FxKnob(k.label,k.value,k.range,k.unit,on){v->change{k.edit(v)}}}}}
}
