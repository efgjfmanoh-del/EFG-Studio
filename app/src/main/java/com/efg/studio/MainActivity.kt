package com.efg.studio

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
  setContent{ MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xFF59D9E0),background=Color(0xFF101722),surface=Color(0xFF1B2734))) { Studio() } }
 }
 private fun persist(){getSharedPreferences("mix",MODE_PRIVATE).edit().putFloat("bg",beatGain).putFloat("vg",vocalGain).putFloat("bp",beatPan).putFloat("vp",vocalPan).apply()}
 @Composable private fun Studio(){
  var confirm by remember { mutableStateOf(false) }
  val idle=!busy&&!recording&&!playing
  Surface(Modifier.fillMaxSize()){
   Column(Modifier.fillMaxSize().background(Color(0xFF101722)).padding(horizontal=20.dp,vertical=10.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){Text("EFG STUDIO",style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.primary);Spacer(Modifier.weight(1f));Text("0.1.0 DEV · 48 kHz",style=MaterialTheme.typography.labelMedium)}
    Text("RECORD  /  MIX  /  MASTER",style=MaterialTheme.typography.labelSmall,color=Color(0xFFA5B8CD))
    Row(Modifier.weight(1f).padding(top=8.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)){
     Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
      Channel("01  INSTRUMENTAL",beatReady,beatGain,beatPan,idle,{beatGain=it;persist()},{beatPan=it;persist()})
      Channel("02  VOZ PRINCIPAL",voiceReady,vocalGain,vocalPan,idle,{vocalGain=it;persist()},{vocalPan=it;persist()})
     }
     Column(Modifier.weight(.75f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
      Text("TRANSPORTE",style=MaterialTheme.typography.titleMedium)
      Button(onClick={importer.launch(arrayOf("audio/*","application/octet-stream"))},enabled=idle,modifier=Modifier.fillMaxWidth()){Text("Importar beat WAV")}
      Button(onClick={if(recording){capture=false;status="Finalizando take…"}else if(voiceReady)confirm=true else requestRecording()},enabled=idle||recording,colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF9E3449),contentColor=Color.White),modifier=Modifier.fillMaxWidth()){Text(if(recording)"Parar gravação" else "● Gravar voz")}
      OutlinedButton(onClick={if(playing){stopPlayer();status="Reprodução parada."}else preview()},enabled=!recording&&!busy&&(beatReady||voiceReady),modifier=Modifier.fillMaxWidth()){Text(if(playing)"Parar" else "▶ Ouvir mix")}
      OutlinedButton(onClick={exporter.launch("EFG-mix.wav")},enabled=idle&&(beatReady||voiceReady),modifier=Modifier.fillMaxWidth()){Text("Exportar mix WAV")}
      Text("Plugins DSP e EFG Tune: próximas etapas.",style=MaterialTheme.typography.bodySmall)
     }
    }
    HorizontalDivider(); Text(status,style=MaterialTheme.typography.bodySmall,modifier=Modifier.padding(top=4.dp))
   }
  }
  if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Substituir take?")},text={Text("O take anterior só será substituído se a nova gravação for salva com sucesso.")},confirmButton={TextButton(onClick={confirm=false;requestRecording()}){Text("Gravar")}},dismissButton={TextButton(onClick={confirm=false}){Text("Cancelar")}})
 }
 @Composable private fun Channel(name:String,ready:Boolean,gain:Float,pan:Float,enabled:Boolean,onGain:(Float)->Unit,onPan:(Float)->Unit){
  Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF1B2734))){
   Column(Modifier.padding(10.dp)){
    Row{Text(name,color=Color(0xFF59D9E0),style=MaterialTheme.typography.labelLarge);Spacer(Modifier.weight(1f));Text(if(ready)"WAV ✓" else "Vazio",style=MaterialTheme.typography.labelSmall)}
    Text("Volume  "+(gain*100).toInt()+"%",style=MaterialTheme.typography.labelSmall);Slider(value=gain,onValueChange=onGain,enabled=enabled)
    Text("Pan  "+(pan*100).toInt(),style=MaterialTheme.typography.labelSmall);Slider(value=pan,onValueChange=onPan,valueRange=-1f..1f,enabled=enabled)
   }
  }
 }
 override fun onStop(){capture=false;stopPlayer();super.onStop()}
 override fun onDestroy(){closed=true;capture=false;stopPlayer();super.onDestroy()}
}
