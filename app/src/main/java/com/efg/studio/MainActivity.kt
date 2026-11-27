package com.efg.studio
import android.Manifest
import android.content.pm.PackageManager
import android.media.*
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.util.UUID
import kotlin.concurrent.thread
import kotlin.math.*

class MainActivity:ComponentActivity(){
 private var paletteIndex by mutableIntStateOf(0)
 private var motion by mutableStateOf("Suave")
 private data class Palette(val name:String,val bg:Long,val card:Long,val line:Long,val fg:Long,val muted:Long,val accent:Long,val onAccent:Long)
 private val palettes=listOf(
  Palette("Godot Solarized",0xFF0B2530,0xFF103343,0xFF1D4A5E,0xFFE6EFF4,0xFF8FB0C0,0xFF4FB0D8,0xFF000000),
  Palette("Streetwear P&B",0xFF000000,0xFF0D0D0D,0xFF3A3A3A,0xFFFFFFFF,0xFF8C8C8C,0xFFFFFFFF,0xFF000000),
  Palette("Diaro Azul",0xFF000000,0xFF101010,0xFF262626,0xFFFFFFFF,0xFF9A9A9A,0xFF5AB4FF,0xFF000000),
  Palette("Laranja Rua",0xFF0A0A0A,0xFF161616,0xFF2E2E2E,0xFFF5F5F5,0xFF999999,0xFFFF6A1A,0xFF000000),
  Palette("Claro",0xFFF2F4F5,0xFFFFFFFF,0xFFD5DDE1,0xFF0B1A21,0xFF5D7480,0xFF1B8FBF,0xFFFFFFFF)
 )

 private data class Lane(val id:String,val name:String,val file:String="",val gain:Float=.7f,val pan:Float=0f,val muted:Boolean=false,val solo:Boolean=false,val start:Int=0,val hp:Boolean=false,val drive:Float=0f,val frames:Int=0,val peaks:List<Float> = emptyList())
 private val lanes=mutableStateListOf<Lane>()
 private val colors=listOf(0xFFE15C68,0xFF4F9DEB,0xFFB578E8,0xFF30BA8B,0xFFE1A54A,0xFF5DBCCB)
 private val prefs by lazy{getSharedPreferences("mix",MODE_PRIVATE)}
 private val mix by lazy{File(cacheDir,"mix.wav")}
 private var selected by mutableStateOf("")
 private var updateLabel by mutableStateOf("Atualizações")
 private lateinit var updates:UpdateCenter
 private var status by mutableStateOf("Adicione uma pista para começar.")
 private var busy by mutableStateOf(false)
 private var playing by mutableStateOf(false)
 private var recording by mutableStateOf(false)
 private var cursor by mutableIntStateOf(0)
 private var recStarted=0L
 private var recPosition=0
 @Volatile private var capture=false
 @Volatile private var closed=false
 @Volatile private var epoch=0
 private var player:MediaPlayer?=null
 private var target=""
 private val idle get()=!busy&&!recording&&!playing
 private fun path(l:Lane)=File(filesDir,l.file)
 private fun metadata(l:Lane):Lane=if(l.file.isNotBlank())try{val f=path(l);l.copy(frames=Wav.info(f).frames,peaks=Wav.peaks(f))}catch(_:Exception){l}else l
 private fun save(){
  val arr=JSONArray()
  lanes.forEach{l->arr.put(JSONObject().put("id",l.id).put("name",l.name).put("file",l.file).put("gain",l.gain.toDouble()).put("pan",l.pan.toDouble()).put("muted",l.muted).put("solo",l.solo).put("start",l.start).put("hp",l.hp).put("drive",l.drive.toDouble()))}
  prefs.edit().putString("lanes",arr.toString()).putString("selected",selected).putInt("theme",paletteIndex).putString("motion",motion).apply()
 }
 private fun load(){
  val raw=prefs.getString("lanes",null)
  if(raw!=null){try{val a=JSONArray(raw);for(i in 0 until a.length()){val o=a.getJSONObject(i)
   lanes.add(metadata(Lane(o.getString("id"),o.getString("name"),o.optString("file"),o.optDouble("gain",.7).toFloat(),o.optDouble("pan",0.0).toFloat(),o.optBoolean("muted"),o.optBoolean("solo"),o.optInt("start"),o.optBoolean("hp"),o.optDouble("drive",0.0).toFloat())))
  }}catch(_:Exception){status="Não foi possível ler a sessão; arquivos de áudio preservados."}}
  else{
   lanes.add(metadata(Lane("beat","Instrumental",if(File(filesDir,"beat.wav").exists())"beat.wav" else "",prefs.getFloat("bg",.7f),prefs.getFloat("bp",0f))))
   lanes.add(metadata(Lane("voice","Voz principal",if(File(filesDir,"voice.wav").exists())"voice.wav" else "",prefs.getFloat("vg",.8f),prefs.getFloat("vp",0f))))
  }
  selected=prefs.getString("selected",null)?.takeIf{v->lanes.any{it.id==v}} ?: lanes.firstOrNull()?.id.orEmpty()
 }
 private fun change(id:String,f:(Lane)->Lane){val i=lanes.indexOfFirst{it.id==id};if(i>=0){lanes[i]=f(lanes[i]);save()}}
 private fun add(name:String):Lane{val l=Lane(UUID.randomUUID().toString(),name);lanes.add(l);selected=l.id;save();return l}
 private fun audio(exclude:String=""):List<Wav.Track>{val hasSolo=lanes.any{it.solo&&!it.muted&&it.frames>0&&it.id!=exclude};return lanes.filter{it.id!=exclude&&it.frames>0&&!it.muted&&(!hasSolo||it.solo)}.map{Wav.Track(path(it),it.gain,it.pan,it.start,it.hp,it.drive)}}
 private fun stopPlayer(){player?.release();player=null;playing=false}
 private fun playFile(f:File,at:Int,done:()->Unit={}){
  stopPlayer();val p=MediaPlayer();player=p
  try{p.setDataSource(f.absolutePath);p.prepare();if(at>=p.duration){stopPlayer();done();return};if(at>0)p.seekTo(at);p.setOnCompletionListener{if(player===p){stopPlayer();done()}};p.start();playing=true}catch(e:Exception){stopPlayer();throw e}
 }
 private fun preview(){
  if(!idle)return
  val tracks=audio();if(tracks.isEmpty()){status="Nenhuma pista audível.";return}
  val at=cursor;val token=epoch;busy=true;status="Preparando mix…"
  thread{try{Wav.mix(tracks,mix);runOnUiThread{if(!closed&&token==epoch){busy=false;try{status="Reproduzindo.";playFile(mix,at){status="Fim da reprodução."}}catch(e:Exception){status="Erro: "+e.message}}}}
   catch(e:Exception){runOnUiThread{if(!closed&&token==epoch){busy=false;status="Erro: "+e.message}}}}
 }
 private val importer=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null&&idle){val id=target;val filename="audio-"+UUID.randomUUID()+".wav";val dest=File(filesDir,filename);busy=true;status="Importando…"
   thread{try{contentResolver.openInputStream(uri)!!.use{input->dest.outputStream().use{out->val buf=ByteArray(65536);var total=0L;while(true){val n=input.read(buf);if(n<0)break;total+=n;require(total<=120000000){"Arquivo muito grande"};out.write(buf,0,n)}}}
    val info=Wav.info(dest);val peaks=Wav.peaks(dest);runOnUiThread{if(!closed){change(id){it.copy(file=filename,frames=info.frames,peaks=peaks,start=0)};busy=false;status="Áudio importado."}}
   }catch(e:Exception){dest.delete();runOnUiThread{if(!closed){busy=false;status="Erro: "+e.message}}}}
  }
 }
 private val exporter=registerForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")){uri->
  if(uri!=null&&idle){val tracks=audio();busy=true;status="Exportando…";thread{try{Wav.mix(tracks,mix);contentResolver.openOutputStream(uri,"w")!!.use{out->mix.inputStream().use{it.copyTo(out)}};runOnUiThread{if(!closed){busy=false;status="Mix exportado."}}}catch(e:Exception){runOnUiThread{if(!closed){busy=false;status="Erro: "+e.message}}}}}
 }
 private val perm=registerForActivityResult(ActivityResultContracts.RequestPermission()){if(it)prepareRecord()else status="Microfone não autorizado."}
 private fun requestRecord(){
  if(!idle)return
  if(lanes.none{it.id==selected}||lanes.firstOrNull{it.id==selected}?.frames!=0){if(lanes.size>=32){status="Limite de 32 pistas.";return};add("Voz "+(lanes.size+1))}
  target=selected
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)prepareRecord()else perm.launch(Manifest.permission.RECORD_AUDIO)
 }
 private fun prepareRecord(){
  if(!idle)return
  val id=target;val at=cursor.coerceIn(0,599000);val tracks=audio(id);val token=epoch
  busy=true;status="Preparando gravação…"
  thread{try{if(tracks.isNotEmpty())Wav.mix(tracks,mix)
   runOnUiThread{if(!closed&&token==epoch){busy=false;startRecord(id,at,tracks.isNotEmpty())}}
  }catch(e:Exception){runOnUiThread{if(!closed&&token==epoch){busy=false;status="Erro: "+e.message}}}}
 }
 @Suppress("MissingPermission")
 private fun startRecord(id:String,at:Int,backing:Boolean){
  val min=AudioRecord.getMinBufferSize(Wav.RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
  if(min<=0){status="Microfone indisponível.";return}
  val rec=try{AudioRecord(MediaRecorder.AudioSource.MIC,Wav.RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,min.coerceAtLeast(8192))}catch(e:Exception){status="Erro: "+e.message;return}
  if(rec.state!=AudioRecord.STATE_INITIALIZED){rec.release();status="Microfone não inicializou.";return}
  try{rec.startRecording();check(rec.recordingState==AudioRecord.RECORDSTATE_RECORDING);if(backing)playFile(mix,at)}catch(e:Exception){stopPlayer();rec.release();status="Erro: "+e.message;return}
  capture=true;recording=true;recPosition=at;recStarted=SystemClock.elapsedRealtime();status="Gravando · use fones."
  val filename="take-"+UUID.randomUUID()+".wav";val f=File(filesDir,filename)
  thread{
   var frames=0;var ok=false;var peaks:List<Float> = emptyList()
   val message=try{RandomAccessFile(f,"rw").use{out->Wav.header(out,1,0);val b=ByteArray(4096);val limit=Wav.MAX_FRAMES-at*48
    while(capture&&frames<limit){val n=rec.read(b,0,minOf(b.size,(limit-frames)*2));if(n<0)error("Captura: "+n);val count=n and -2;out.write(b,0,count);frames+=count/2}
    Wav.header(out,1,frames)}
    require(frames>0);peaks=Wav.peaks(f);ok=true;"Take salvo."
   }catch(e:Exception){f.delete();"Erro: "+e.message}finally{capture=false;try{rec.stop()}catch(_:Exception){};rec.release()}
   runOnUiThread{if(!closed){stopPlayer();recording=false;if(ok)change(id){it.copy(file=filename,frames=frames,peaks=peaks,start=at*48)};status=message}}
  }
 }
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState);paletteIndex=prefs.getInt("theme",0).coerceIn(palettes.indices);motion=prefs.getString("motion","Suave")?:"Suave";load()
  updates=UpdateCenter(this){label->updateLabel=label}
  setContent {
   val p=palettes[paletteIndex]
   val scheme=if(paletteIndex==4) lightColorScheme(primary=Color(p.accent),onPrimary=Color(p.onAccent),background=Color(p.bg),surface=Color(p.card),onSurface=Color(p.fg),onBackground=Color(p.fg),outline=Color(p.line),onSurfaceVariant=Color(p.muted))
    else darkColorScheme(primary=Color(p.accent),onPrimary=Color(p.onAccent),background=Color(p.bg),surface=Color(p.card),onSurface=Color(p.fg),onBackground=Color(p.fg),outline=Color(p.line),onSurfaceVariant=Color(p.muted))
   MaterialTheme(colorScheme=scheme){ Studio() }
  }
 }

 @Composable private fun WaveMark(modifier:Modifier=Modifier){
  val color=MaterialTheme.colorScheme.primary
  Canvas(modifier){ listOf(.26f,.62f,1f,.62f,.26f).forEachIndexed{i,v->
   val x=size.width*(i+1)/6f;val h=size.height*.85f*v
   drawLine(color,Offset(x,(size.height-h)/2),Offset(x,(size.height+h)/2),strokeWidth=size.width/13f,cap=StrokeCap.Round)
  } }
 }
 @Composable private fun Brand(){
  Row(verticalAlignment=Alignment.CenterVertically){
   WaveMark(Modifier.size(28.dp))
   Spacer(Modifier.width(6.dp))
   Text("EFG",color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold,fontSize=20.sp)
   Text(" Studio",fontWeight=FontWeight.Bold,fontSize=20.sp)
  }
 }

 private fun duration()=maxOf(30000,(lanes.maxOfOrNull{it.start+it.frames}?:0)/48+5000,cursor+1000).coerceAtMost(600000)
 private fun clock(ms:Int)=String.format(java.util.Locale.ROOT,"%02d:%02d",ms/60000,ms/1000%60)
 @Composable private fun Studio(){
  var page by remember{mutableStateOf("Estúdio")}
  var menu by remember{mutableStateOf(false)}
  var addDialog by remember{mutableStateOf(false)}
  var fx by remember{mutableStateOf("")}
  var rename by remember{mutableStateOf("")}
  var title by remember{mutableStateOf("")}
  var intro by remember{mutableStateOf(motion=="Suave")}
  var reveal by remember{mutableStateOf(false)}
  val progress by animateFloatAsState(if(reveal)1f else 0f,tween(1400),label="intro")
  LaunchedEffect(Unit){if(intro){delay(200);reveal=true;delay(2400);intro=false}}
  LaunchedEffect(playing,recording){while(playing||recording){cursor=if(recording)(recPosition+SystemClock.elapsedRealtime()-recStarted).toInt().coerceIn(0,600000)else try{player?.currentPosition?:cursor}catch(_:Exception){cursor};delay(60)}}
  val active=lanes.firstOrNull{it.id==selected}
  val pages=listOf("Estúdio","Mixer","Personalizar")
  Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
   Box(Modifier.fillMaxSize()){
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=10.dp)){
     Row(Modifier.height(50.dp),verticalAlignment=Alignment.CenterVertically){
      Box{TextButton(onClick={menu=true}){Text("☰",fontSize=20.sp)};DropdownMenu(menu,{menu=false}){pages.forEach{p->DropdownMenuItem(text={Text(p)},onClick={page=p;menu=false})}}}
      Brand();Spacer(Modifier.weight(1f));TextButton(onClick={updates.show()},enabled=idle){Text(if(updateLabel.startsWith("Nova")||updateLabel.startsWith("Atualização pronta"))"↓ •" else "↓",fontSize=20.sp)};TextButton(onClick={page="Personalizar"}){Text("⚙",fontSize=20.sp)}
     }
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){pages.forEach{p->TextButton(onClick={page=p}){Text(p,color=if(page==p)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,fontWeight=if(page==p)FontWeight.Bold else FontWeight.Normal)}}}
     HorizontalDivider()
     when(page){
      "Estúdio"->{
       val total=duration()
       Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(clock(cursor),fontWeight=FontWeight.Bold);Spacer(Modifier.weight(1f));Text("Sessão local · 48 kHz",fontSize=12.sp)}
       Slider(value=cursor.toFloat(),onValueChange={cursor=it.toInt()},valueRange=0f..total.toFloat(),enabled=idle)
       Row(Modifier.fillMaxWidth().padding(start=76.dp),horizontalArrangement=Arrangement.SpaceBetween){for(i in 0..4)Text(clock(total*i/4),fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
       Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(3.dp)){
        lanes.forEachIndexed{i,l->
         val col=Color(colors[i%colors.size]);val fg=MaterialTheme.colorScheme.onSurface
         Row(Modifier.fillMaxWidth().height(76.dp).background(if(selected==l.id)MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background,RoundedCornerShape(4.dp)).clickable{selected=l.id;save()},verticalAlignment=Alignment.CenterVertically){
          Column(Modifier.width(76.dp).padding(4.dp)){Text("●  "+(i+1),color=col,fontSize=12.sp);Text(l.name,fontSize=11.sp,maxLines=2);Text(if(l.muted)"M" else if(l.solo)"S" else if(l.frames>0)"WAV" else "Vazia",color=col,fontSize=10.sp)}
          Canvas(Modifier.weight(1f).fillMaxHeight().padding(vertical=5.dp)){
           for(k in 0..4){val x=size.width*k/4;drawLine(fg.copy(alpha=.12f),Offset(x,0f),Offset(x,size.height))}
           if(l.frames>0&&l.peaks.isNotEmpty()){val x0=size.width*(l.start/48f/total);val width=size.width*(l.frames/48f/total);drawRect(col.copy(alpha=.28f),Offset(x0,0f),androidx.compose.ui.geometry.Size(width,size.height));l.peaks.forEachIndexed{j,v->val x=x0+width*j/l.peaks.size;val h=(v*size.height*.47f).coerceAtLeast(1f);drawLine(col,Offset(x,size.height/2-h),Offset(x,size.height/2+h),strokeWidth=max(1f,width/l.peaks.size*.6f))}}
           val x=size.width*cursor/total;drawLine(fg,Offset(x,0f),Offset(x,size.height),strokeWidth=2f)
          }
         }
        }
        OutlinedButton(onClick={addDialog=true},enabled=idle&&lanes.size<32,modifier=Modifier.fillMaxWidth()){Text("+ Adicionar pista")}
       }
       if(active!=null){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){TextButton(onClick={fx=active.id}){Text("FX")};TextButton(onClick={rename=active.id;title=active.name},enabled=idle){Text("Nome")};TextButton(onClick={target=active.id;importer.launch(arrayOf("audio/*","application/octet-stream"))},enabled=idle&&active.frames==0){Text("Importar")};TextButton(onClick={page="Mixer"}){Text("Mixer")}}}
      }
      "Mixer"->{
       Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
        lanes.forEachIndexed{i,l->key(l.id){Disclosure((i+1).toString()+" · "+l.name,true){
         Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={change(l.id){it.copy(muted=!it.muted)}},enabled=idle){Text(if(l.muted)"M ligado" else "M")};TextButton(onClick={change(l.id){it.copy(solo=!it.solo)}},enabled=idle){Text(if(l.solo)"S ligado" else "S")};TextButton(onClick={fx=l.id}){Text("FX")}}
         Text("Volume "+(l.gain*100).toInt()+"%");Slider(l.gain,{v->change(l.id){it.copy(gain=v)}},enabled=idle)
         Text("Pan "+(l.pan*100).toInt());Slider(l.pan,{v->change(l.id){it.copy(pan=v)}},valueRange=-1f..1f,enabled=idle)
         Text("Posição "+clock(l.start/48));Slider((l.start/48).toFloat(),{v->change(l.id){it.copy(start=v.toInt()*48)}},valueRange=0f..maxOf(1f,(Wav.MAX_FRAMES-l.frames)/48f),enabled=idle&&l.frames>0)
        }}}
        OutlinedButton(onClick={exporter.launch("EFG-mix.wav")},enabled=idle&&audio().isNotEmpty()){Text("Exportar mix WAV")}
       }
      }
      else->Column(Modifier.weight(1f).verticalScroll(rememberScrollState())){
       Disclosure("Temas e cores",true){palettes.forEachIndexed{i,p->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(paletteIndex==i,{paletteIndex=i;save()});Box(Modifier.size(16.dp).background(Color(p.accent)));Spacer(Modifier.width(8.dp));Text(p.name)}}}
       Disclosure("Animações",false){listOf("Suave","Reduzida","Desligada").forEach{m->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(motion==m,{motion=m;save()});Text(m)}}}
       Disclosure("Atualizações",true){Text(updateLabel);OutlinedButton(onClick={updates.show()},enabled=idle){Text("Central de atualizações")};Text("Conexão usada somente para baixar versões. O estúdio funciona offline.")}
       Disclosure("Sobre",false){Text("EFG Studio 0.2.1 DEV · Sessão local");Text("Edição de clipes e EFG Tune ainda pendentes.")}
      }
     }
     HorizontalDivider();Text(status,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(vertical=3.dp))
     Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){
      TextButton(onClick={cursor=0},enabled=idle){Text("|◀")}
      Button(onClick={if(recording){capture=false;status="Finalizando…"}else requestRecord()},enabled=idle||recording,colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFB83A49),contentColor=Color.White)){Text(if(recording)"■" else "● REC")}
      OutlinedButton(onClick={if(playing)stopPlayer()else preview()},enabled=!recording&&!busy&&(playing||audio().isNotEmpty())){Text(if(playing)"■" else "▶")}
      TextButton(onClick={exporter.launch("EFG-mix.wav")},enabled=idle&&audio().isNotEmpty()){Text("WAV")}
     }
    }
    if(intro){Surface(Modifier.fillMaxSize().clickable{intro=false},color=MaterialTheme.colorScheme.background){Box(contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){WaveMark(Modifier.size(70.dp));Text("EFG Studio",fontSize=32.sp,fontWeight=FontWeight.Bold);Box(Modifier.width(220.dp).height(3.dp).background(MaterialTheme.colorScheme.outline)){Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(MaterialTheme.colorScheme.primary))};Text("RECORD · MIX · MASTER")}}}}
   }
  }
  if(addDialog)AlertDialog(onDismissRequest={addDialog=false},title={Text("Adicionar pista")},text={Column{TextButton(onClick={add("Voz "+(lanes.size+1));addDialog=false}){Text("Voz / áudio")};TextButton(onClick={target=add("Instrumental "+(lanes.size+1)).id;addDialog=false;importer.launch(arrayOf("audio/*","application/octet-stream"))}){Text("Importar áudio WAV")}}},confirmButton={TextButton(onClick={addDialog=false}){Text("Fechar")}})
  if(rename.isNotEmpty())AlertDialog(onDismissRequest={rename=""},title={Text("Nome da pista")},text={OutlinedTextField(title,{title=it},singleLine=true)},confirmButton={TextButton(onClick={if(title.isNotBlank())change(rename){it.copy(name=title.take(48))};rename=""}){Text("Salvar")}},dismissButton={TextButton(onClick={rename=""}){Text("Cancelar")}})
  val f=lanes.firstOrNull{it.id==fx}
  if(f!=null)AlertDialog(onDismissRequest={fx=""},title={Text("FX · "+f.name)},text={Column{Text("EFG Filter · corte de graves ~80 Hz");Switch(f.hp,{v->change(f.id){it.copy(hp=v)}},enabled=idle);Text("EFG Drive · saturação "+(f.drive*100).toInt()+"%");Slider(f.drive,{v->change(f.id){it.copy(drive=v)}},enabled=idle);Text("Processados na reprodução e exportação. EFG Tune e efeitos em tempo real: pendentes.",style=MaterialTheme.typography.bodySmall)}},confirmButton={TextButton(onClick={fx=""}){Text("Fechar")}})
 }
 @Composable private fun Disclosure(title:String,initial:Boolean,body:@Composable ()->Unit){
  var open by remember(title){mutableStateOf(initial)}
  Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface),shape=RoundedCornerShape(4.dp)){
   Column(Modifier.fillMaxWidth()){
    Row(Modifier.fillMaxWidth().clickable{open=!open}.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
     Text(title,fontWeight=FontWeight.Medium,modifier=Modifier.weight(1f));Text(if(open)"⌃" else "⌄",color=MaterialTheme.colorScheme.primary)
    }
    if(motion=="Suave"){AnimatedVisibility(open){Column(Modifier.padding(horizontal=12.dp,vertical=6.dp)){body()}}}
    else if(open){Column(Modifier.padding(horizontal=12.dp,vertical=6.dp)){body()}}
   }
  }
 }

 override fun onResume(){super.onResume();if(::updates.isInitialized)updates.resume()}
 override fun onPause(){if(::updates.isInitialized)updates.pause();super.onPause()}
 override fun onStop(){epoch++;capture=false;stopPlayer();save();super.onStop()}
 override fun onDestroy(){if(::updates.isInitialized)updates.close();closed=true;capture=false;stopPlayer();super.onDestroy()}
}
