package com.efg.studio
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

@Composable fun MixerSlotsDock(channel:Int,state:MixRack.Channel,enabled:Boolean,modifier:Modifier,close:()->Unit,edit:((List<Inserts.Slot>)->List<Inserts.Slot>)->Unit,open:(String)->Unit,onPresets:()->Unit){
 val c=MaterialTheme.colorScheme
 var library by remember(channel){mutableStateOf(false)}
 var category by remember(channel){mutableStateOf("")}
 val latestEdit by rememberUpdatedState(edit)
 val latestSlots by rememberUpdatedState(state.inserts)
 val step=with(LocalDensity.current){82.dp.toPx()}
 Column(modifier.background(c.surface,RoundedCornerShape(8.dp)).border(1.dp,c.outline,RoundedCornerShape(8.dp)).padding(4.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){Text(if(channel==0)"MASTER" else "CANAL "+channel,fontSize=11.sp,color=c.primary,fontWeight=FontWeight.Bold);Text(state.name,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)}
   Text("×",Modifier.clickable{close()}.padding(8.dp),fontSize=19.sp)
  }
  Row(Modifier.fillMaxWidth().height(30.dp).background(c.background,RoundedCornerShape(5.dp)).clickable(enabled=enabled){onPresets()}.padding(horizontal=5.dp),verticalAlignment=Alignment.CenterVertically){Text("▤ Presets da mix",fontSize=10.sp,color=c.primary,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));Text("›",color=c.primary)}
  if(state.fxBypass)Text("Cadeia em bypass",fontSize=10.sp,color=c.error)
  Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(3.dp)){
   state.inserts.forEachIndexed{i,s->key(s.id){
    Column(Modifier.fillMaxWidth().height(79.dp).background(c.background,RoundedCornerShape(6.dp)).padding(horizontal=3.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){
      Text("≡",Modifier.width(24.dp).height(34.dp).pointerInput(s.id,enabled,step){
       if(enabled){var travel=0f;detectDragGesturesAfterLongPress(onDragStart={travel=0f},onDragCancel={travel=0f},onDragEnd={val from=latestSlots.indexOfFirst{it.id==s.id};if(from>=0){val to=(from+(travel/step).roundToInt()).coerceIn(0,latestSlots.lastIndex);latestEdit{all->all.toMutableList().also{a->val at=a.indexOfFirst{it.id==s.id};if(at>=0)a.add(to.coerceIn(0,a.lastIndex),a.removeAt(at))}}}}){p,d->p.consume();travel+=d.y}}
      },fontSize=18.sp,color=c.primary)
      Text(FxPresets.label(s),Modifier.weight(1f).clickable{open(s.id)},fontSize=10.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
      Text(if(s.enabled)"●" else "○",Modifier.clickable(enabled=enabled){edit{all->all.map{if(it.id==s.id)it.copy(enabled=!it.enabled)else it}}}.padding(4.dp),color=if(s.enabled)c.primary else c.onSurfaceVariant,fontSize=17.sp)
     }
     val amount=Inserts.intensity(s)
     Row(verticalAlignment=Alignment.CenterVertically){Text((amount*100).roundToInt().toString()+"%",fontSize=10.sp);Slider(amount.coerceIn(0f,1f),{v->edit{all->all.map{if(it.id!=s.id)it else Inserts.intensity(it,v)}}},enabled=enabled&&s.enabled,modifier=Modifier.weight(1f).height(36.dp))}
    }
   }}
   for(i in state.inserts.size until MixRack.SLOTS){Row(Modifier.fillMaxWidth().height(36.dp).border(1.dp,c.outline.copy(alpha=.45f),RoundedCornerShape(5.dp)).clickable(enabled=enabled){library=true}.padding(6.dp),verticalAlignment=Alignment.CenterVertically){Text("Slot "+(i+1),fontSize=11.sp,modifier=Modifier.weight(1f),color=c.onSurfaceVariant);Text("+",color=c.primary)}}
  }
 }
 if(library)AlertDialog(onDismissRequest={library=false},title={Text("Plugins · "+state.name)},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState())){ThemedPluginLibrary(category,{category=it},enabled&&state.inserts.size<MixRack.SLOTS,allowTune=channel!=0){kind,model->edit{it+PluginVariants.create(java.util.UUID.randomUUID().toString(),kind,model)};library=false}}},confirmButton={TextButton(onClick={library=false}){Text("Fechar")}})
}
