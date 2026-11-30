package com.efg.studio
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
@Composable fun TuneInsertPanel(s:Inserts.Slot,key:String,enabled:Boolean,reading:TuneInsert.Reading?=null,analyzing:Boolean=false,dryMonitor:Boolean=false,change:((Inserts.Slot)->Inserts.Slot)->Unit){
 val on=enabled&&s.enabled;val auto=s.c>=.5f;val effective=TuneInsert.resolve(s,key);val set=TuneInsert.settings(effective)
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){TuneInsert.Character.entries.forEach{mode->FilterChip(kotlin.math.abs(s.mix-mode.amount)<.001f&&kotlin.math.abs(s.attack-mode.speed)<.01f&&s.blend>=.999f,{change{TuneInsert.character(it,mode)}},{Text(mode.label)},enabled=on)}}
 Text("Hard Tune: correção 100%, resposta mínima e mix do slot 100%.",fontSize=11.sp)
 if(dryMonitor)Text("Retorno limpo ativo: o fone não recebe afinação. Desative Retorno limpo em Projeto para ouvir FX.",color=MaterialTheme.colorScheme.error,fontSize=11.sp)
 if(analyzing){if(reading==null)Text("Aguardando voz monofônica detectável neste insert…",fontSize=12.sp)else{Text("Entrada: "+VocalPitch.note(kotlin.math.round(reading.inputMidi).toInt())+" → alvo: "+VocalPitch.note(reading.targetMidi),fontSize=12.sp);Text(String.format(java.util.Locale.ROOT,"%.1f Hz · comando %+.0f cents · confiança %.0f%%",reading.inputHz,reading.correctionCents,reading.confidence*100),fontSize=11.sp)}}else Text("Use Analisar este FX para verificar a nota detectada e a correção solicitada.",fontSize=11.sp)
 if(s.blend<.999f)Text("Mix do slot abaixo de 100%: a voz original é misturada à afinada.",fontSize=11.sp)
 Row(verticalAlignment=Alignment.CenterVertically){Text("Tom automático do projeto",Modifier.weight(1f));Switch(auto,{v->change{if(v)it.copy(c=1f)else effective.copy(c=0f)}},enabled=on)}
 Text(if(auto)"Projeto: "+key+" · "+set.scale.label else "Tom manual",fontSize=12.sp)
 if(auto&&set.scale==TuneCorrection.Scale.CHROMATIC)Text("Tom não definido · cromática corrige só para o semitom mais próximo. Escolha o tom do beat para correção musical forte.",fontSize=11.sp)
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){TuneCorrection.Scale.entries.forEach{scale->FilterChip(set.scale==scale,{change{it.copy(b=scale.ordinal.toFloat())}},{Text(scale.label)},enabled=on&&!auto)}}
 if(set.scale!=TuneCorrection.Scale.CHROMATIC)Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){TuneCorrection.roots.forEachIndexed{i,label->FilterChip(set.root==i,{change{it.copy(a=i.toFloat())}},{Text(label)},enabled=on&&!auto)}}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){FxKnob("Correção",s.mix*100,0f..100f,"%",on){v->change{it.copy(mix=v/100)}};FxKnob("Resposta",s.attack,0f..250f,"ms",on){v->change{it.copy(attack=v)}}}
 Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Preservar timbre · experimental");Text("Compensação suave do envelope espectral",fontSize=11.sp)};Switch(s.extra>=.5f,{v->change{it.copy(extra=if(v)1f else 0f)}},enabled=on)}
 Text("Voz monofônica · WAV original seco · atraso nominal 16 ms. Compensação nominal na reprodução/exportação; retorno REC sem PDC. Preservação precisa de formantes ainda em validação.",fontSize=11.sp)
}
