package com.efg.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import android.Manifest
import android.content.pm.PackageManager
import android.media.*
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import java.io.*
import kotlin.concurrent.thread

class MainActivity:ComponentActivity() {
 private val beat by lazy { File(filesDir,"beat.wav") }
 private val voice by lazy { File(filesDir,"voice.wav") }
 private val mix by lazy { File(cacheDir,"mix.wav") }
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
 private var status by mutableStateOf("Importe um beat ou grave sua voz.")
 private var busy by mutableStateOf(false)
 private var recording by mutableStateOf(false)
 private var playing by mutableStateOf(false)
 private var beatReady by mutableStateOf(false)
 private var voiceReady by mutableStateOf(false)
 private var beatGain by mutableFloatStateOf(.7f)
 private var vocalGain by mutableFloatStateOf(.8f)
 private var beatPan by mutableFloatStateOf(0f)
 private var vocalPan by mutableFloatStateOf(0f)
 @Volatile private var capture=false
 private var player:MediaPlayer?=null
 private var worker:Thread?=null
 @Volatile private var closed=false
 private val perm=registerForActivityResult(ActivityResultContracts.RequestPermission()) { if(it) startRecording() else status="Permissão de microfone negada." }
 private val importer=registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
  if(uri!=null) runWork("Importando beat…") {
   val temp=File(filesDir,"beat.tmp")
   try {
    contentResolver.openInputStream(uri)!!.use { input -> temp.outputStream().use { output ->
     val buf=ByteArray(65536); var total=0L
     while(true) { val n=input.read(buf); if(n<0)break; total+=n; require(total<=120000000) {"Arquivo muito grande"}; output.write(buf,0,n) }
    } }
    Wav.info(temp); check(temp.renameTo(beat)) {"Falha ao salvar beat"}
   } finally { temp.delete() }
  }
 }
 private val exporter=registerForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
  if(uri!=null) runWork("Exportando mix…") {
   Wav.mix(tracks(),mix)
   contentResolver.openOutputStream(uri,"w")!!.use { out -> mix.inputStream().use { it.copyTo(out) } }
  }
 }
 private fun tracks()=listOfNotNull(if(beat.exists()) Wav.Track(beat,beatGain,beatPan) else null,if(voice.exists()) Wav.Track(voice,vocalGain,vocalPan) else null)
 private fun refresh(){ beatReady=beat.exists(); voiceReady=voice.exists() }
 private fun runWork(label:String,work:()->Unit) {
  if(busy || recording || playing)return
  busy=true; status=label
  thread { val message=try { work(); "Concluído." }catch(e:Exception){"Erro: "+(e.message?:e.javaClass.simpleName)}
   runOnUiThread { if(!closed){busy=false; refresh(); status=message} }
  }
 }
 private fun stopPlayer(){ player?.release(); player=null; playing=false }
 private fun playFile(f:File,volume:Float=1f,pan:Float=0f,done:()->Unit={}) {
  stopPlayer()
  val p=MediaPlayer(); player=p
  try { p.setDataSource(f.absolutePath); p.prepare()
   p.setVolume(volume*kotlin.math.min(1f,1-pan),volume*kotlin.math.min(1f,1+pan))
   p.setOnCompletionListener { if(player===p){stopPlayer();done()} }; p.start(); playing=true
  }catch(e:Exception){stopPlayer();throw e}
 }
 private fun preview(){
  if(busy||recording||playing)return
  val snapshot=tracks(); if(snapshot.isEmpty())return
  busy=true; status="Preparando reprodução…"
  thread { try { Wav.mix(snapshot,mix); runOnUiThread { if(!closed){busy=false;try{playFile(mix){status="Reprodução concluída."};status="Reproduzindo mix."}catch(e:Exception){status="Erro: "+e.message}} } }
   catch(e:Exception){runOnUiThread{if(!closed){busy=false;status="Erro: "+e.message}}} }
 }
 private fun requestRecording(){
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)startRecording()
  else perm.launch(Manifest.permission.RECORD_AUDIO)
 }
 @Suppress("MissingPermission")
 private fun startRecording(){
  if(busy||recording||playing)return
  val min=AudioRecord.getMinBufferSize(Wav.RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
  if(min<=0){status="Rota de áudio indisponível.";return}
  val rec=try { AudioRecord(MediaRecorder.AudioSource.MIC,Wav.RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,min.coerceAtLeast(8192)) }catch(e:Exception){status="Microfone indisponível.";return}
  if(rec.state!=AudioRecord.STATE_INITIALIZED){rec.release();status="Não foi possível iniciar microfone.";return}
  try { rec.startRecording(); if(rec.recordingState!=AudioRecord.RECORDSTATE_RECORDING)error("Microfone não iniciou"); if(beatReady)playFile(beat,beatGain,beatPan) }
  catch(e:Exception){rec.release();stopPlayer();status="Erro: "+e.message;return}
  capture=true; recording=true; status="Gravando… Use fones para evitar vazamento do beat."
  worker=thread {
   val temp=File(filesDir,"voice.tmp"); var frames=0
   val message=try {
    RandomAccessFile(temp,"rw").use { f -> f.setLength(0);Wav.header(f,1,0)
     val b=ByteArray(4096)
     while(capture && frames<Wav.MAX_FRAMES){
      val n=rec.read(b,0,minOf(b.size,(Wav.MAX_FRAMES-frames)*2)); if(n<0)error("Falha de captura: "+n)
      val count=n and -2; f.write(b,0,count);frames+=count/2
     }
     Wav.header(f,1,frames)
    }
    require(frames>0) {"Nenhum áudio capturado"}; check(temp.renameTo(voice)) {"Falha ao salvar voz"}; "Take salvo."
   }catch(e:Exception){"Erro: "+e.message}
   finally{capture=false;try{rec.stop()}catch(_:Exception){};rec.release();temp.delete()}
   runOnUiThread{if(!closed){stopPlayer();recording=false;refresh();status=message}}
  }
 }
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState);refresh()
  val prefs=getSharedPreferences("mix",MODE_PRIVATE)
  beatGain=prefs.getFloat("bg",.7f);vocalGain=prefs.getFloat("vg",.8f);beatPan=prefs.getFloat("bp",0f);vocalPan=prefs.getFloat("vp",0f)
  paletteIndex=prefs.getInt("theme",0).coerceIn(palettes.indices)
  motion=prefs.getString("motion","Suave")?.takeIf{it in listOf("Suave","Reduzida","Desligada")} ?: "Suave"
  setContent {
   val p=palettes[paletteIndex]
   val scheme=if(paletteIndex==4) lightColorScheme(primary=Color(p.accent),onPrimary=Color(p.onAccent),background=Color(p.bg),surface=Color(p.card),onSurface=Color(p.fg),onBackground=Color(p.fg),outline=Color(p.line),onSurfaceVariant=Color(p.muted))
    else darkColorScheme(primary=Color(p.accent),onPrimary=Color(p.onAccent),background=Color(p.bg),surface=Color(p.card),onSurface=Color(p.fg),onBackground=Color(p.fg),outline=Color(p.line),onSurfaceVariant=Color(p.muted))
   MaterialTheme(colorScheme=scheme){ Studio() }
  }
 }
 private fun persist(){getSharedPreferences("mix",MODE_PRIVATE).edit().putFloat("bg",beatGain).putFloat("vg",vocalGain).putFloat("bp",beatPan).putFloat("vp",vocalPan).apply()}
 private fun saveAppearance(){getSharedPreferences("mix",MODE_PRIVATE).edit().putInt("theme",paletteIndex).putString("motion",motion).apply()}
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
 @Composable private fun Studio(){
  var confirm by remember { mutableStateOf(false) }
  var page by remember { mutableStateOf("Início") }
  var menu by remember { mutableStateOf(false) }
  var intro by remember { mutableStateOf(motion=="Suave") }
  var reveal by remember { mutableStateOf(false) }
  val progress by animateFloatAsState(if(reveal)1f else 0f,tween(1400),label="intro")
  LaunchedEffect(Unit){if(intro){delay(200);reveal=true;delay(2400);intro=false}}
  val idle=!busy&&!recording&&!playing
  val pages=listOf("Início","Gravar","Mixer","Personalizar")
  Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
   Box(Modifier.fillMaxSize()){
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=12.dp,vertical=4.dp)){
     Row(verticalAlignment=Alignment.CenterVertically){
      Box{TextButton(onClick={menu=true}){Text("☰",fontSize=20.sp)};DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
       pages.forEach{p->DropdownMenuItem(text={Text(p)},onClick={page=p;menu=false})}
      }}
      Brand();Spacer(Modifier.weight(1f));Text("0.1.1 DEV",style=MaterialTheme.typography.labelSmall)
      TextButton(onClick={page="Personalizar"}){Text("⚙",fontSize=20.sp)}
     }
     HorizontalDivider(color=MaterialTheme.colorScheme.outline)
     Row(Modifier.weight(1f).padding(vertical=5.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){
      Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
       when(page){
        "Início"->{
         Text("SEU ESTÚDIO",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
         Text("Projeto local · 48 kHz",color=MaterialTheme.colorScheme.onSurfaceVariant)
         Disclosure("Projeto atual",true){Text("Instrumental: "+if(beatReady)"Importado" else "Vazio");Text("Voz principal: "+if(voiceReady)"Take salvo" else "Vazio");TextButton(onClick={page="Gravar"}){Text("Abrir sessão")}}
         Disclosure("Ferramentas de produção",false){TextButton(onClick={page="Mixer"}){Text("Mixer e panorâmica")};Text("Editor, EFG Tune e masterização: em desenvolvimento.")}
        }
        "Gravar"->{
         Text("GRAVAÇÃO",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
         Disclosure("Instrumental",true){Text(if(beatReady)"Beat WAV pronto" else "Nenhum instrumental");OutlinedButton(onClick={importer.launch(arrayOf("audio/*","application/octet-stream"))},enabled=idle){Text("Importar beat WAV")}}
         Disclosure("Voz principal",true){Text(if(recording)"Gravando take…" else if(voiceReady)"Take salvo no aparelho" else "Nenhum take");Text("48 kHz · PCM16 mono",color=MaterialTheme.colorScheme.onSurfaceVariant)}
        }
        "Mixer"->{
         Text("MIXER",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
         Disclosure("01 · Instrumental",true){Channel("Beat",beatReady,beatGain,beatPan,idle,{beatGain=it;persist()},{beatPan=it;persist()})}
         Disclosure("02 · Voz principal",true){Channel("Voz",voiceReady,vocalGain,vocalPan,idle,{vocalGain=it;persist()},{vocalPan=it;persist()})}
        }
        else->{
         Text("PERSONALIZAR",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
         Disclosure("Temas e cores",true){palettes.forEachIndexed{i,p->
          Row(Modifier.fillMaxWidth().clickable{paletteIndex=i;saveAppearance()},verticalAlignment=Alignment.CenterVertically){
           RadioButton(selected=paletteIndex==i,onClick={paletteIndex=i;saveAppearance()})
           Box(Modifier.size(18.dp).background(Color(p.accent),RoundedCornerShape(4.dp)));Spacer(Modifier.width(8.dp));Text(p.name)
          }
         }}
         Disclosure("Animações",false){listOf("Suave","Reduzida","Desligada").forEach{m->
          Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=motion==m,onClick={motion=m;saveAppearance()});Text(m)}
         };Text("A abertura usa a preferência na próxima inicialização.")}
         Disclosure("Sobre e atualizações",false){Text("EFG Studio 0.1.1 DEV");Text("Central interna de atualizações ainda não implementada.")}
        }
       }
      }
      Column(Modifier.weight(.7f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp)){
       Text("TRANSPORTE",style=MaterialTheme.typography.titleSmall,color=MaterialTheme.colorScheme.primary)
       Button(onClick={if(recording){capture=false;status="Finalizando take…"}else if(voiceReady)confirm=true else requestRecording()},enabled=idle||recording,colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF9E3449),contentColor=Color.White),modifier=Modifier.fillMaxWidth()){Text(if(recording)"Parar gravação" else "● Gravar voz")}
       OutlinedButton(onClick={if(playing){stopPlayer();status="Reprodução parada."}else preview()},enabled=!recording&&!busy&&(beatReady||voiceReady),modifier=Modifier.fillMaxWidth()){Text(if(playing)"Parar" else "▶ Ouvir mix")}
       OutlinedButton(onClick={exporter.launch("EFG-mix.wav")},enabled=idle&&(beatReady||voiceReady),modifier=Modifier.fillMaxWidth()){Text("Exportar WAV")}
       Text(status,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
      }
     }
     HorizontalDivider(color=MaterialTheme.colorScheme.outline)
     Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
      pages.forEach{p->TextButton(onClick={page=p}){Text(p,color=if(page==p)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,fontWeight=if(page==p)FontWeight.Bold else FontWeight.Normal)}}
     }
    }
    if(intro){
     Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
      Box(contentAlignment=Alignment.Center){
       Column(horizontalAlignment=Alignment.CenterHorizontally){
        WaveMark(Modifier.size(70.dp))
        Box(Modifier.width(240.dp).height(38.dp).clipToBounds(),contentAlignment=Alignment.CenterStart){
         Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clipToBounds()){
          Row(Modifier.requiredWidth(240.dp),horizontalArrangement=Arrangement.Center){Text("EFG",fontSize=32.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary);Text(" Studio",fontSize=32.sp,fontWeight=FontWeight.Bold)}
         }
        }
        Box(Modifier.width(220.dp).height(3.dp).background(MaterialTheme.colorScheme.outline)){Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha=.35f),MaterialTheme.colorScheme.primary))))}
        Spacer(Modifier.height(8.dp));Text("RECORD · MIX · MASTER",style=MaterialTheme.typography.labelSmall)
       }
      }
     }
    }
   }
  }
  if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Substituir take?")},text={Text("O take anterior só será substituído se a nova gravação for salva com sucesso.")},confirmButton={TextButton(onClick={confirm=false;requestRecording()}){Text("Gravar")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancelar")}})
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
 @Composable private fun Channel(name:String,ready:Boolean,gain:Float,pan:Float,enabled:Boolean,onGain:(Float)->Unit,onPan:(Float)->Unit){
  Text(name+" · "+if(ready)"WAV ✓" else "Vazio",color=MaterialTheme.colorScheme.primary)
  Text("Volume  "+(gain*100).toInt()+"%",style=MaterialTheme.typography.labelSmall);Slider(value=gain,onValueChange=onGain,enabled=enabled)
  Text("Pan  "+(pan*100).toInt(),style=MaterialTheme.typography.labelSmall);Slider(value=pan,onValueChange=onPan,valueRange=-1f..1f,enabled=enabled)
 }
 override fun onStop(){capture=false;stopPlayer();super.onStop()}
 override fun onDestroy(){closed=true;capture=false;stopPlayer();super.onDestroy()}
}
