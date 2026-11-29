package com.efg.studio
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

@OptIn(ExperimentalFoundationApi::class)
@Composable fun StudioSlotsStrip(channel:Int,state:MixRack.Channel,enabled:Boolean,modifier:Modifier=Modifier,edit:((List<Inserts.Slot>)->List<Inserts.Slot>)->Unit,open:(String)->Unit,onPresets:()->Unit){
 val c=MaterialTheme.colorScheme
 var library by remember(channel){mutableStateOf(false)}
 var category by remember(channel){mutableStateOf("")}
 var levelId by remember(channel){mutableStateOf<String?>(null)}
 val latestEdit by rememberUpdatedState(edit)
 val latestSlots by rememberUpdatedState(state.inserts)
 Column(modifier.background(c.surface,RoundedCornerShape(8.dp)).border(1.dp,c.outline,RoundedCornerShape(8.dp)).padding(3.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
  Row(Modifier.fillMaxWidth().height(25.dp),verticalAlignment=Alignment.CenterVertically){
   Text((if(channel==0)"Master" else "Canal %02d".format(channel))+" · "+state.name,Modifier.weight(1f),fontWeight=FontWeight.SemiBold,fontSize=11.sp,maxLines=1)
   Text(if(state.fxBypass)"FX OFF" else state.inserts.size.toString()+"/10",fontSize=10.sp,color=if(state.fxBypass)c.error else c.primary)
   Text("▤ Presets",Modifier.clickable(enabled=enabled){onPresets()}.semantics{contentDescription="Presets da cadeia de efeitos"}.padding(horizontal=6.dp,vertical=4.dp),fontSize=10.sp,color=c.primary,fontWeight=FontWeight.SemiBold)
  }
  BoxWithConstraints(Modifier.fillMaxWidth()){
   val width=((maxWidth-18.dp)/10).coerceAtLeast(26.dp)
   val step=with(LocalDensity.current){(width+2.dp).toPx()}
   Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(2.dp)){
    for(i in 0 until MixRack.SLOTS){
     val s=state.inserts.getOrNull(i)
     key(s?.id?:"empty-$i"){
      val label=s?.let{FxPresets.label(it)}?:"Slot "+(i+1)
      Column(Modifier.width(width).height(100.dp).background(c.background,RoundedCornerShape(5.dp)).border(1.dp,if(s?.enabled==true)c.primary else c.outline,RoundedCornerShape(5.dp)),horizontalAlignment=Alignment.CenterHorizontally){
       Box(Modifier.fillMaxWidth().height(20.dp).clickable(enabled=enabled){if(s==null){library=true}else edit{all->all.map{if(it.id==s.id)it.copy(enabled=!it.enabled)else it}}}.semantics{contentDescription=if(s==null)"Adicionar plugin no slot "+(i+1) else if(s.enabled)"Desativar "+label else "Ativar "+label},contentAlignment=Alignment.Center){
        Text(if(s==null)"+" else if(s.enabled)"●" else "○",fontSize=16.sp,lineHeight=18.sp,color=if(s==null||s.enabled)c.primary else c.onSurfaceVariant)
       }
       Box(Modifier.weight(1f).fillMaxWidth().clickable(enabled=s!=null||enabled){if(s!=null)open(s.id)else library=true}.then(if(s!=null&&enabled)Modifier.pointerInput(s.id,step){
        var travel=0f
        detectDragGesturesAfterLongPress(onDragStart={travel=0f},onDragCancel={travel=0f},onDragEnd={
         val from=latestSlots.indexOfFirst{it.id==s.id}
         if(from>=0){val to=(from+(travel/step).roundToInt()).coerceIn(0,latestSlots.lastIndex);latestEdit{all->all.toMutableList().also{a->val at=a.indexOfFirst{it.id==s.id};if(at>=0){val moved=a.removeAt(at);a.add(to.coerceIn(0,a.size),moved)}}}}
        }){p,d->p.consume();travel+=d.x}
       }else Modifier).semantics{contentDescription=label},contentAlignment=Alignment.Center){
        Text(label,fontSize=10.sp,maxLines=1,softWrap=false,modifier=Modifier.layout{measurable,constraints->
         val p=measurable.measure(Constraints(maxWidth=constraints.maxHeight,maxHeight=constraints.maxWidth))
         layout(p.height,p.width){p.placeWithLayer((p.height-p.width)/2,(p.width-p.height)/2){rotationZ=-90f}}
        }.basicMarquee())
       }
       if(s!=null)Box(Modifier.fillMaxWidth().height(17.dp).clickable(enabled=enabled&&s.enabled){levelId=s.id}.semantics{contentDescription="Mix do slot de "+label},contentAlignment=Alignment.Center){Text((Inserts.intensity(s)*100).roundToInt().toString()+"%",fontSize=9.sp,lineHeight=10.sp,color=c.primary)}
      }
     }
    }
   }
  }
 }
 if(library)AlertDialog(onDismissRequest={library=false},title={Text("Plugins · "+state.name)},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState())){ThemedPluginLibrary(category,{category=it},enabled&&state.inserts.size<MixRack.SLOTS,allowTune=channel!=0){kind,model->edit{all->if(all.size<MixRack.SLOTS)all+PluginVariants.create(java.util.UUID.randomUUID().toString(),kind,model)else all};library=false}}},confirmButton={TextButton(onClick={library=false}){Text("Fechar")}})
 levelId?.let{id->state.inserts.firstOrNull{it.id==id}?.let{s->AlertDialog(onDismissRequest={levelId=null},title={Text(FxPresets.label(s))},text={Column{Text("Mix do slot (Dry/Wet): "+(Inserts.intensity(s)*100).roundToInt()+"%");Slider(Inserts.intensity(s).coerceIn(0f,1f),{value->edit{all->all.map{if(it.id==id)Inserts.intensity(it,value)else it}}},enabled=enabled&&s.enabled)}},confirmButton={TextButton(onClick={levelId=null}){Text("Concluir")}})}}
}
