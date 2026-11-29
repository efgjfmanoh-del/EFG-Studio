package com.efg.studio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*
@Composable fun VariantPanel(s:Inserts.Slot,output:SignalMeter.Level?,enabled:Boolean,change:((Inserts.Slot)->Inserts.Slot)->Unit){
 val compact=LocalCompactPlugin.current
 val m=s.model;val accent=when(m){PluginVariants.PASSIVE->Color(0xFFE6C48F);PluginVariants.GRAPHIC->Color(0xFF87B7EF);PluginVariants.MULTI->Color(0xFFF49B65);PluginVariants.AIR->Color(0xFFB7E6FF);in PluginVariants.mods->Color(0xFF70DCCC);else->Color(0xFFE8AC68)}
 val base=when(m){PluginVariants.PASSIVE->Color(0xFF51402B);PluginVariants.GRAPHIC->Color(0xFF183A66);PluginVariants.MULTI->Color(0xFF422127);PluginVariants.AIR->Color(0xFF27445B);in PluginVariants.mods->Color(0xFF173B39);else->Color(0xFF42291E)}
 var selected by remember(s.id){mutableIntStateOf(0)}
 val shape=RoundedCornerShape(8.dp)
 @Composable fun knob(label:String,v:Float,r:ClosedFloatingPointRange<Float>,unit:String,f:(Inserts.Slot,Float)->Inserts.Slot){FxKnob(label,v,r,unit,enabled){x->change{f(it,x)}}}
 @Composable fun mix(){knob("Mix",s.mix*100,0f..100f,"%"){a,v->a.copy(mix=v/100)}}
 @Composable fun bandKnob(id:String,label:String,atten:Boolean){val b=PluginVariants.band(s,id);knob(label,abs(b.gain),0f..12f,"dB"){a,v->PluginVariants.edit(a,id){it.copy(gain=if(atten)-v else v)}}}
 Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(base,Color(0xFF15171A))),shape).border(1.dp,accent,shape).padding(if(compact)5.dp else 8.dp),verticalArrangement=Arrangement.spacedBy(if(compact)2.dp else 5.dp)){
 Text(PluginVariants.names[m]?:"EFG",color=accent,fontSize=if(compact)13.sp else 19.sp,fontWeight=FontWeight.Bold)
 Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("L" to output?.peakL,"R" to output?.peakR).forEach{(label,db)->Box(Modifier.weight(1f).height(if(compact)48.dp else 76.dp).background(Color(0xFFE3BD84),shape).border(2.dp,Color(0xFF342619),shape)){
 Canvas(Modifier.fillMaxSize()){val cx=size.width*.5f;val cy=size.height*.96f;val r=min(size.width*.45f,size.height*.85f);fun p(a:Float,d:Float):Offset{val t=a*PI.toFloat()/180;return Offset(cx+cos(t)*d,cy+sin(t)*d)};for(i in 0..24){val a=-150f+i*5;drawLine(if(i>20)Color.Red else Color.DarkGray,p(a,r),p(a,r-5.dp.toPx()),1.dp.toPx())};val a=-150f+120f*((db?:-60f)+60f).coerceIn(0f,60f)/60f;drawLine(Color.Black,Offset(cx,cy),p(a,r),2.dp.toPx())}
 Text(label+" "+(db?.let{String.format(java.util.Locale.ROOT,"%.1f dBFS",it)}?:"—"),Modifier.align(Alignment.TopCenter).padding(3.dp),color=Color.Black,fontSize=10.sp)
 }}}
 when(m){
 PluginVariants.PASSIVE->{Text("LOW FREQUENCY",color=accent);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){bandKnob("lb","Boost",false);bandKnob("la","Atten",true)}
 knob("Low",PluginVariants.band(s,"lb").hz,20f..500f,"Hz"){a,v->PluginVariants.edit(PluginVariants.edit(a,"lb"){it.copy(hz=v)},"la"){it.copy(hz=v*2)}}
 Text("HIGH FREQUENCY",color=accent);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){bandKnob("hb","Boost",false);bandKnob("ha","Atten",true)}
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){knob("High",PluginVariants.band(s,"hb").hz,3000f..16000f,"Hz"){a,v->PluginVariants.edit(a,"hb"){it.copy(hz=v)}};knob("Atten Hz",PluginVariants.band(s,"ha").hz,5000f..20000f,"Hz"){a,v->PluginVariants.edit(a,"ha"){it.copy(hz=v)}};knob("Bandwidth",PluginVariants.band(s,"hb").q,.2f..2f,"Q"){a,v->PluginVariants.edit(a,"hb"){it.copy(q=v)}}};knob("Output",s.a,-12f..12f,"dB"){a,v->a.copy(a=v)}}
 PluginVariants.GRAPHIC->{PluginVariants.freqs.forEachIndexed{i,h->val b=PluginVariants.band(s,"g"+i);Row(verticalAlignment=Alignment.CenterVertically){Text(h.toInt().toString(),Modifier.width(42.dp),color=accent,fontSize=10.sp);Slider(b.gain.coerceIn(-12f,12f),{v->change{PluginVariants.edit(it,"g"+i){x->x.copy(gain=v)}}},valueRange=-12f..12f,enabled=enabled,modifier=Modifier.weight(1f).height(if(compact)22.dp else 30.dp));Text("%.1f".format(b.gain),fontSize=10.sp,color=accent)}};Row(verticalAlignment=Alignment.CenterVertically){Text("Fixed Q",color=accent);Switch(s.extra>=.5f,{v->change{it.copy(extra=if(v)1f else 0f)}},enabled=enabled)};knob("Output",s.a,-12f..12f,"dB"){a,v->a.copy(a=v)}}
 PluginVariants.MULTI->{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){listOf("LOW","MID","HIGH").forEachIndexed{i,label->FilterChip(selected==i,{selected=i},label={Text(label)})}};val id="sat"+selected;val b=PluginVariants.band(s,id);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){knob("Drive",b.gain,0f..18f,"dB"){a,v->PluginVariants.edit(a,id){it.copy(gain=v)}};knob("Mix",b.range/18*100,0f..100f,"%"){a,v->PluginVariants.edit(a,id){it.copy(range=v*.18f)}};mix()};Row{listOf("Soft","Tube","Tape","Clip","Fuzz").forEachIndexed{i,label->TextButton(onClick={change{PluginVariants.edit(it,id){x->x.copy(q=(i+1).toFloat())}}},enabled=enabled,contentPadding=PaddingValues(2.dp)){Text(label,fontSize=10.sp,color=if(b.q.roundToInt()==i+1)accent else MaterialTheme.colorScheme.onSurface)}}};Row{Text("Banda",color=accent);Switch(b.enabled,{v->change{PluginVariants.edit(it,id){x->x.copy(enabled=v)}}},enabled=enabled)};Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){knob("Low X",s.a,80f..1000f,"Hz"){a,v->a.copy(a=v)};knob("High X",s.b,1500f..10000f,"Hz"){a,v->a.copy(b=v)}}}
 PluginVariants.AIR->{Text("DYNAMIC HIGH FREQUENCY EXCITER",color=accent,fontSize=11.sp);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){knob("Mid Air",s.a,0f..100f,"%"){a,v->a.copy(a=v)};knob("High Air",s.b,0f..100f,"%"){a,v->a.copy(b=v)}};Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){knob("Trim",s.c,-12f..12f,"dB"){a,v->a.copy(c=v)};mix()}}
 in PluginVariants.drives->{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){knob("Drive",s.a,0f..30f,"dB"){a,v->a.copy(a=v)};knob("Output",s.b,-24f..6f,"dB"){a,v->a.copy(b=v)};mix()};Row(verticalAlignment=Alignment.CenterVertically){Text("PUSH +14 dB",color=accent);Switch(s.extra2>=.5f,{v->change{it.copy(extra2=if(v)1f else 0f)}},enabled=enabled)};listOf("Smooth","Tube","Tape","Clip","Fuzz").chunked(3).forEachIndexed{row,labels->Row{labels.forEachIndexed{i,label->val k=row*3+i;FilterChip(s.c.roundToInt()==k,{change{it.copy(c=k.toFloat())}},label={Text(label)},enabled=enabled)}}};Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){knob("Low Cut",s.attack,20f..1000f,"Hz"){a,v->a.copy(attack=v)};knob("Tone",s.extra,-1f..1f,""){a,v->a.copy(extra=v)};knob("High Cut",s.release,1000f..20000f,"Hz"){a,v->a.copy(release=v)}}}
 else->{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){knob("Rate",s.a,.05f..12f,"Hz"){a,v->a.copy(a=v)};knob("Depth",s.b,0f..100f,"%"){a,v->a.copy(b=v)};mix()};if(m=="flanger"||m=="phaser")knob("Feedback",s.extra*100,0f..75f,"%"){a,v->a.copy(extra=v/100)}}
 }
 }
}
