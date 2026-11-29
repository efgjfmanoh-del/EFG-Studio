package com.efg.studio
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.roundToInt

@Composable fun ClipParameterDialog(name:String,gain:Float,position:Float,limit:Float,enabled:Boolean,onApply:(Float,Float)->Unit,onClose:()->Unit,positionEnabled:Boolean=enabled,onGainChange:((Float)->Unit)?=null){
 val c=MaterialTheme.colorScheme
 var db by remember(name,gain){mutableFloatStateOf(gain)}
 var ms by remember(name,position){mutableFloatStateOf(position)}
 val range=limit.coerceAtLeast(1f)
 Dialog(onDismissRequest=onClose){
  Column(Modifier.fillMaxWidth().background(c.background,RoundedCornerShape(18.dp)).border(1.dp,c.outline,RoundedCornerShape(18.dp)).padding(16.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){
   Row(verticalAlignment=Alignment.CenterVertically){StudioGlyph("gain",c.primary);Spacer(Modifier.width(8.dp));Column(Modifier.weight(1f)){Text("Editar clipe",fontWeight=FontWeight.Bold,fontSize=19.sp);Text(name,color=c.onSurfaceVariant,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)};StudioIconButton("close","Fechar"){onClose()}}
   Column(Modifier.fillMaxWidth().background(c.surface,RoundedCornerShape(12.dp)).border(1.dp,c.outline,RoundedCornerShape(12.dp)).padding(12.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){Text("Ganho do clipe",fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));Text(String.format(java.util.Locale.ROOT,"%.1f dB",db),color=c.primary,fontWeight=FontWeight.SemiBold)}
    Slider(db.coerceIn(ClipGain.MIN_DB,ClipGain.MAX_DB),{db=it;onGainChange?.invoke(it)},enabled=enabled,valueRange=ClipGain.MIN_DB..ClipGain.MAX_DB,colors=SliderDefaults.colors(thumbColor=c.primary,activeTrackColor=c.primary,inactiveTrackColor=c.outline))
    OutlinedButton(onClick={db=0f;onGainChange?.invoke(0f)},enabled=enabled,modifier=Modifier.fillMaxWidth()){Text("Restaurar ganho")}
    HorizontalDivider(Modifier.padding(vertical=10.dp),color=c.outline)
    Row(verticalAlignment=Alignment.CenterVertically){Text("Deslocamento",fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));Text(TimelineMath.clock(ms.roundToInt()),color=c.primary)}
    Slider(ms.coerceIn(0f,range),{ms=it.coerceAtMost(limit)},enabled=positionEnabled,valueRange=0f..range,colors=SliderDefaults.colors(thumbColor=c.primary,activeTrackColor=c.primary,inactiveTrackColor=c.outline))
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick={ms=(ms-10f).coerceAtLeast(0f)},enabled=positionEnabled,modifier=Modifier.weight(1f)){Text("−10 ms")};OutlinedButton(onClick={ms=(ms+10f).coerceAtMost(limit)},enabled=positionEnabled,modifier=Modifier.weight(1f)){Text("+10 ms")}}
    Text("Ganho antes do mixer. Ajuste fino de posição independente do Snap. WAV original preservado.",fontSize=11.sp,color=c.onSurfaceVariant)
   }
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){OutlinedButton(onClick=onClose,modifier=Modifier.weight(1f)){Text(if(onGainChange!=null)"Fechar" else "Cancelar")};Button(onClick={onApply(db,ms)},enabled=enabled,modifier=Modifier.weight(1f)){Text("Aplicar")}}
  }
 }
}

private fun pluginGlyph(category:String)=when(category){"Equalizadores"->"eq";"Compressores"->"compress";"Saturação"->"wave";"Ambiência"->"echo";"Modulação"->"wave";"Limpeza de áudio"->"noise";else->"gain"}
@Composable fun ThemedPluginLibrary(expanded:String,onExpand:(String)->Unit,enabled:Boolean,allowTune:Boolean=true,onAdd:(Inserts.Kind,String)->Unit){
 val c=MaterialTheme.colorScheme
 Inserts.Kind.entries.filter{allowTune||it!=Inserts.Kind.TUNE}.groupBy{it.category}.forEach{(category,kinds)->
  val open=expanded==category
  Column(Modifier.fillMaxWidth().background(c.surface,RoundedCornerShape(12.dp)).border(1.dp,if(open)c.primary else c.outline,RoundedCornerShape(12.dp)).padding(8.dp)){
   Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable{onExpand(if(open)"" else category)}.padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
    StudioGlyph(pluginGlyph(category),c.primary)
    Spacer(Modifier.width(10.dp))
    Column(Modifier.weight(1f)){Text(category,fontWeight=FontWeight.SemiBold,fontSize=14.sp);Text((kinds.size+PluginVariants.choices(category).size).toString()+" efeitos",fontSize=11.sp,color=c.onSurfaceVariant)}
    Text(if(open)"▾" else "›",fontSize=20.sp,color=c.primary)
   }
   if(open)PluginVariants.choices(category).forEach{(kind,model)->
    HorizontalDivider(color=c.outline.copy(alpha=.6f))
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(enabled=enabled){onAdd(kind,model)}.padding(horizontal=4.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.size(34.dp).background(c.background,RoundedCornerShape(7.dp)),contentAlignment=Alignment.Center){StudioGlyph(pluginGlyph(category),c.primary)}
     Spacer(Modifier.width(8.dp))
     Column(Modifier.weight(1f)){Text(PluginVariants.names[model]?:model,fontSize=12.sp,color=c.onSurface);Text(if(model==PluginVariants.PASSIVE||model==PluginVariants.GRAPHIC)"EQ analógico" else category,fontSize=10.sp,color=c.onSurfaceVariant)}
     Text("+",fontSize=22.sp,color=c.primary)
    }
   }
   if(open)kinds.forEach{k->
    HorizontalDivider(color=c.outline.copy(alpha=.6f))
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable(enabled=enabled){onAdd(k,"")}.padding(horizontal=4.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.size(34.dp).background(c.background,RoundedCornerShape(7.dp)),contentAlignment=Alignment.Center){StudioGlyph(pluginGlyph(category),if(enabled)c.primary else c.onSurfaceVariant)}
     Spacer(Modifier.width(8.dp))
     Column(Modifier.weight(1f)){Text(k.label,fontSize=12.sp,color=c.onSurface);Text(category,fontSize=10.sp,color=c.onSurfaceVariant)}
     Text("+",fontSize=22.sp,color=if(enabled)c.primary else c.onSurfaceVariant)
    }
   }
  }
 }
}
