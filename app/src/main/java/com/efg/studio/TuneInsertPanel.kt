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
@Composable fun TuneInsertPanel(s:Inserts.Slot,key:String,enabled:Boolean,change:((Inserts.Slot)->Inserts.Slot)->Unit){
 val on=enabled&&s.enabled;val auto=s.c>=.5f;val effective=TuneInsert.resolve(s,key);val set=TuneInsert.settings(effective)
 Row(verticalAlignment=Alignment.CenterVertically){Text("Tom automático do projeto",Modifier.weight(1f));Switch(auto,{v->change{if(v)it.copy(c=1f)else effective.copy(c=0f)}},enabled=on)}
 Text(if(auto)"Projeto: "+key+" · "+set.scale.label else "Tom manual",fontSize=12.sp)
 if(auto&&set.scale==TuneCorrection.Scale.CHROMATIC)Text("Tom não definido · escala cromática",fontSize=11.sp)
 Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){TuneCorrection.Scale.entries.forEach{scale->FilterChip(set.scale==scale,{change{it.copy(b=scale.ordinal.toFloat())}},{Text(scale.label)},enabled=on&&!auto)}}
 if(set.scale!=TuneCorrection.Scale.CHROMATIC)Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){TuneCorrection.roots.forEachIndexed{i,label->FilterChip(set.root==i,{change{it.copy(a=i.toFloat())}},{Text(label)},enabled=on&&!auto)}}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){FxKnob("Intensidade",s.mix*100,0f..100f,"%",on){v->change{it.copy(mix=v/100)}};FxKnob("Resposta",s.attack,5f..250f,"ms",on){v->change{it.copy(attack=v)}}}
 Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Preservar timbre · experimental");Text("Compensação suave do envelope espectral",fontSize=11.sp)};Switch(s.extra>=.5f,{v->change{it.copy(extra=if(v)1f else 0f)}},enabled=on)}
 Text("Voz monofônica · WAV original seco · atraso nominal 16 ms. Compensação nominal na reprodução/exportação; retorno REC sem PDC. Preservação precisa de formantes ainda em validação.",fontSize=11.sp)
}
