package com.efg.studio
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun ProjectLibraryPanel(entries:List<ProjectLibrary.Entry>,activeId:String,idle:Boolean,playing:Boolean,position:Int,onNew:()->Unit,onOpen:(String)->Unit,onListen:(String)->Unit,onPause:()->Unit,onEdit:(ProjectLibrary.Entry)->Unit,onFavorite:(String)->Unit,modifier:Modifier=Modifier){
 val c=MaterialTheme.colorScheme
 var query by remember{mutableStateOf("")};var stage by remember{mutableStateOf("")};var album by remember{mutableStateOf("")};var playlist by remember{mutableStateOf("")};var favorites by remember{mutableStateOf(false)};var organization by remember{mutableStateOf(false)}
 val albums=entries.map{it.album}.filter{it.isNotBlank()}.distinctBy{it.lowercase(java.util.Locale.ROOT)}.sorted()
 val playlists=entries.flatMap{it.playlists}.distinctBy{it.lowercase(java.util.Locale.ROOT)}.sorted()
 val filtered=ProjectLibrary.filter(entries,query,stage,album,playlist,favorites)
 Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){
   Column(Modifier.weight(1f)){Text("Minha biblioteca",fontSize=23.sp,fontWeight=FontWeight.Bold);Text("Projetos · álbuns · playlists",fontSize=12.sp,color=c.onSurfaceVariant)}
   Button(onClick=onNew,enabled=idle,contentPadding=PaddingValues(horizontal=12.dp)){Text("+ Novo")}
  }
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
   listOf("Projetos" to entries.size,"Em andamento" to entries.count{it.stage!="Finalizada"},"Finalizadas" to entries.count{it.stage=="Finalizada"}).forEach{(label,n)->
    Column(Modifier.weight(1f).background(c.surface,RoundedCornerShape(10.dp)).border(1.dp,c.outline,RoundedCornerShape(10.dp)).padding(8.dp)){Text(n.toString(),fontSize=20.sp,color=c.primary,fontWeight=FontWeight.Bold);Text(label,fontSize=10.sp,maxLines=2)}
   }
  }
  OutlinedTextField(query,{query=it.take(100)},placeholder={Text("Buscar música, álbum ou playlist")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp))
  Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
   FilterChip(stage.isEmpty(),{stage=""},{Text("Todas")});ProjectLibrary.stages.forEach{s->FilterChip(stage==s,{stage=if(stage==s)"" else s},{Text(s)})}
  }
  Row(verticalAlignment=Alignment.CenterVertically){OutlinedButton(onClick={organization=!organization}){Text(if(organization)"Recolher filtros" else "Álbuns / Playlists")};Spacer(Modifier.weight(1f));FilterChip(favorites,{favorites=!favorites},{Text("★ Favoritas")})}
  if(organization){
   Text("Álbuns",fontSize=12.sp,fontWeight=FontWeight.Bold)
   Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){FilterChip(album.isEmpty(),{album=""},{Text("Todos")});albums.forEach{s->FilterChip(album==s,{album=if(album==s)"" else s},{Text(s)})}}
   Text("Playlists",fontSize=12.sp,fontWeight=FontWeight.Bold)
   Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){FilterChip(playlist.isEmpty(),{playlist=""},{Text("Todas")});playlists.forEach{s->FilterChip(playlist==s,{playlist=if(playlist==s)"" else s},{Text(s)})}}
   Text("Crie um álbum ou playlist em Organizar.",fontSize=11.sp,color=c.onSurfaceVariant)
  }
  Text(filtered.size.toString()+" projetos · progresso salvo no aparelho",fontSize=11.sp,color=c.onSurfaceVariant)
  if(filtered.isEmpty())Text("Nenhum projeto neste filtro.",modifier=Modifier.padding(12.dp),color=c.onSurfaceVariant)
  filtered.forEach{e->
   val shape=RoundedCornerShape(13.dp);val isPlaying=playing&&e.id==activeId
   Column(Modifier.fillMaxWidth().background(c.surface,shape).border(1.dp,if(e.id==activeId)c.primary else c.outline,shape).padding(10.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.size(40.dp).background(c.primary.copy(alpha=.14f),RoundedCornerShape(9.dp)),contentAlignment=Alignment.Center){Text("♫",fontSize=24.sp,color=c.primary)}
     Spacer(Modifier.width(9.dp));Column(Modifier.weight(1f)){Text(e.name,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis);Text(e.stage+(if(e.id==activeId)" · sessão atual" else ""),fontSize=11.sp,color=c.primary)}
     TextButton(onClick={onFavorite(e.id)},enabled=idle,contentPadding=PaddingValues(horizontal=4.dp)){Text(if(e.favorite)"★" else "☆",fontSize=20.sp)}
    }
    Text((if(e.audioCount>0)TimelineMath.clock(e.durationMs)+" · "+e.audioCount+" clipes" else if(e.audioCount<0)"Áudio ainda não indexado" else "Sem áudio na sessão")+(if(e.album.isNotBlank())" · "+e.album else ""),fontSize=11.sp,color=c.onSurfaceVariant)
    if(e.playlists.isNotEmpty())Text(e.playlists.joinToString(" · "),fontSize=11.sp,color=c.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
    if(e.updated>0)Text("Salvo "+java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(java.util.Date(e.updated)),fontSize=10.sp,color=c.onSurfaceVariant)
    if(isPlaying)LinearProgressIndicator(progress={(position.toFloat()/e.durationMs.coerceAtLeast(1)).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth())
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically){
     OutlinedButton(onClick={if(isPlaying)onPause()else onListen(e.id)},enabled=isPlaying||idle&&e.audioCount!=0,modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=3.dp)){Text(if(isPlaying)"Ⅱ Parar" else "▶ Ouvir",fontSize=11.sp)}
     OutlinedButton(onClick={onEdit(e)},enabled=idle,modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=3.dp)){Text("Organizar",fontSize=11.sp)}
     Button(onClick={onOpen(e.id)},enabled=idle,modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=3.dp)){Text("Editar",fontSize=11.sp)}
    }
   }
  }
  Spacer(Modifier.height(8.dp))
 }
}
@Composable fun OrganizeProjectDialog(entry:ProjectLibrary.Entry,onDismiss:()->Unit,onSave:(ProjectLibrary.Entry)->Unit){
 var name by remember(entry.id){mutableStateOf(entry.name)};var stage by remember(entry.id){mutableStateOf(entry.stage)};var album by remember(entry.id){mutableStateOf(entry.album)};var playlists by remember(entry.id){mutableStateOf(entry.playlists.joinToString(", "))}
 AlertDialog(onDismissRequest=onDismiss,title={Text("Organizar projeto")},text={Column(Modifier.heightIn(max=390.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
  OutlinedTextField(name,{name=it.take(64)},label={Text("Nome")},singleLine=true)
  Text("Etapa de produção",fontWeight=FontWeight.Bold,fontSize=12.sp)
  ProjectLibrary.stages.forEach{s->Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth().clickable{stage=s}){RadioButton(stage==s,{stage=s});Text(s,fontSize=13.sp)}}
  OutlinedTextField(album,{album=it.take(64)},label={Text("Álbum / EP")},singleLine=true)
  OutlinedTextField(playlists,{playlists=it.take(1000)},label={Text("Playlists")},supportingText={Text("Separe os nomes por vírgula. Ex.: Singles, Rap, Revisar")})
 }},confirmButton={TextButton(onClick={onSave(entry.copy(name=name.trim(),stage=ProjectLibrary.stage(stage),album=album.trim(),playlists=ProjectLibrary.playlists(playlists)))},enabled=name.isNotBlank()){Text("Salvar")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancelar")}})
}
