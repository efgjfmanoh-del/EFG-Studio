package com.efg.studio
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject

@Composable fun ConnectLyricEditor(raw:String,cursor:Int,canSeek:Boolean,canEdit:Boolean,change:(String)->Unit,seek:(Int)->Unit,modifier:Modifier=Modifier){
 val model=remember(raw){runCatching{ConnectLyrics.parse(JSONObject(raw))}.getOrNull()}
 if(model==null){Text("Não foi possível validar os vínculos. Manifesto original preservado.");return}
 val c=MaterialTheme.colorScheme;val list=rememberLazyListState()
 var follow by remember{mutableStateOf(true)};var edit by remember{mutableStateOf<ConnectLyrics.Line?>(null)}
 var draft by remember{mutableStateOf("")};var error by remember{mutableStateOf("")}
 val active=model.activeLine(cursor);val word=model.activeWord(cursor)
 val activeIndex=model.lines.indexOfFirst{it.index==active}
 LaunchedEffect(activeIndex,follow){if(follow&&activeIndex>=0&&activeIndex !in list.layoutInfo.visibleItemsInfo.map{it.index})list.scrollToItem(activeIndex)}
 val colors=listOf(Color(0xFF55BEEB),Color(0xFFC3A2F4),Color(0xFFE8B45B),Color(0xFF69D7BD))
 fun tint(section:String)=if(section.startsWith("Refrão",true))Color(0xFF35D995)else colors[(section.hashCode() and Int.MAX_VALUE)%colors.size]
 Column(modifier,verticalArrangement=Arrangement.spacedBy(4.dp)){
  Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){Text(TimelineMath.clock(cursor),color=c.primary,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));Text("Seguir",fontSize=11.sp);Switch(follow,{follow=it})}
  if(error.isNotEmpty())Text(error,color=c.error,fontSize=11.sp)
  LazyColumn(state=list,modifier=Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)){
   items(model.lines,key={it.index}){line->
    val color=tint(line.section);val isActive=active==line.index
    if(line.header){
     val block=model.placements.firstOrNull{it.first>line.index&&model.lines.none{h->h.header&&h.index in (line.index+1)..it.first}}
     Row(Modifier.fillMaxWidth().background(color.copy(alpha=.18f),RoundedCornerShape(8.dp)).padding(9.dp),horizontalArrangement=Arrangement.SpaceBetween){
      Text(line.section,color=color,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
      if(block!=null)TextButton(enabled=canSeek,onClick={seek(block.start)}){Text((if(block.locked)"🔒 "else if(!block.confirmed)"~ "else "")+TimelineMath.clock(block.start),fontSize=11.sp)}
     }
    }else{
     val start=model.start(line.index);val span=model.spans.firstOrNull{it.line==line.index}
     Row(Modifier.fillMaxWidth().background(if(isActive)color.copy(alpha=.22f)else c.surface,RoundedCornerShape(8.dp)).border(1.dp,if(isActive)color else c.outline,RoundedCornerShape(8.dp)).padding(8.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)){
      Column(Modifier.width(53.dp)){Text(line.number.toString(),color=color,fontSize=11.sp);if(start!=null)Text(TimelineMath.clock(start),fontSize=10.sp,color=c.onSurfaceVariant,modifier=Modifier.clickable(enabled=canSeek){seek(start)})else Text("—",fontSize=10.sp);if(span?.locked==true)Text("Fixado",fontSize=9.sp)}
      val annotated=buildAnnotatedString{append(line.text);if(word?.line==line.index){val token=Regex("\\S+").findAll(line.text).toList().getOrNull(word.word);if(token!=null)addStyle(SpanStyle(color=c.background,background=color,fontWeight=FontWeight.Bold),token.range.first,token.range.last+1)}}
      Text(annotated,modifier=Modifier.weight(1f).clickable(enabled=canEdit){edit=line;draft=line.text},fontSize=15.sp,lineHeight=23.sp,color=c.onSurface)
     }
    }
   }
  }
  edit?.let{line->AlertDialog(onDismissRequest={edit=null},title={Text("Linha "+line.number)},text={Column{OutlinedTextField(draft,{draft=it},label={Text("Letra")});Text("Horários confirmados e bloqueios são mantidos. Palavras alteradas precisam de novo alinhamento.",fontSize=11.sp);if(model.spans.none{it.line==line.index&&it.end!=null})TextButton(onClick={runCatching{ConnectLyrics.setStart(raw,line.index,cursor)}.onSuccess{change(it);edit=null}.onFailure{error=it.message?:"Horário inválido"}}){Text("Marcar início na agulha")}}},confirmButton={TextButton(onClick={runCatching{ConnectLyrics.editLine(raw,line.index,draft)}.onSuccess{change(it);edit=null}.onFailure{error=it.message?:"Edição inválida";edit=null}}){Text("Salvar")}},dismissButton={TextButton(onClick={edit=null}){Text("Cancelar")}})}
 }
}
