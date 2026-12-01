package com.efg.studio
import android.Manifest
import android.content.pm.PackageManager
import android.media.*
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.animateDpAsState
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Alignment
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.util.UUID
import kotlin.concurrent.thread
import kotlin.math.*

class MainActivity:ComponentActivity(){
 private var paletteIndex by mutableIntStateOf(0)
 private var motion by mutableStateOf("Suave")
 private var knobHaptics by mutableStateOf(true)
 private data class Palette(val name:String,val bg:Long,val card:Long,val line:Long,val fg:Long,val muted:Long,val accent:Long,val onAccent:Long)
 private val palettes=listOf(
  Palette("Godot Solarized",0xFF082731,0xFF0B3545,0xFF245D73,0xFFEAF7FC,0xFFA3C3D0,0xFF32C7F2,0xFF000000),
  Palette("Streetwear P&B",0xFF000000,0xFF0D0D0D,0xFF3A3A3A,0xFFFFFFFF,0xFF8C8C8C,0xFFFFFFFF,0xFF000000),
  Palette("Diaro Azul",0xFF000000,0xFF101010,0xFF262626,0xFFFFFFFF,0xFF9A9A9A,0xFF5AB4FF,0xFF000000),
  Palette("Laranja Rua",0xFF0A0A0A,0xFF161616,0xFF2E2E2E,0xFFF5F5F5,0xFF999999,0xFFFF6A1A,0xFF000000),
  Palette("Claro",0xFFF2F4F5,0xFFFFFFFF,0xFFD5DDE1,0xFF0B1A21,0xFF5D7480,0xFF1B8FBF,0xFFFFFFFF),
  Palette("EFG Esmeralda · World Creator",BrandThemes.ESMERALDA.bg,BrandThemes.ESMERALDA.card,BrandThemes.ESMERALDA.line,BrandThemes.ESMERALDA.text,BrandThemes.ESMERALDA.muted,BrandThemes.ESMERALDA.primary,BrandThemes.ESMERALDA.onAccent),
  Palette("EFG Fênix",BrandThemes.FENIX.bg,BrandThemes.FENIX.card,BrandThemes.FENIX.line,BrandThemes.FENIX.text,BrandThemes.FENIX.muted,BrandThemes.FENIX.primary,BrandThemes.FENIX.onAccent),
  Palette("EFG Girassol",BrandThemes.GIRASSOL.bg,BrandThemes.GIRASSOL.card,BrandThemes.GIRASSOL.line,BrandThemes.GIRASSOL.text,BrandThemes.GIRASSOL.muted,BrandThemes.GIRASSOL.primary,BrandThemes.GIRASSOL.onAccent)
 )

 private data class Lane(val id:String,val name:String,val file:String="",val gain:Float=.7f,val pan:Float=0f,val muted:Boolean=false,val solo:Boolean=false,val start:Int=0,val hp:Boolean=false,val drive:Float=0f,val frames:Int=0,val trimIn:Int=0,val trimOut:Int=0,val sidechain:String="",val duck:Float=0f,val inserts:List<Inserts.Slot>?=null,val color:Long=0L,val icon:String="audio",val clipGainDb:Float=0f,val envelope:ClipEnvelope=ClipEnvelope(),val frozen:Lane?=null,val isBeat:Boolean=BeatImportPolicy.isBeatPreset(name),val trackId:String=id,val tuneSource:String="")
 private val lanes=mutableStateListOf<Lane>()
 private var rack by mutableStateOf(MixRack.State())
 private fun rackLane(i:Int)=rack.channel(i).let{Lane(MixRack.id(i),it.name,inserts=it.inserts)}
 private fun laneColor(l:Lane):Long=if(l.color!=0L)l.color else TrackIdentity.defaultColor(l.name,colors[lanes.indexOfFirst{it.id==l.id}.coerceAtLeast(0)%colors.size])
 private fun assignLane(l:Lane,v:Int){var next=rack;lanes.filter{it.trackId==l.trackId}.forEach{next=next.assignIdentity(it.id,v,l.name,laneColor(l))};updateRack(next)}
 private fun updateRack(next:MixRack.State){try{next.order();rack=next;save()}catch(e:Exception){status=e.message?:"Rota inválida"}}
 private fun slots(l:Lane)=l.inserts?:Inserts.legacy(l.hp,l.drive)
 private fun encodeSlots(l:Lane)=FxSlotCodec.encodeSlots(slots(l))
 private fun decodeSlots(o:JSONObject)=FxSlotCodec.decodeSlots(o)
 private fun editSlots(id:String,edit:(List<Inserts.Slot>)->List<Inserts.Slot>){val i=MixRack.index(id);if(i!=null)updateRack(rack.edit(i){it.copy(inserts=edit(it.inserts).take(MixRack.SLOTS))})else change(id){it.copy(inserts=edit(slots(it)).take(12))}}
 private fun editSlot(id:String,sid:String,edit:(Inserts.Slot)->Inserts.Slot){editSlots(id){all->all.map{if(it.id==sid)edit(it)else it}}}

 private val projects=mutableStateListOf<ProjectLibrary.Entry>()
 private var projectId by mutableStateOf("legacy")
 private var markers by mutableStateOf<List<SongArrangement.Marker>>(emptyList())
 private fun saveMarkers(){val a=JSONArray();markers.forEach{a.put(JSONObject().put("id",it.id).put("name",it.name).put("ms",it.ms))};prefs.edit().putString(projectKey("markers"),a.toString()).apply()}
 private fun loadMarkers(){markers=emptyList();try{val a=JSONArray(prefs.getString(projectKey("markers"),"[]")?:"[]");markers=SongArrangement.ordered((0 until minOf(a.length(),SongArrangement.MAX)).mapNotNull{i->val o=a.optJSONObject(i)?:return@mapNotNull null;val id=o.optString("id");val name=o.optString("name");if(id.isBlank()||name.isBlank())null else SongArrangement.Marker(id,name.take(48),o.optInt("ms").coerceIn(0,(Wav.MAX_MS-1)))}.distinctBy{it.id})}catch(_:Exception){status="Erro: marcadores não puderam ser lidos."}}
 private var lyrics by mutableStateOf("")
 private var bpm by mutableIntStateOf(120)
 private var exactBpm by mutableDoubleStateOf(120.0)
 private var projectMeter by mutableIntStateOf(4)
 private var firstBarOffset by mutableDoubleStateOf(0.0)
 private var musicalRuler by mutableStateOf(false)
 private var snapMode by mutableStateOf(MusicalGrid.Snap.OFF)
 private var metronome by mutableStateOf(false)
 private fun snapFrame(frame:Int)=MusicalGrid.snapFrame(frame,bpm,snapMode,exactBpm,projectMeter,firstBarOffset)
 private var songKey by mutableStateOf("Não definida")
 private var beatImportNote by mutableStateOf("")
 private var inputChoice by mutableStateOf("")
 private var outputChoice by mutableStateOf("")
 private var latencyMs by mutableIntStateOf(0)
 private var manualTimingOverride by mutableStateOf(false)
 private var autoTakeTiming by mutableStateOf(true)
 private var takeTimingNote by mutableStateOf("")
 private var bufferFrames by mutableIntStateOf(0)
 private var audioBackend by mutableStateOf(AudioBackend.STANDARD)
 private var automaticAudio by mutableStateOf(true)
 private var actualBackend by mutableStateOf<AudioBackend?>(null)
 private var oboeBlockedRoute by mutableStateOf("")
 private var activeRouteIds=emptySet<Int>()
 private var routeInterrupted=false
 private val diagnostics by lazy{AudioDiagnostics.get(this)}
 private var diagnosticSession=""
 private var diagnosticPage="Projetos"
 private fun trace(action:String,vararg fields:Pair<String,Any?>){diagnostics.event("ui_action","action" to action,"screen" to diagnosticPage,"session" to diagnosticSession,"position_ms" to cursor,"project" to DiagnosticTrail.identifier(projectId),"selected" to DiagnosticTrail.identifier(selected),*fields)}
 override fun dispatchTouchEvent(ev:android.view.MotionEvent):Boolean{
  if(ev.actionMasked==android.view.MotionEvent.ACTION_DOWN||ev.actionMasked==android.view.MotionEvent.ACTION_UP||ev.actionMasked==android.view.MotionEvent.ACTION_CANCEL){
   val decor=window.decorView;trace("touch","phase" to ev.actionMasked,"x_percent" to (ev.x*100/decor.width.coerceAtLeast(1)).toInt(),"y_percent" to (ev.y*100/decor.height.coerceAtLeast(1)).toInt(),"pointers" to ev.pointerCount)
  }
  return super.dispatchTouchEvent(ev)
 }
 private var diagnosticLastTick=0L
 private var diagnosticCounters=AudioIncidentCounters()
 private var diagnosticMessage by mutableStateOf("")
 private var diagnosticExporting by mutableStateOf(false)
 private var diagnosticReportFile:File?=null
 private fun diagnosticMark(){val s=live;val q=s?.quality;val out=s?.renderedQuality;diagnostics.incident("audible_artifact_marker","session" to diagnosticSession,"position_ms" to (s?.positionMs?:cursor),"backend" to (actualBackend?:plannedBackend()).name,"xruns" to dropouts,"input_xruns" to s?.actualBuffer?.inputXruns,"over_budget" to q?.overBudget,"max_ms" to q?.maxMs,"worst_work_position_ms" to s?.worstWorkPositionMs,"output_peak" to out?.peak,"output_rms" to out?.rms,"output_clipped" to out?.clipped,"output_samples" to out?.samples);diagnosticMessage="Ocorrência marcada no histórico."}
 private var actualBuffer by mutableStateOf<AudioBufferConfig.Actual?>(null)
 private var captureMode by mutableStateOf(CaptureQuality.Mode.RAW)
 private var capture24 by mutableStateOf(false)
 private var autoStableBuffer by mutableStateOf(false)
 private var actualBits by mutableStateOf<Int?>(null)
 private var actualCapture by mutableStateOf<CaptureQuality.Mode?>(null)
 private var captureStats by mutableStateOf(CaptureQuality.Stats())
 private var livePitchEnabled by mutableStateOf(false)
 private var livePitch by mutableStateOf<LivePitchTracker.Reading?>(null)
 private var calibrationResult by mutableStateOf<LoopbackCalibration.Measurement?>(null)
 private var calibrating by mutableStateOf(false)
 private var calibrationConfirm by mutableStateOf(false)
 private var calibrationMessage by mutableStateOf("")
 private fun calibrationKey()="calibration-v2:"+JSONArray(listOf(inputChoice,outputChoice,captureMode.name,bufferFrames.toString(),audioBackend.name,capture24.toString())).toString()
 private fun savedCalibration():Int?=if(inputChoice.isNotEmpty()&&outputChoice.isNotEmpty()&&prefs.contains(calibrationKey()))prefs.getInt(calibrationKey(),0).coerceIn(-500,500)else null
 private fun hasCalibration()=TakeTiming.fixedCalibration(savedCalibration(),latencyMs,manualTimingOverride)
 private fun setManualTiming(ms:Int){manualTimingOverride=true;latencyMs=ms.coerceIn(-500,500);calibrationMessage="Ajuste manual neste projeto; a calibração salva foi preservada.";saveProjectInfo()}
 private fun restoreCalibration(){calibrationResult=null;calibrationMessage="";manualTimingOverride=false;latencyMs=savedCalibration()?:0}
 private fun applyCalibration(){val result=calibrationResult?:return;if(!idle)return;manualTimingOverride=false;latencyMs=result.compensationMs;prefs.edit().putInt(calibrationKey(),latencyMs).apply();saveProjectInfo();calibrationMessage="Compensação aplicada ao perfil atual."}
 private fun supportsRaw()=audioManager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED).equals("true",ignoreCase=true)
 private var actualIn by mutableStateOf<String?>(null)
 private var actualOut by mutableStateOf<String?>(null)
 private val audioManager by lazy{getSystemService(AudioManager::class.java)}
 private var audioDevices by mutableStateOf<List<AudioDeviceInfo>>(emptyList())
 private val usbManager by lazy{getSystemService(android.hardware.usb.UsbManager::class.java)}
 private var usbHardware by mutableStateOf<List<UsbAudioProfile.Hardware>>(emptyList())
 private val usbPollHandler=Handler(Looper.getMainLooper())
 private val usbPoll=object:Runnable{
  override fun run(){refreshDevices();usbPollHandler.postDelayed(this,1000L)}
 }
 private fun refreshUsbHardware(){usbHardware=UsbAudioHardware.inventory(usbManager)}
 private fun refreshDevices(){
  val next=(AudioRoutes.devices(audioManager,true)+AudioRoutes.devices(audioManager,false)).distinctBy{it.id}
  val oldIds=audioDevices.filter{UsbAudioHardware.usb(it)}.map{it.id}.toSet()
  val newIds=next.filter{UsbAudioHardware.usb(it)}.map{it.id}.toSet()
  if(oldIds!=newIds){diagnostics.event("usb_route_change","inputs" to next.count{it.isSource&&UsbAudioHardware.usb(it)},"outputs" to next.count{it.isSink&&UsbAudioHardware.usb(it)},"during_session" to (live!=null));oboeBlockedRoute="";if(idle){actualIn=null;actualOut=null;actualBackend=null;actualBuffer=null}}
  audioDevices=next;refreshUsbHardware()
  if(live!=null&&activeRouteIds.any{id->next.none{it.id==id}}&&!routeInterrupted){
   routeInterrupted=true;recordAfterStop=null;playbackAfterStop=null;monitorAfterStop=false;monitor=false
   live?.stop()
  }
 }
 private fun sessionRoute(input:Boolean,choice:String):AudioDeviceInfo?{
  val selected=if(automaticAudio||choice.isNotEmpty()&&audioDevices.none{it.isSource==input&&AudioRoutes.key(it)==choice})AudioRoutes.AUTO else choice
  return UsbAudioHardware.resolve(audioManager,input,selected,usbHardware)
 }
 private fun usbRouteKey()=audioDevices.filter{UsbAudioHardware.usb(it)}.map{it.id}.sorted().joinToString(",")
 private fun preferredBackend(i:AudioDeviceInfo?,o:AudioDeviceInfo?,record:Boolean)=AudioBackend.effective(audioBackend,automaticAudio,i?.let{UsbAudioHardware.usb(it)}==true,o?.let{UsbAudioHardware.usb(it)}==true,record,OboeNative.available(),oboeBlockedRoute.isNotEmpty()&&oboeBlockedRoute==usbRouteKey())
 private fun plannedRoute(input:Boolean)=runCatching{sessionRoute(input,if(input)inputChoice else outputChoice)}.getOrNull()
 private fun plannedBackend()=preferredBackend(plannedRoute(true),plannedRoute(false),true)
 private fun plannedLabel(input:Boolean):String{
  val route=plannedRoute(input);if(route!=null)return AudioRoutes.label(route)
  val match=UsbAudioProfile.automatic(usbHardware,audioDevices.count{UsbAudioHardware.usb(it)&&(if(input)it.isSource else it.isSink)})
  return when(match){UsbAudioProfile.Match.WAITING->"USB · aguardando Android";UsbAudioProfile.Match.AMBIGUOUS->"USB · escolha manual";else->"Android · "+if(input)"microfone padrão" else "saída padrão"}
 }
 private fun fastTrackPresent()=usbHardware.any{it.fastTrack}
 private fun useFastTrack(){
  if(!idle)return
  refreshDevices()
  val hasIn=UsbAudioProfile.match(usbHardware,UsbAudioHardware.routes(audioManager,true).size)==UsbAudioProfile.Match.UNIQUE
  val hasOut=UsbAudioProfile.match(usbHardware,UsbAudioHardware.routes(audioManager,false).size)==UsbAudioProfile.Match.UNIQUE
  if(!hasIn||!hasOut){status="Fast Track: aguarde as duas rotas USB ou selecione manualmente.";return}
  inputChoice=AudioRoutes.AUTO;outputChoice=AudioRoutes.AUTO
  if(supportsRaw())captureMode=CaptureQuality.Mode.RAW
  else if(audioBackend==AudioBackend.STANDARD)captureMode=CaptureQuality.Mode.VOICE
  restoreCalibration();actualIn=null;actualOut=null;actualBuffer=null;saveProjectInfo()
  status="Fast Track: preferência automática USB ativa. Confirme a rota ao iniciar REC."
 }
 private val deviceCallback=object:AudioDeviceCallback(){
  override fun onAudioDevicesAdded(addedDevices:Array<out AudioDeviceInfo>){refreshDevices()}
  override fun onAudioDevicesRemoved(removedDevices:Array<out AudioDeviceInfo>){refreshDevices()}
 }
 private fun saveProjectInfo(){trace("project_settings","bpm" to exactBpm,"meter" to projectMeter,"latency_ms" to latencyMs,"buffer_frames" to bufferFrames,"capture_mode" to captureMode.name,"backend" to audioBackend.name,"capture24" to capture24,"automatic_audio" to automaticAudio,"auto_stable_buffer" to autoStableBuffer,"snap" to snapMode.name,"metronome" to metronome);prefs.edit().putString(projectKey("lyrics"),lyrics).putInt(projectKey("bpm"),bpm).putString(projectKey("exactBpm"),exactBpm.toString()).putInt(projectKey("meter"),projectMeter).putString(projectKey("firstBarOffset"),firstBarOffset.toString()).putBoolean(projectKey("musicalRuler"),musicalRuler).putString(projectKey("snapMode"),snapMode.name).putBoolean(projectKey("metronome"),metronome).putString(projectKey("songKey"),songKey).putString(projectKey("beatImportNote"),beatImportNote).putString(projectKey("inputChoice"),inputChoice).putString(projectKey("outputChoice"),outputChoice).putInt(projectKey("latencyMs"),latencyMs).putBoolean(projectKey("manualTimingOverride"),manualTimingOverride).putBoolean(projectKey("autoTakeTiming"),autoTakeTiming).putInt(projectKey("bufferFrames"),bufferFrames).putString(projectKey("captureMode"),captureMode.name).putString(projectKey("audioBackend"),audioBackend.name).putBoolean(projectKey("automaticAudio"),automaticAudio).putBoolean(projectKey("capture24"),capture24).putBoolean(projectKey("autoStableBuffer"),autoStableBuffer).apply()}

 private var masterOn by mutableStateOf(false)
 private var masterGain by mutableFloatStateOf(0f)
 private var masterCeiling by mutableFloatStateOf(-1f)
 private fun projectKey(k:String)=if(projectId=="legacy")k else "project."+projectId+"."+k
 private var masterMode by mutableStateOf(MasterDynamics.Mode.LEGACY)
 private fun master()=Wav.Master(masterOn,masterGain,masterCeiling,masterMode)
 private fun length(l:Lane)=if(l.frames>0)(l.frames-l.trimIn-l.trimOut).coerceAtLeast(1)else 0
 private fun loadProjects(){
  val raw=prefs.getString("projects",null)
  if(raw!=null)try{val arr=JSONArray(raw);for(i in 0 until arr.length()){val o=arr.getJSONObject(i);projects.add(ProjectLibrary.Entry(o.getString("id"),o.getString("name"),ProjectLibrary.stage(o.optString("stage")),o.optString("album"),ProjectLibrary.playlists(o.optString("playlists")),o.optLong("updated"),o.optInt("durationMs"),o.optInt("audioCount",-1),o.optBoolean("favorite")))}}catch(_:Exception){}
  if(projects.isEmpty())projects.add(ProjectLibrary.Entry("legacy","Projeto inicial"))
  projectId=prefs.getString("currentProject","legacy")?.takeIf{v->projects.any{it.id==v}}?:projects.first().id
 }
 private fun encodeProjects(entries:List<ProjectLibrary.Entry>):String{val a=JSONArray();entries.forEach{a.put(JSONObject().put("id",it.id).put("name",it.name).put("stage",it.stage).put("album",it.album).put("playlists",it.playlists.joinToString(",")).put("updated",it.updated).put("durationMs",it.durationMs).put("audioCount",it.audioCount).put("favorite",it.favorite))};return a.toString()}
 private fun saveProjects(){prefs.edit().putString("projects",encodeProjects(projects.toList())).putString("currentProject",projectId).apply()}
 private fun storedSummary(id:String):Pair<Int,Int>{
  val key=if(id=="legacy")"lanes" else "project."+id+".lanes"
  val raw=prefs.getString(key,null)
  var count=0;var end=0
  fun add(name:String,start:Int,trimIn:Int,trimOut:Int){
   if(name.isBlank()||File(name).name!=name)return
   try{val frames=Wav.info(File(filesDir,name)).frames
    val length=Wav.clipLength(frames,trimIn,trimOut);count++;end=maxOf(end,(start.coerceIn(0,Wav.MAX_FRAMES).toLong()+length).coerceAtMost(Wav.MAX_FRAMES.toLong()).toInt()/48)
   }catch(_:Exception){}
  }
  if(raw!=null){val arr=JSONArray(raw);for(i in 0 until arr.length()){val o=arr.getJSONObject(i);add(o.optString("file"),o.optInt("start"),o.optInt("trimIn"),o.optInt("trimOut"))}}
  else if(id=="legacy"){add("beat.wav",0,0,0);add("voice.wav",0,0,0)}
  return count to end
 }
 private fun refreshProjectSummary(touch:Boolean=false){
  val i=projects.indexOfFirst{it.id==projectId};if(i<0)return
  val old=projects[i];val n=lanes.count{it.frames>0}
  val duration=(lanes.filter{it.frames>0}.maxOfOrNull{it.start+length(it)}?:0)/48
  val next=old.copy(durationMs=duration,audioCount=n,updated=if(touch)System.currentTimeMillis()else old.updated)
  if(next!=old){projects[i]=next;saveProjects()}
 }
 private fun updateLibraryEntry(entry:ProjectLibrary.Entry){if(!idle)return;val i=projects.indexOfFirst{it.id==entry.id};if(i>=0){projects[i]=entry;saveProjects()}}
 private fun saveProgress(){saveProjectInfo();save();prefs.edit().putInt(projectKey("cursor"),libraryPreviewCursor?:cursor).apply();refreshProjectSummary(true);saveProjects()}
 private fun saveRevision():Boolean=runCatching{saveProgress();ProjectRevisions.write(filesDir,projectId,projects.firstOrNull{it.id==projectId}?.name?:"Projeto",prefs.all);true}.getOrElse{status="Erro: histórico não salvo: "+it.message;false}
 private fun restoreRevision(id:String,file:File):Boolean{
  if(!idle)return false
  return runCatching{
   val values=ProjectRevisions.read(filesDir,id,file)
   if(id!=projectId)switchProject(id)
   require(returnTransfer.isEmpty()||returnConfirmed){"Finalize o retorno EFG Connect antes de restaurar."}
   check(saveRevision()){"Não foi possível preservar a versão atual."}
   val edit=prefs.edit()
   ProjectRevisions.keys.forEach{k->edit.remove(projectKey(k))}
   for((k,v) in values){val key=projectKey(k);when(v){is String->edit.putString(key,v);is Boolean->edit.putBoolean(key,v);is Int->edit.putInt(key,v);is Float->edit.putFloat(key,v);is Long->edit.putLong(key,v)}}
   edit.remove(projectKey("returnTransfer")).remove(projectKey("returnRevision"))
   check(edit.commit()){"Falha ao restaurar versão."}
   lanes.clear();load();refreshProjectSummary(true);saveProjects();status="Versão restaurada; estado anterior preservado no histórico.";true
  }.getOrElse{status="Erro: "+it.message;false}
 }
 private fun switchProject(id:String){if(!idle||id==projectId||projects.none{it.id==id})return;saveProgress();projectId=id;lanes.clear();load();refreshProjectSummary();saveProjects();status="Projeto aberto."}
 private var incomingConnect by mutableStateOf<android.net.Uri?>(null)
 private var incomingReceipt:android.app.PendingIntent?=null
 private var returnTransfer by mutableStateOf("")
 private var returnConfirmed by mutableStateOf(false)
 private var returnRevision by mutableStateOf("")
 private var returnProvider:String?=null
 private var importedConnect by mutableIntStateOf(0)
 private var connectWorking by mutableStateOf<String?>(null)
 private fun updateConnectLyrics(raw:String){val next=JSONObject(raw).getString("freeLyrics");if(prefs.edit().putString(projectKey("connectWorking"),raw).putString(projectKey("lyrics"),next).commit()){connectWorking=raw;lyrics=next}else status="Erro: não foi possível salvar a letra."}
 private fun returnToLyricLab(){
  if(packageName!="com.efg.studio"){status="Lab: retorno ao LyricLab oficial desativado para proteger projetos.";return}
  if(!idle)return
  if(returnTransfer.isNotEmpty()&&!returnConfirmed){status="Retorno anterior ainda sem confirmação.";return}
  val raw=connectWorking?:return
  val name=prefs.getString(projectKey("connectOriginal"),null)?:return
  if(File(name).name!=name)return
  val original=File(filesDir,name);val transfer=UUID.randomUUID().toString();val revision=UUID.randomUUID().toString()
  val title=projects.firstOrNull{it.id==projectId}?.name?:return
  busy=true;status="Preparando retorno ao LyricLab…"
  thread{
   val result=runCatching{
    val dir=File(cacheDir,"efg-connect");dir.mkdirs();dir.listFiles()?.filter{System.currentTimeMillis()-it.lastModified()>86400000L}?.forEach{it.delete()}
    require(dir.usableSpace>EfgConnect.MAX_BEAT+EfgConnect.MAX_MANIFEST){"Espaço insuficiente"}
    val dest=File(dir,transfer+".efgproject")
    val pkg=ConnectTransport.createReturn(raw,title,original,dest,transfer,revision)
    require(ConnectTransport.trusted(this,pkg)){"LyricLab compatível não instalado ou assinatura divergente"}
    val uri=androidx.core.content.FileProvider.getUriForFile(this,packageName+".connect",dest)
    android.content.Intent(EfgConnect.ACTION).setPackage(pkg).setDataAndType(uri,EfgConnect.MIME).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION).apply{
     clipData=android.content.ClipData.newRawUri("EFG Connect",uri);putExtra(ConnectTransport.ACK,ConnectTransport.receipt(this@MainActivity,transfer))
    }
   }
   runOnUiThread{
    busy=false
    if(closed)return@runOnUiThread
    result.onSuccess{i->runCatching{check(prefs.edit().putString(projectKey("returnTransfer"),transfer).putString(projectKey("returnRevision"),revision).commit());returnTransfer=transfer;returnRevision=revision;returnConfirmed=false;startActivity(i);status="Retorno enviado; aguardando confirmação de importação."}.onFailure{prefs.edit().remove(projectKey("returnTransfer")).remove(projectKey("returnRevision")).commit();returnTransfer="";returnRevision="";status="Erro: atualize o LyricLab para receber revisões."}}.onFailure{status="Erro: "+it.message}
   }
  }
 }
 private fun trustedConnectUri(uri:android.net.Uri):Boolean=runCatching{
  val authority=uri.authority?:return false
  val provider=packageManager.resolveContentProvider(authority,0)?:return false
  val pkg=provider.packageName
  if(pkg !in listOf("com.lyriclab.efg","com.lyriclab.efg.qa")||authority!=pkg+".connect")return false
  val info=if(android.os.Build.VERSION.SDK_INT>=28)packageManager.getPackageInfo(pkg,PackageManager.GET_SIGNING_CERTIFICATES)else packageManager.getPackageInfo(pkg,PackageManager.GET_SIGNATURES)
  val signs=if(android.os.Build.VERSION.SDK_INT>=28)info.signingInfo?.apkContentsSigners else info.signatures
  signs?.size==1&&java.security.MessageDigest.getInstance("SHA-256").digest(signs[0].toByteArray()).joinToString(""){"%02x".format(it.toInt() and 255)}=="41e11a5e0087719f7fdf3f6854a68759a13a057c6d29a6c2e22be45f7f49dcee"
 }.getOrDefault(false)
 private fun receiveConnect(i:android.content.Intent?){
  if(i?.action==EfgConnect.ACTION){
   val uri=i.data
   if(uri?.scheme=="content"&&i.type==EfgConnect.MIME&&incomingConnect==null&&trustedConnectUri(uri)){incomingConnect=uri;incomingReceipt=ConnectTransport.incomingReceipt(this,i);returnProvider=packageManager.resolveContentProvider(uri.authority!!,0)?.packageName}
   else status="Erro: transferência EFG Connect inválida ou já aguardando confirmação."
  }
 }
 override fun onNewIntent(intent:android.content.Intent){super.onNewIntent(intent);setIntent(intent);receiveConnect(intent)}
 private val connectPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri?.scheme=="content"&&incomingConnect==null)incomingConnect=uri}
 private fun importConnect(uri:android.net.Uri){
  if(!idle)return
  val receipt=incomingReceipt;val sourceProvider=returnProvider;returnProvider=null;incomingReceipt=null;incomingConnect=null;saveProgress()
  val previous=projectId;val id=UUID.randomUUID().toString();val original=File(filesDir,"connect-"+id+".source");val wav=File(filesDir,"connect-"+id+".wav")
  busy=true;status="Verificando projeto LyricLab…"
  thread{
   val result=runCatching{
    require(filesDir.usableSpace>150L*1024*1024){"Espaço insuficiente para importar"}
    val meta=contentResolver.openInputStream(uri)?.use{EfgConnect.extract(it,original)}?:error("Pacote indisponível")
    require(sourceProvider==null||sourceProvider==meta.sourceApp){"Origem do pacote divergente"}
    try{Wav.info(original);original.copyTo(wav,overwrite=false)}catch(_:Exception){wav.delete();AudioImport.decode(original,wav)}
    val frames=Wav.info(wav).frames
    require(kotlin.math.abs(frames/48000.0-meta.duration)<=1.0){"Duração do instrumental diverge do manifesto"}
    meta to frames
   }
   runOnUiThread{
    if(closed){wav.delete();original.delete();return@runOnUiThread}
    busy=false
    val data=result.getOrNull()
    if(data==null||projectId!=previous||!idle){wav.delete();original.delete();status="Erro: "+(result.exceptionOrNull()?.message?:"Sessão alterada.");return@runOnUiThread}
    val (meta,frames)=data
    if(projects.any{p->prefs.getString("project."+p.id+".connectTransfer",null)==meta.transferId||prefs.getString("project."+p.id+".connectRevision",null)==meta.revisionId||runCatching{val old=JSONObject(prefs.getString("project."+p.id+".connectManifest",null)?:return@runCatching false);old.optString("transferId")==meta.transferId||old.optString("revisionId")==meta.revisionId}.getOrDefault(false)}){wav.delete();original.delete();status="Erro: revisão já importada.";return@runOnUiThread}
    val lane=Lane(UUID.randomUUID().toString(),meta.originalName,file=wav.name,frames=frames,gain=1f,color=0xFF4FB0D8L,isBeat=true)
    val vocal=Lane(UUID.randomUUID().toString(),"Vocal 1",icon="mic")
    val entry=ProjectLibrary.Entry(id,meta.title,updated=System.currentTimeMillis(),durationMs=frames/48,audioCount=1)
    val key="project."+id+"."
    val markerJson=JSONArray();meta.markers.forEach{m->markerJson.put(JSONObject().put("id",m.id).put("name",m.label).put("ms",(m.seconds*1000).roundToInt().coerceIn(0,(Wav.MAX_MS-1))))}
    val ok=prefs.edit().putString("projects",encodeProjects(projects.toList()+entry)).putString(key+"lanes",JSONArray().put(encodeLane(lane)).put(encodeLane(vocal)).toString()).putString(key+"selected",vocal.id)
      .putString(key+"lyrics",meta.lyrics).putInt(key+"bpm",meta.bpm.roundToInt()).putString(key+"exactBpm",meta.bpm.toString()).putInt(key+"meter",meta.meter).putString(key+"firstBarOffset",meta.offset.toString())
      .putString(key+"songKey",meta.key).putBoolean(key+"musicalRuler",true).putString(key+"markers",markerJson.toString()).putString(key+"connectManifest",meta.raw).putString(key+"connectWorking",meta.raw).putString(key+"connectTransfer",meta.transferId).putString(key+"connectRevision",meta.revisionId).putString(key+"connectOriginal",original.name).commit()
    if(!ok){wav.delete();original.delete();status="Erro: não foi possível salvar o projeto importado.";return@runOnUiThread}
    projects.add(entry);switchProject(id);importedConnect++;status="Projeto LyricLab importado em nova sessão."
    if(receipt?.creatorPackage==meta.sourceApp)runCatching{receipt.send()}
   }
  }
 }
 private var libraryPreviewCursor:Int?=null
 private fun listenProject(id:String){
  if(!idle)return
  switchProject(id)
  if(audio().isEmpty()){status="Erro: nenhum áudio audível neste projeto.";return}
  val previous=cursor;cursor=0;libraryPreviewCursor=previous;preview()
  if(!playing){cursor=previous;libraryPreviewCursor=null}
 }
 private fun newProject(name:String){if(!idle)return;val p=ProjectLibrary.Entry(UUID.randomUUID().toString(),name.trim().take(64),updated=System.currentTimeMillis());projects.add(p);switchProject(p.id);save();saveProjects()}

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
 private var live:LiveSession?=null
 private var backgroundPlaybackToken:String?=null
 private var activityVisible=false
 private var monitor by mutableStateOf(false)
 private var monitoring by mutableStateOf(false)
 private var monitorOnly by mutableStateOf(false)
 private var monitorDry by mutableStateOf(false)
 private var monitorLane by mutableStateOf("")
 private var peakFrame by mutableStateOf(PeakMeter.Frame())
 private var inputLevel by mutableFloatStateOf(0f)
 private var outputLevel by mutableFloatStateOf(0f)
 private var dropouts by mutableIntStateOf(0)
 private val canMix get()=!busy
 private fun liveSnapshot()=LiveDsp.Snapshot(lanes.associate{l->l.id to LiveDsp.Control(l.gain,l.pan,l.muted,l.solo,l.hp,l.drive,l.sidechain,l.duck,TuneInsert.slots(DelaySync.slots(slots(l),exactBpm),songKey),l.clipGainDb,l.envelope,l.trackId)}.let{controls->if(monitorLane.startsWith("monitor:")){val source=monitorLane.removePrefix("monitor:");controls+(monitorLane to (controls[source]?:LiveDsp.Control(gain=1f)).copy(trackId=monitorLane))}else controls},master(),monitor,TuneInsert.rack(DelaySync.rack(if(monitorLane.startsWith("monitor:"))rack.assign(monitorLane,rack.assigned(monitorLane.removePrefix("monitor:")))else rack,exactBpm),songKey),monitorDry)
 private var target=""
 private val idle get()=!busy&&!recording&&!playing&&!monitorOnly
 private fun path(l:Lane)=File(filesDir,l.file)
 private fun metadata(l:Lane):Lane=if(l.file.isNotBlank())try{val f=path(l);l.copy(frames=Wav.info(f).frames)}catch(_:Exception){l}else l
 private data class EditState(val lanes:List<Lane>,val rack:MixRack.State)
 private val undoHistory=mutableStateListOf<EditState>()
 private val redoHistory=mutableStateListOf<EditState>()
 private var editBaseline:EditState?=null
 private fun resetHistory(){undoHistory.clear();redoHistory.clear();editBaseline=EditState(lanes.toList(),rack)}
 private fun trackHistory(){
  val current=EditState(lanes.toList(),rack);val before=editBaseline
  if(before!=null&&before!=current){if(undoHistory.size>=32)undoHistory.removeAt(0);undoHistory.add(before);redoHistory.clear()}
  editBaseline=current
 }
 private fun editHistory(redo:Boolean){
  if(!idle)return
  val from=if(redo)redoHistory else undoHistory;val to=if(redo)undoHistory else redoHistory
  if(from.isEmpty())return
  val restored=from.removeAt(from.lastIndex)
  if(to.size>=32)to.removeAt(0);to.add(EditState(lanes.toList(),rack))
  lanes.clear();lanes.addAll(restored.lanes);rack=restored.rack
  if(lanes.none{it.id==selected})selected=lanes.firstOrNull()?.id.orEmpty()
  editBaseline=restored;save();status=if(redo)"Edição refeita." else "Edição desfeita."
 }
 private var beatAnalysis by mutableStateOf<BeatIntelligence.Result?>(null)
 private fun analyzeBeat(){
  if(!idle)return
  val lane=lanes.firstOrNull{it.id==selected&&it.frames>0}?:run{status="Erro: selecione a pista instrumental com áudio.";return}
  val activeProject=projectId;busy=true;beatAnalysis=null;status="Analisando ritmo e tonalidade…"
  thread{
   val result=runCatching{BeatIntelligence.analyze(path(lane),lane.trimIn,lane.trimOut)}
   runOnUiThread{if(!closed){busy=false;if(projectId==activeProject&&lanes.any{it==lane}){beatAnalysis=result.getOrNull();if(result.isSuccess){val resolved=BeatImportPolicy.resolve(bpm,exactBpm,songKey,beatAnalysis);bpm=resolved.bpm;exactBpm=resolved.exactBpm;songKey=resolved.key;beatImportNote=resolved.note;saveProjectInfo();live?.snapshot=liveSnapshot()};status=result.exceptionOrNull()?.let{"Erro: "+it.message}?:"Análise concluída · BPM e tom aplicados quando identificados."}}}
  }
 }
 private data class AlignmentProposal(val target:Lane,val reference:Lane,val start:Int,val score:Double)
 private var alignment by mutableStateOf<AlignmentProposal?>(null)
 private fun compareVocals(ref:Lane,l:Lane){
  if(!idle||l.frozen!=null||ref.id==l.id)return
  val project=projectId;alignment=null;busy=true;status="Comparando transientes vocais…"
  thread{
   val outcome=runCatching{VocalAlign.match(VocalAlign.envelope(path(ref),ref.trimIn,ref.trimOut),VocalAlign.envelope(path(l),l.trimIn,l.trimOut))}
   runOnUiThread{if(!closed){busy=false;val m=outcome.getOrNull()
    if(m!=null&&projectId==project&&lanes.contains(ref)&&lanes.contains(l)){
     val at=ref.start-m.lagFrames
     if(at>=0&&at.toLong()+length(l)<=Wav.MAX_FRAMES){alignment=AlignmentProposal(l,ref,at,m.score);status="Sugestão de alinhamento disponível."}else status="Erro: alinhamento fora da sessão."
    }else status="Erro: comparação inconclusiva; ajuste manualmente."
   }}
  }
 }
 private var vocalPitch by mutableStateOf<VocalPitch.Result?>(null)
 private var vocalPitchLane by mutableStateOf("")
 private fun analyzeVocal(){
  if(!idle)return
  val l=lanes.firstOrNull{it.id==selected&&it.frames>0}?:return
  val activeProject=projectId;vocalPitch=null;vocalPitchLane="";busy=true;status="Analisando F0 vocal…"
  thread{
   val outcome=runCatching{VocalPitch.analyze(path(l),l.trimIn,l.trimOut)}
   runOnUiThread{if(!closed){busy=false;if(projectId==activeProject&&lanes.any{it==l}){vocalPitch=outcome.getOrNull();vocalPitchLane=l.name;status=outcome.exceptionOrNull()?.let{"Erro: "+it.message}?:"Análise vocal concluída."}}}
  }
 }
 private data class GraphDraft(val project:String,val lane:Lane,val notes:List<TuneGraph.Note>,val duration:Int,val preserve:Boolean)
 private var graphDraft by mutableStateOf<GraphDraft?>(null)
 private fun graphLane(owner:String):Lane?{
  val bus=MixRack.index(owner)
  return lanes.firstOrNull{it.id==(if(bus==null)owner else selected)&&it.frames>0&&!it.isBeat&&it.frozen==null&&(bus==null||rack.assigned(it.id)==bus)}
 }
 private fun openTuneGraph(owner:String,s:Inserts.Slot){
  if(!idle)return
  val l=graphLane(owner)?:run{status="Selecione um clipe vocal ligado a este canal.";return}
  if(length(l)>TuneCorrection.MAX_CLIP_FRAMES){status="Tune Graph: selecione um clipe de até 60 segundos.";return}
  val project=projectId;busy=true;status="Analisando notas para Tune Graph…"
  thread{
   val outcome=runCatching{
    require(Wav.info(path(l)).channels==1){"Tune Graph requer voz mono"}
    val r=VocalPitch.analyze(path(l),l.trimIn,l.trimOut)
    val notes=TuneGraph.notes(r);require(notes.isNotEmpty()){"Nenhuma nota estável detectada"}
    GraphDraft(project,l,notes,r.analyzedMs,s.extra>=.5f)
   }
   runOnUiThread{if(!closed){busy=false;if(projectId==project&&lanes.contains(l)){graphDraft=outcome.getOrNull();status=outcome.exceptionOrNull()?.let{"Erro: "+it.message}?:"Selecione uma nota para editar."}}}
  }
 }
 private fun applyTuneGraph(d:GraphDraft,edits:List<TuneGraph.Edit>){
  if(!idle||projectId!=d.project||!lanes.contains(d.lane)||edits.isEmpty()||!TuneGraph.valid(edits))return
  val l=d.lane;val dest=File(filesDir,"tune-"+UUID.randomUUID()+".wav")
  val source=l.tuneSource.ifBlank{l.file}
  if(!File(filesDir,source).isFile){status="Original indisponível; edição cancelada.";return}
  graphDraft=null;busy=true;status="Renderizando notas selecionadas…"
  thread{
   val outcome=runCatching{TuneCorrection.render(path(l),dest,l.trimIn,l.trimOut,TuneCorrection.Settings(amount=1f,speedMs=5f,preserveFormants=d.preserve),edits)}
   runOnUiThread{
    if(!closed){busy=false;val result=outcome.getOrNull()
     if(result!=null&&projectId==d.project&&lanes.contains(l)){change(l.id){it.copy(file=dest.name,tuneSource=source)};vocalPitch=null;status="Tune Graph aplicado. Original preservado; FX continuam independentes."}
     else{dest.delete();status="Erro: "+(outcome.exceptionOrNull()?.message?:"Sessão alterada.")}
    }else dest.delete()
   }
  }
 }
 private fun restoreTune(){
  if(!idle)return
  val l=lanes.firstOrNull{it.id==selected&&it.file.startsWith("tune-")&&it.tuneSource.isNotBlank()&&it.frozen==null}?:return
  val info=runCatching{Wav.info(File(filesDir,l.tuneSource))}.getOrNull()
  if(info==null||info.frames!=l.frames){status="Erro: original indisponível; correção preservada.";return}
  change(l.id){it.copy(file=l.tuneSource,tuneSource="")};vocalPitch=null;status="Vocal original restaurado."
 }
 private var masterMeter by mutableStateOf<MasterMeter.Result?>(null)
 private fun analyzeMaster(){
  if(!idle)return
  val tracks=audio();if(tracks.isEmpty())return
  val state=master();val routing=TuneInsert.rack(DelaySync.rack(rack,exactBpm),songKey);val temp=File(cacheDir,"master-meter-"+UUID.randomUUID()+".wav")
  masterMeter=null;busy=true;status="Medindo render do master…"
  thread{
   val outcome=runCatching{Wav.mix(tracks,temp,state,routing);MasterMeter.analyze(temp)}
   temp.delete()
   runOnUiThread{if(!closed){busy=false;masterMeter=outcome.getOrNull();status=outcome.exceptionOrNull()?.let{"Erro: "+it.message}?:"Medição do render concluída."}}
  }
 }
 private fun freezeLane(l:Lane){
  if(lanes.count{it.trackId==l.trackId}>1){status="Erro: congelamento de pista com múltiplos clipes ainda não disponível.";return}
  if(!idle||l.frames<=0||l.frozen!=null)return
  val project=projectId;val dest=File(filesDir,"freeze-"+UUID.randomUUID()+".wav")
  val track=Wav.Track(path(l),1f,0f,trimIn=l.trimIn,trimOut=l.trimOut,inserts=TuneInsert.slots(DelaySync.slots(slots(l),exactBpm),songKey),id=l.id,clipGainDb=l.clipGainDb,envelope=l.envelope)
  busy=true;status="Congelando efeitos da pista…"
  thread{
   val result=runCatching{TrackFreeze.render(track,dest,Wav.MAX_FRAMES-l.start)}
   runOnUiThread{if(!closed){busy=false;val i=lanes.indexOf(l);val n=result.getOrNull()
    if(n!=null&&i>=0&&projectId==project){lanes[i]=l.copy(file=dest.name,frames=n,trimIn=0,trimOut=0,clipGainDb=0f,envelope=ClipEnvelope(),hp=false,drive=0f,inserts=emptyList(),frozen=l);save();status="FX congelados; fonte preservada."}
    else{dest.delete();status="Erro: "+(result.exceptionOrNull()?.message?:"Sessão alterada.")}
   }else dest.delete()}
  }
 }
 private fun unfreezeLane(l:Lane){
  if(!idle)return
  val original=l.frozen?:return
  if(!path(original).isFile){status="Erro: fonte original indisponível; render preservado.";return}
  val i=lanes.indexOf(l);if(i<0)return
  lanes[i]=original.copy(name=l.name,gain=l.gain,pan=l.pan,muted=l.muted,solo=l.solo,color=l.color,icon=l.icon,sidechain=l.sidechain,duck=l.duck,frozen=null)
  save();status="Pista descongelada."
 }
 private fun denoiseClip(l:Lane,strength:Float){
  if(!idle||l.frozen!=null||length(l)<ClipDenoise.PROFILE)return
  val activeProject=projectId;val filename="denoise-"+UUID.randomUUID()+".wav";val dest=File(filesDir,filename)
  busy=true;status="Reduzindo ruído do clipe…"
  thread{
   val result=runCatching{ClipDenoise.render(path(l),dest,l.trimIn,strength)}
   runOnUiThread{if(!closed){busy=false
    if(result.isSuccess&&projectId==activeProject&&lanes.any{it==l}){change(l.id){it.copy(file=filename)};status="Redução aplicada em cópia. Undo restaura o original."}
    else{dest.delete();status="Erro: "+(result.exceptionOrNull()?.message?:"Sessão alterada.")}
   }else dest.delete()}
  }
 }
 private fun normalizeClip(l:Lane){
  if(!idle||l.frames<=0)return
  val activeProject=projectId;busy=true;status="Analisando pico do clipe…"
  thread{
   val outcome=runCatching{ClipGain.normalizeDb(ClipGain.peak(path(l),l.trimIn,l.trimOut))}
   runOnUiThread{
    if(!closed){busy=false
     val value=outcome.getOrNull()
     if(projectId==activeProject&&lanes.any{it==l}&&value!=null){change(l.id){it.copy(clipGainDb=value)};status="Normalização de pico aplicada · "+String.format(java.util.Locale.ROOT,"%.1f dB",value)}
     else status=outcome.exceptionOrNull()?.let{"Erro: "+it.message}?: "Clipe silencioso ou alterado; normalização não aplicada."
    }
   }
  }
 }
 private fun renameProject(name:String){if(!idle||name.isBlank())return;val i=projects.indexOfFirst{it.id==projectId};if(i>=0){projects[i]=projects[i].copy(name=name.trim().take(64));saveProjectInfo();save();saveProjects();status="Projeto salvo localmente."}}
 private fun encodeLane(l:Lane):JSONObject=JSONObject().put("id",l.id).put("trackId",l.trackId).put("tuneSource",l.tuneSource).put("name",l.name).put("color",l.color).put("icon",l.icon).put("isBeat",l.isBeat).put("clipGainDb",l.clipGainDb.toDouble()).put("fadeInStart",l.envelope.inStart).put("fadeInFrames",l.envelope.inFrames).put("fadeOutEnd",l.envelope.outEnd).put("fadeOutFrames",l.envelope.outFrames).put("file",l.file).put("gain",l.gain.toDouble()).put("pan",l.pan.toDouble()).put("muted",l.muted).put("solo",l.solo).put("start",l.start).put("hp",l.hp).put("drive",l.drive.toDouble()).put("trimIn",l.trimIn).put("trimOut",l.trimOut).put("sidechain",l.sidechain).put("duck",l.duck.toDouble()).put("inserts",encodeSlots(l)).also{j->l.frozen?.let{j.put("frozenSource",encodeLane(it.copy(frozen=null)))}}
 private fun decodeLane(o:JSONObject,allowFrozen:Boolean=true):Lane{
  val l=metadata(Lane(o.getString("id"),o.getString("name"),o.optString("file"),o.optDouble("gain",.7).toFloat(),o.optDouble("pan",0.0).toFloat(),o.optBoolean("muted"),o.optBoolean("solo"),o.optInt("start"),o.optBoolean("hp"),o.optDouble("drive",0.0).toFloat(),trimIn=o.optInt("trimIn"),trimOut=o.optInt("trimOut"),sidechain=o.optString("sidechain"),duck=o.optDouble("duck",0.0).toFloat(),inserts=decodeSlots(o),color=o.optLong("color"),icon=o.optString("icon","audio"),clipGainDb=ClipGain.safe(o.optDouble("clipGainDb",0.0).toFloat()),envelope=ClipEnvelope(o.optInt("fadeInStart").coerceIn(0,Wav.MAX_FRAMES),o.optInt("fadeInFrames").coerceIn(0,480000),o.optInt("fadeOutEnd").coerceIn(0,Wav.MAX_FRAMES),o.optInt("fadeOutFrames").coerceIn(0,480000)),trackId=o.optString("trackId",o.getString("id")).ifBlank{o.getString("id")},tuneSource=o.optString("tuneSource").takeIf{File(it).name==it}.orEmpty()))
  val source=if(allowFrozen)o.optJSONObject("frozenSource")?.let{decodeLane(it,false)}else null
  return l.copy(frozen=source?.takeIf{it.id==l.id&&it.file.isNotBlank()&&File(it.file).name==it.file&&it.frames>0},isBeat=o.optBoolean("isBeat",BeatImportPolicy.isBeatPreset(l.name)))
 }
 private fun save(){
  val changed=editBaseline!=EditState(lanes.toList(),rack)
  trackHistory()
  refreshProjectSummary(changed)
  live?.snapshot=liveSnapshot()
  val busJson=JSONArray();rack.channels.forEachIndexed{i,c->val sends=JSONObject();c.sends.forEach{(to,v)->sends.put(to.toString(),v.toDouble())};busJson.put(JSONObject().put("name",c.name).put("color",c.color).put("gain",c.gain.toDouble()).put("pan",c.pan.toDouble()).put("mute",c.mute).put("solo",c.solo).put("sends",sends).put("sidechain",c.sidechain?:-1).put("fxBypass",c.fxBypass).put("sidechainLevel",c.sidechainLevel.toDouble()).put("gainAutomation",MixAutomation.encode(c.gainAutomation)).put("panAutomation",MixAutomation.encode(c.panAutomation)).put("inserts",encodeSlots(rackLane(i))))};val assign=JSONObject();rack.assignments.forEach{(k,v)->assign.put(k,v)}
  prefs.edit().putString(projectKey("rack"),JSONObject().put("channels",busJson).put("assign",assign).toString()).apply()
  val arr=JSONArray()
  lanes.forEach{l->arr.put(encodeLane(l))}
  diagnostics.actionState(projectId,diagnosticSession,cursor,arr.toString(),busJson.toString(),assign.toString(),JSONObject().put("masterOn",masterOn).put("masterGain",masterGain.toDouble()).put("masterCeiling",masterCeiling.toDouble()).put("masterMode",masterMode.name).put("theme",paletteIndex).toString())
  prefs.edit().putString(projectKey("lanes"),arr.toString()).putString(projectKey("selected"),selected).putBoolean(projectKey("masterOn"),masterOn).putFloat(projectKey("masterGain"),masterGain).putFloat(projectKey("masterCeiling"),masterCeiling).putString(projectKey("masterMode"),masterMode.name).putInt("theme",paletteIndex).putString("motion",motion).apply()
 }
 private fun load(){
  returnPoint=TransportReturn.decode(prefs.getInt(projectKey("returnPoint"),-1))
  val originalManifest=prefs.getString(projectKey("connectManifest"),null)
  connectWorking=prefs.getString(projectKey("connectWorking"),originalManifest?.takeIf{runCatching{JSONObject(it).getString("freeLyrics")==prefs.getString(projectKey("lyrics"),"")}.getOrDefault(false)})
  returnTransfer=prefs.getString(projectKey("returnTransfer"),"")?:"";returnRevision=prefs.getString(projectKey("returnRevision"),"")?:"";returnConfirmed=false
  loadMarkers()
  rack=MixRack.State();prefs.getString(projectKey("rack"),null)?.let{raw->try{val o=JSONObject(raw);val a=o.getJSONArray("channels");require(a.length()==MixRack.COUNT);val channels=List(MixRack.COUNT){i->val c=a.getJSONObject(i);val sends=c.getJSONObject("sends");MixRack.Channel(c.getString("name"),c.optLong("color"),c.optDouble("gain",1.0).toFloat().coerceIn(0f,2f),c.optDouble("pan").takeIf{it.isFinite()}?.toFloat()?.coerceIn(-1f,1f)?:0f,c.optBoolean("mute"),c.optBoolean("solo"),sends.keys().asSequence().associate{it.toInt() to sends.getDouble(it).toFloat()},c.optInt("sidechain",-1).takeIf{it in 1 until MixRack.COUNT},decodeSlots(c).orEmpty().take(MixRack.SLOTS),c.optBoolean("fxBypass"),c.optDouble("sidechainLevel",1.0).toFloat().coerceIn(0f,1f),MixAutomation.decode(c.optJSONArray("gainAutomation"),0f,2f),MixAutomation.decode(c.optJSONArray("panAutomation"),-1f,1f))};val routes=o.getJSONObject("assign");val next=MixRack.State(channels,routes.keys().asSequence().associate{it to routes.getInt(it)});next.order();rack=next}catch(_:Exception){status="Roteamento inválido; usando Master direto."}}
  lyrics=prefs.getString(projectKey("lyrics"),"")?:"";bpm=prefs.getInt(projectKey("bpm"),120).coerceIn(20,300);musicalRuler=prefs.getBoolean(projectKey("musicalRuler"),false);snapMode=MusicalGrid.Snap.parse(prefs.getString(projectKey("snapMode"),"OFF")?:"OFF");metronome=prefs.getBoolean(projectKey("metronome"),false);songKey=prefs.getString(projectKey("songKey"),"Não definida")?:"Não definida";inputChoice=prefs.getString(projectKey("inputChoice"),"")?:"";outputChoice=prefs.getString(projectKey("outputChoice"),"")?:"";latencyMs=prefs.getInt(projectKey("latencyMs"),0).coerceIn(-500,500);manualTimingOverride=prefs.getBoolean(projectKey("manualTimingOverride"),false);autoTakeTiming=prefs.getBoolean(projectKey("autoTakeTiming"),true);takeTimingNote="";bufferFrames=AudioBufferConfig.normalize(prefs.getInt(projectKey("bufferFrames"),0));captureMode=CaptureQuality.mode(prefs.getString(projectKey("captureMode"),"RAW")?:"RAW");audioBackend=AudioBackend.parse(prefs.getString(projectKey("audioBackend"),"STANDARD")?:"STANDARD");automaticAudio=prefs.getBoolean(projectKey("automaticAudio"),true);actualBackend=null;capture24=prefs.getBoolean(projectKey("capture24"),false);autoStableBuffer=prefs.getBoolean(projectKey("autoStableBuffer"),false);actualBits=null;actualCapture=null;captureStats=CaptureQuality.Stats();actualBuffer=null;actualIn=null;actualOut=null
  beatImportNote=prefs.getString(projectKey("beatImportNote"),"")?:""
  exactBpm=prefs.getString(projectKey("exactBpm"),null)?.toDoubleOrNull()?.takeIf{it.isFinite()&&it in 20.0..300.0}?:bpm.toDouble();projectMeter=prefs.getInt(projectKey("meter"),4).coerceIn(1,16);firstBarOffset=prefs.getString(projectKey("firstBarOffset"),null)?.toDoubleOrNull()?.takeIf{it.isFinite()&&it in 0.0..Wav.MAX_SECONDS.toDouble()}?:0.0
  masterOn=prefs.getBoolean(projectKey("masterOn"),false);masterGain=prefs.getFloat(projectKey("masterGain"),0f);masterCeiling=prefs.getFloat(projectKey("masterCeiling"),-1f);masterMode=MasterDynamics.mode(prefs.getString(projectKey("masterMode"),"LEGACY")?:"LEGACY")
  val raw=prefs.getString(projectKey("lanes"),null)
  if(raw!=null){try{val a=JSONArray(raw);for(i in 0 until a.length()){val o=a.getJSONObject(i)
   lanes.add(decodeLane(o))
  }}catch(_:Exception){status="Não foi possível ler a sessão; arquivos de áudio preservados."}}
  else if(projectId=="legacy"){
   if(StudioLayoutPolicy.restoreLegacyAudio(true,false,File(filesDir,"beat.wav").isFile))lanes.add(metadata(Lane("beat","Instrumental","beat.wav",prefs.getFloat("bg",.7f),prefs.getFloat("bp",0f))))
   if(StudioLayoutPolicy.restoreLegacyAudio(true,false,File(filesDir,"voice.wav").isFile))lanes.add(metadata(Lane("voice","Voz principal","voice.wav",prefs.getFloat("vg",.8f),prefs.getFloat("vp",0f))))
  }
  // A new project has no implicit tracks; stored sessions are restored unchanged.
  selected=prefs.getString(projectKey("selected"),null)?.takeIf{v->lanes.any{it.id==v}} ?: lanes.firstOrNull()?.id.orEmpty()
  cursor=prefs.getInt(projectKey("cursor"),0).coerceIn(0,(Wav.MAX_MS-1))
  beatAnalysis=null;masterMeter=null;vocalPitch=null;vocalPitchLane="";graphDraft=null;alignment=null;peakFrame=PeakMeter.Frame()
  resetHistory()
 }
 private fun change(id:String,persist:Boolean=true,f:(Lane)->Lane){val i=lanes.indexOfFirst{it.id==id};if(i>=0){
  val old=lanes[i];val next=f(old)
  if(old.frozen!=null&&next!=old.copy(name=next.name,gain=next.gain,pan=next.pan,muted=next.muted,solo=next.solo,color=next.color,icon=next.icon,sidechain=next.sidechain,duck=next.duck)){status="Erro: descongele a pista antes de editar o áudio.";return}
  lanes[i]=next
  for(j in lanes.indices)if(j!=i&&lanes[j].trackId==old.trackId){
   val sibling=lanes[j];lanes[j]=sibling.copy(name=next.name,gain=next.gain,pan=next.pan,muted=next.muted,solo=next.solo,hp=next.hp,drive=next.drive,sidechain=next.sidechain,duck=next.duck,inserts=next.inserts,color=next.color,icon=next.icon)
  }
  if(persist)save()
 }}
 private fun add(name:String,color:Long=0L,icon:String="audio"):Lane{val l=Lane(UUID.randomUUID().toString(),name,color=color,icon=icon);lanes.add(l);selected=l.id;save();return l}
 private fun audio(exclude:String=""):List<Wav.Track>{
  val hasSolo=lanes.any{it.solo&&!it.muted&&it.frames>0&&it.id!=exclude}
  val tracks=lanes.filter{it.id!=exclude&&it.frames>0&&!it.muted&&(!hasSolo||it.solo)}
  return tracks.map{Wav.Track(path(it),it.gain,it.pan,it.start,it.hp,it.drive,it.trimIn,it.trimOut,tracks.indexOfFirst{t->t.id==it.sidechain},it.duck,TuneInsert.slots(DelaySync.slots(slots(it),exactBpm),songKey),it.id,it.clipGainDb,it.envelope,it.trackId)}
 }
 private fun split(l:Lane){
  if(!idle||lanes.size>=32||l.frozen!=null)return
  val parts=TimelineMath.split(l.start,l.frames,l.trimIn,l.trimOut,snapFrame(cursor*48))
  if(parts==null){status="Posicione a agulha dentro do clipe.";return}
  val i=lanes.indexOfFirst{it.id==l.id};if(i<0)return
  val second=l.copy(id=UUID.randomUUID().toString(),name=l.name,start=parts.secondStart,trimIn=parts.secondTrimIn)
  lanes[i]=l.copy(trimOut=parts.firstTrimOut);lanes.add(i+1,second);rack=rack.copy(assignments=rack.assignments+(second.id to rack.assigned(l.id)));selected=second.id;save();status="Corte salvo; WAV original preservado."
 }
 private fun duplicateClip(l:Lane){
  if(!idle||l.frames<=0||lanes.size>=32||l.frozen!=null)return
  val start=l.start+length(l)
  if(start+length(l)>Wav.MAX_FRAMES){status="A cópia excederia o limite da sessão.";return}
  val i=lanes.indexOfFirst{it.id==l.id};if(i<0)return
  val copy=l.copy(id=UUID.randomUUID().toString(),name=l.name,start=start)
  lanes.add(i+1,copy);rack=rack.copy(assignments=rack.assignments+(copy.id to rack.assigned(l.id)));selected=copy.id;save();status="Clipe duplicado."
 }
 private fun removeClip(l:Lane){if(idle&&l.frames>0){
  val sibling=lanes.firstOrNull{it.trackId==l.trackId&&it.id!=l.id}
  if(sibling!=null){lanes.removeAll{it.id==l.id};rack=rack.copy(assignments=rack.assignments-l.id);for(i in lanes.indices)if(lanes[i].sidechain==l.id)lanes[i]=lanes[i].copy(sidechain=sibling.id);if(selected==l.id)selected=sibling.id;save()}
  else change(l.id){it.copy(file="",frames=0,start=0,trimIn=0,trimOut=0,clipGainDb=0f,envelope=ClipEnvelope())}
  status="Clipe removido; arquivo original preservado."
 }}
 private var recordAfterStop:Int?=null
 private var playbackAfterStop:Int?=null
 private var monitorAfterStop=false
 private var rewindAfterStop=false
 private var returnPoint by mutableStateOf<Int?>(null)
 private fun toggleReturnPoint(){if(busy||recording)return;returnPoint=TransportReturn.toggle(returnPoint,cursor);prefs.edit().putInt(projectKey("returnPoint"),returnPoint?:-1).apply()}
 private fun rewindTransport(){seekTo(TransportReturn.target(returnPoint))}
 private fun stopPlayer(){recordAfterStop=null;playbackAfterStop=null;monitorAfterStop=false;live?.stop()}
 private fun stopTransport(){trace("stop");if(busy)return;rewindAfterStop=true;if(live!=null)stopPlayer()else{cursor=TransportReturn.target(returnPoint);rewindAfterStop=false}}
 private fun pauseTransport(){trace("pause");if(playing){rewindAfterStop=false;if(monitor){monitorAfterStop=true;live?.stop()}else stopPlayer()}}
 private fun seekTo(ms:Int){if(recording||busy)return;val at=ms.coerceIn(0,(Wav.MAX_MS-1));trace("seek","from_ms" to cursor,"to_ms" to at);if(playing){live?.seek(at);cursor=at}else cursor=at}
 private fun startLive(micId:String?,listenOnly:Boolean=false,playWithMonitor:Boolean=false){
  if(!idle)return
  val at=cursor.coerceIn(0,(Wav.MAX_MS-1000))
  val clips=if(listenOnly&&!playWithMonitor)emptyList() else lanes.filter{it.frames>0&&it.id!=micId}.map{LiveSession.Clip(it.id,path(it),it.start,it.trimIn,it.trimOut,it.clipGainDb,it.envelope)}
  if(clips.isEmpty()&&micId==null){status="Nenhuma pista para reproduzir.";return}
  val filename=if(micId==null||listenOnly)"" else "take-"+UUID.randomUUID()+".wav"
  val file=if(filename.isEmpty())null else File(filesDir,filename)
  val activeProject=projectId
  refreshDevices()
  val routing=try{(if(micId!=null)sessionRoute(true,inputChoice)else null) to sessionRoute(false,outputChoice)}catch(e:Exception){status=e.message?:"Rota indisponível";return}
  val chosenBackend=preferredBackend(routing.first,routing.second,micId!=null)
  val sessionRouteKey=usbRouteKey()
  val sameProfile=routing.first?.let{AudioRoutes.key(it)}.orEmpty()==inputChoice&&routing.second?.let{AudioRoutes.key(it)}.orEmpty()==outputChoice&&chosenBackend==audioBackend
  // Keep saved calibration and manual settings intact; don't reuse a different route's offset.
  val offset=if(sameProfile||manualTimingOverride&&inputChoice.isEmpty()&&outputChoice.isEmpty()&&routing.first!=null&&chosenBackend==audioBackend)latencyMs else 0
  val fixedTiming=sameProfile&&hasCalibration()
  val source=if(chosenBackend==AudioBackend.OBOE&&captureMode==CaptureQuality.Mode.RAW&&!supportsRaw())CaptureQuality.Mode.VOICE else captureMode
  activeRouteIds=listOfNotNull(routing.first,routing.second).map{it.id}.toSet();routeInterrupted=false
  actualBackend=chosenBackend;actualIn=null;actualOut=null;actualBuffer=null;actualBits=null;actualCapture=null;captureStats=CaptureQuality.Stats()
  if(listenOnly)monitor=true
  monitorLane=micId.orEmpty()
  val initial=liveSnapshot()
  monitorOnly=listenOnly&&!playWithMonitor;recording=micId!=null&&!listenOnly;playing=micId==null||playWithMonitor;inputLevel=0f;outputLevel=0f;dropouts=0;peakFrame=PeakMeter.Frame()
  status=if(playWithMonitor)"Reprodução com retorno ao vivo" else if(listenOnly)"Teste de monitoramento · sem gravar" else if(recording)"Gravando take original · FX ao vivo" else "Reprodução em tempo real"
  val stableKey="usb-stable:"+JSONArray(listOf(routing.first?.let{AudioRoutes.key(it)}.orEmpty(),routing.second?.let{AudioRoutes.key(it)}.orEmpty(),chosenBackend.name,source.name,capture24.toString())).toString()
  val stable=AudioBufferConfig.adaptiveAllowed(autoStableBuffer,bufferFrames,(micId!=null||routing.second?.let{UsbAudioHardware.usb(it)}==true),offset,fixedTiming)
  val sessionBuffer=if(stable)AudioBufferConfig.nextStable(prefs.getInt(stableKey,256),0)else bufferFrames
  val logId=UUID.randomUUID().toString();diagnosticSession=logId;diagnosticLastTick=0;diagnosticCounters=AudioIncidentCounters()
  diagnostics.event("session_start","session" to logId,"backend" to chosenBackend.name,"input_type" to routing.first?.type,"output_type" to routing.second?.type,"buffer_requested" to sessionBuffer,"configured_buffer" to bufferFrames,"requested_backend" to audioBackend.name,"automatic_audio" to automaticAudio,"requested_source" to captureMode.name,"raw_advertised" to supportsRaw(),"source" to source.name,"wav_bits" to if(capture24)24 else 16,"recording" to (micId!=null&&!listenOnly),"monitor" to listenOnly,"position_ms" to at)
  val session=LiveSession(clips,at*48,micId,file,initial,routing.first,routing.second,sessionBuffer,source,supportsRaw(),backend=chosenBackend,capture24=capture24,clickBpm=if(metronome&&(!listenOnly||playWithMonitor))bpm else 0,clickExactBpm=exactBpm,clickMeter=projectMeter,clickOffset=firstBarOffset,monitorPlayback=playWithMonitor){result->
   runOnUiThread{
    val finalCursor=live?.positionMs?:cursor
    if(!listenOnly||playWithMonitor)cursor=libraryPreviewCursor?:TransportReturn.afterStop(returnPoint,rewindAfterStop,finalCursor)
    libraryPreviewCursor=null
    rewindAfterStop=false
    captureStats=result.quality;actualCapture=result.source;dropouts=result.xruns;livePitch=null
    val finishedBackend=live?.actualBackend?:chosenBackend
    val fallbackReason=live?.backendFallback
    val lost=live?.actualBuffer?.lostCaptureFrames?:0
    val interrupted=routeInterrupted
    val inputVerified=live?.inputRouteVerified==true
    diagnostics.event("session_end","session" to logId,"backend" to finishedBackend.name,"position_ms" to finalCursor,"frames" to result.frames,"actual_source" to result.source?.name,"actual_input_type" to live?.actualInputType,"actual_output_type" to live?.actualOutputType,"output_route_verified" to (live?.outputRouteVerified==true),"input_route_verified" to (live?.inputRouteVerified==true),"recording_configuration" to live?.recordingConfiguration,"accepted_dry_frames" to live?.acceptedDryFrames,"pcm_payload_verified" to live?.pcmPayloadVerified,"pcm_payload_sha256" to live?.pcmPayloadSha256,"output_precision" to live?.outputPrecision,"output_format_fallback" to live?.outputFormatFallback,"advertised_input_rates" to live?.advertisedInputRates,"advertised_output_rates" to live?.advertisedOutputRates,"capture_queue_peak_blocks" to live?.captureQueuePeak,"clock_drift_ppm_estimate" to live?.clockDriftPpm,"input_client_clock_hz_estimate" to live?.inputClockRateHz,"output_client_clock_hz_estimate" to live?.outputClockRateHz,"plugin_profile_kind_count_avg_ns_max_ns" to live?.pluginProfile,"thermal_status" to (if(android.os.Build.VERSION.SDK_INT>=29)getSystemService(android.os.PowerManager::class.java)?.currentThermalStatus else null),"output_peak" to live?.renderedQuality?.peak,"output_rms" to live?.renderedQuality?.rms,"output_samples" to live?.renderedQuality?.samples,"output_clipped" to live?.renderedQuality?.clipped,"worst_work_position_ms" to live?.worstWorkPositionMs,"xruns" to result.xruns,"input_xruns" to live?.actualBuffer?.inputXruns,"output_xruns" to live?.actualBuffer?.outputXruns,"output_starvation" to live?.actualBuffer?.outputStarvation,"input_buffer" to live?.actualBuffer?.input,"output_buffer" to live?.actualBuffer?.output,"wav_bits" to live?.actualBits,"input_samples" to result.quality.samples,"rms" to result.quality.rms,"dc" to result.quality.dc,"fifo_loss" to lost,"error_kind" to AudioDiagnosticPolicy.errorKind(result.error),"fallback_kind" to AudioDiagnosticPolicy.errorKind(fallbackReason),"disconnected" to interrupted,"p95_ms" to result.quality.p95Ms,"p99_ms" to result.quality.p99Ms,"max_ms" to result.quality.maxMs,"over_budget" to result.quality.overBudget,"blocks" to result.quality.blocks,"clipped" to result.quality.clipped,"peak" to result.quality.peak,"signals" to AudioDiagnosticPolicy.signals(result.xruns,lost,result.quality.overBudget,result.quality.blocks,result.quality.clipped).joinToString(","))
    if(result.error!=null||interrupted||fallbackReason!=null)diagnostics.incident("session_failure","session" to logId,"position_ms" to finalCursor,"error_kind" to AudioDiagnosticPolicy.errorKind(result.error),"fallback_kind" to AudioDiagnosticPolicy.errorKind(fallbackReason),"xruns" to result.xruns,"fifo_loss" to lost)
    diagnosticSession=""
    live?.let{finished->peakFrame=finished.peakFrame;actualIn=finished.actualInput;actualOut=finished.actualOutput;actualBuffer=finished.actualBuffer;actualBits=finished.actualBits}
    if(automaticAudio&&chosenBackend==AudioBackend.OBOE&&sessionRouteKey.isNotEmpty()&&sessionRouteKey==usbRouteKey()&&(fallbackReason!=null||result.error!=null&&!interrupted||AudioBackend.unstable(result.xruns,lost)))oboeBlockedRoute=sessionRouteKey
    activeRouteIds=emptySet();routeInterrupted=false;actualBackend=if(interrupted)null else finishedBackend
    if(interrupted){actualIn=null;actualOut=null;actualBuffer=null}
    backgroundPlaybackToken?.let{BackgroundPlaybackService.end(this,it)};backgroundPlaybackToken=null
    live=null;playing=false;recording=false;monitorOnly=false;monitorLane="";monitoring=false;inputLevel=0f;outputLevel=0f
    if(!listenOnly&&micId!=null&&result.frames>0&&projectId==activeProject&&file!=null){
     // The finalized dry writer file is immutable; retain its reference, never re-encode it.
     prefs.edit().putString(projectKey("diagnosticTake"),filename).putString(projectKey("diagnosticTakeSession"),logId).putString(projectKey("diagnosticTakeSource"),result.source?.name?:"UNKNOWN").putString(projectKey("diagnosticTakeInput"),actualIn?:"UNKNOWN").apply()
     diagnostics.event("diagnostic_take_retained","session" to logId,"source" to result.source?.name,"input_reported" to actualIn,"input_route_verified" to inputVerified,"frames" to result.frames,"partial" to (result.error!=null||interrupted))
    }
    if(!listenOnly&&micId!=null&&result.frames>0&&projectId==activeProject){val takeOffset=if(finishedBackend==chosenBackend)offset else 0;val calibrated=fixedTiming&&finishedBackend==chosenBackend;val placement=TakeTiming.placement(at*48,result.frames,takeOffset,if(autoTakeTiming&&!calibrated)result.timestampOffset else null);change(micId){it.copy(file=filename,frames=result.frames,start=placement.start,trimIn=placement.trimIn)};takeTimingNote=if(autoTakeTiming&&!calibrated&&takeOffset==0&&result.timestampOffset!=null)"Relógios Android: "+String.format(java.util.Locale.ROOT,"%+.1f ms",result.timestampOffset/48f) else if(calibrated)"Calibração do perfil: $takeOffset ms" else if(autoTakeTiming&&takeOffset==0)"Sincronização automática indisponível; take preservado sem correção." else "Compensação manual: $takeOffset ms"}
    val pending=recordAfterStop;val nextPlay=playbackAfterStop;val nextMonitor=monitorAfterStop;recordAfterStop=null;playbackAfterStop=null;monitorAfterStop=false
    if(listenOnly&&pending==null&&nextPlay==null&&!nextMonitor)monitor=false
    if(!closed)status=if(result.error!=null)"Áudio: "+result.error+(if(result.frames>0)" · take parcial salvo" else "")else if(listenOnly)"Monitoramento encerrado · nenhum take criado." else if(micId!=null)"Take salvo." else "Reprodução encerrada."
    if(!closed&&interrupted)status="Interface desconectada · "+(if(result.frames>0)"take parcial salvo · " else "")+"rota automática atualizada"
    else if(!closed&&fallbackReason!=null)status+=" · fallback Android Standard"
    else if(!closed&&oboeBlockedRoute==sessionRouteKey&&sessionRouteKey.isNotEmpty())status+=" · próxima sessão Android Standard (instabilidade Oboe)"
    if(stable&&projectId==activeProject&&finishedBackend==chosenBackend){val next=AudioBufferConfig.captureSafeNext(sessionBuffer,result.xruns,lost,result.quality.overBudget,result.quality.blocks,result.quality.maxMs,AudioBufferConfig.block(sessionBuffer));prefs.edit().putInt(stableKey,next).apply();if(next>sessionBuffer)status+=" · próximo buffer $next frames"}
    if(!closed&&projectId==activeProject)saveProgress()
    if(!closed&&activityVisible&&!interrupted&&result.error==null&&projectId==activeProject){if(pending!=null){cursor=pending;requestRecord()}else if(nextPlay!=null){cursor=nextPlay;preview()}else if(nextMonitor)startMonitor() else if(micId==null&&!listenOnly&&prefs.getBoolean(projectKey("diagnosticAudioOptIn"),false))saveAudioComparison(false)}
   }
  }
  session.livePitchEnabled=livePitchEnabled;live=session
  if(micId==null){
   backgroundPlaybackToken=logId
   val title=projects.firstOrNull{it.id==activeProject}?.name?:"Projeto"
   if(!BackgroundPlaybackService.begin(this,logId,title,session)){
    backgroundPlaybackToken=null;diagnostics.event("background_playback_unavailable","session" to logId);session.start();status="Reprodução ativa · segundo plano indisponível"
   }
  }else session.start()
 }
 private fun preview(){trace("play");if(busy||recording)return;if(monitorOnly){playbackAfterStop=cursor;live?.stop();return};if(!idle)return;if(monitor&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED){val id=selected.takeIf{v->lanes.any{it.id==v}};if(id!=null){startLive("monitor:"+id,true,true);return}};startLive(null)}
 private data class AudioImportResult(val frames:Int,val analysis:BeatIntelligence.Result?)
 private var pendingNewBeatTitle:String?=null
 private fun chooseNewBeat(name:String){
  if(!idle||name.isBlank())return
  pendingNewBeatTitle=name.trim().take(64)
  newBeatPicker.launch(arrayOf("audio/*","application/octet-stream"))
 }
 private val newBeatPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  val name=pendingNewBeatTitle;pendingNewBeatTitle=null
  if(uri!=null&&name!=null&&idle)importAudio(uri,newTitle=name,asBeat=true)
 }
 private val directBeatPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null&&idle&&lanes.size<32)importAudio(uri,asBeat=true)
 }
 private val importer=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  val lane=lanes.firstOrNull{it.id==target&&it.frames==0&&it.frozen==null}
  if(uri!=null&&idle&&lane!=null)importAudio(uri,lane=lane,asBeat=lane.isBeat)
 }
 private fun importAudio(uri:android.net.Uri,lane:Lane?=null,newTitle:String?=null,asBeat:Boolean=false){
  if(!idle||(lane==null&&newTitle==null&&lanes.size>=32))return
  trace("audio_import_start","beat" to asBeat,"new_project" to (newTitle!=null))
  val previous=projectId;val filename="audio-"+UUID.randomUUID()+".wav";val dest=File(filesDir,filename)
  val inputFile=File(cacheDir,filename+".import")
  busy=true;status=if(asBeat)"Importando beat…" else "Importando áudio…"
  thread{
   val outcome=runCatching{
    contentResolver.openInputStream(uri)?.use{input->inputFile.outputStream().use{out->val buf=ByteArray(65536);var total=0L;while(true){val n=input.read(buf);if(n<0)break;total+=n;require(total<=Wav.MAX_IMPORT_BYTES){"Arquivo muito grande"};if(total/1048576!=(total-n)/1048576)require(cacheDir.usableSpace>=Wav.STORAGE_RESERVE+n){"Espaço insuficiente"};out.write(buf,0,n)}}}?:error("Arquivo indisponível")
    try{Wav.info(inputFile);require(filesDir.usableSpace>=inputFile.length()+Wav.STORAGE_RESERVE){"Espaço insuficiente para copiar WAV"};inputFile.copyTo(dest,overwrite=false)}catch(_:Exception){dest.delete();AudioImport.decode(inputFile,dest)}
    val info=Wav.info(dest)
    val analysis=if(asBeat){
     runOnUiThread{if(!closed)status="Analisando BPM e tonalidade do beat…"}
     runCatching{BeatIntelligence.analyze(dest)}.getOrNull()
    }else null
    AudioImportResult(info.frames,analysis)
   }
   inputFile.delete()
   runOnUiThread{
    if(closed){dest.delete();return@runOnUiThread}
    busy=false
    val result=outcome.getOrNull()
    if(result==null||projectId!=previous||!idle||(lane!=null&&!lanes.contains(lane))||(lane==null&&newTitle==null&&lanes.size>=32)){
     trace("audio_import_failed","beat" to asBeat,"error_type" to outcome.exceptionOrNull()?.javaClass?.simpleName);dest.delete();status="Erro: "+(outcome.exceptionOrNull()?.message?:"Sessão alterada.");return@runOnUiThread
    }
    val imported=(lane?:Lane(UUID.randomUUID().toString(),"Beat",color=0xFF4FB0D8L,isBeat=asBeat)).copy(file=filename,frames=result.frames,start=0,trimIn=0,trimOut=0,clipGainDb=0f,envelope=ClipEnvelope())
    val analysis=result.analysis
    if(newTitle!=null){
     val id=UUID.randomUUID().toString();val key="project."+id+"."
     val entry=ProjectLibrary.Entry(id,newTitle,updated=System.currentTimeMillis(),durationMs=result.frames/48,audioCount=1)
     val resolved=BeatImportPolicy.resolve(120,120.0,"Não definida",analysis)
     // Project is visible only after audio conversion AND analysis have finished.
     val ok=prefs.edit().putString("projects",encodeProjects(projects.toList()+entry))
      .putString(key+"lanes",JSONArray().put(encodeLane(imported)).toString()).putString(key+"selected",imported.id)
      .putInt(key+"bpm",resolved.bpm).putString(key+"exactBpm",resolved.exactBpm.toString()).putString(key+"songKey",resolved.key).putString(key+"beatImportNote",resolved.note).commit()
     if(!ok){dest.delete();status="Erro: não foi possível salvar o novo projeto.";return@runOnUiThread}
     projects.add(entry);switchProject(id);beatAnalysis=analysis;importedConnect++
    }else{
     if(lane!=null){val index=lanes.indexOf(lane);lanes[index]=imported}else lanes.add(imported)
     selected=imported.id
     if(asBeat){
      val resolved=BeatImportPolicy.resolve(bpm,exactBpm,songKey,analysis)
      bpm=resolved.bpm;exactBpm=resolved.exactBpm;songKey=resolved.key;beatImportNote=resolved.note;beatAnalysis=analysis;saveProjectInfo()
     }
     save()
    }
    trace("audio_import_completed","beat" to asBeat,"frames" to result.frames,"lane" to DiagnosticTrail.identifier(imported.id),"bpm" to exactBpm)
    status=if(asBeat)beatImportNote else "Áudio importado."
    if(asBeat)android.widget.Toast.makeText(this@MainActivity,beatImportNote,android.widget.Toast.LENGTH_LONG).show()
   }
  }
 }
 private val stemsExporter=registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
  if(uri!=null&&idle){
   val tracks=lanes.filter{it.frames>0}.map{Wav.Track(path(it),1f,0f,it.start,trimIn=it.trimIn,trimOut=it.trimOut,id=it.name,clipGainDb=it.clipGainDb,envelope=it.envelope)}
   if(tracks.isNotEmpty()){
    val archive=File(cacheDir,"stems-"+UUID.randomUUID()+".zip");val temp=File(cacheDir,"stem-"+UUID.randomUUID()+".wav")
    busy=true;status="Exportando stems secos…"
    thread{try{StemExport.render(tracks,archive,temp);contentResolver.openOutputStream(uri,"w")!!.use{out->archive.inputStream().use{it.copyTo(out)}};runOnUiThread{if(!closed){busy=false;status="Stems exportados."}}}catch(e:Exception){runOnUiThread{if(!closed){busy=false;status="Erro: "+e.message}}}finally{archive.delete();temp.delete()}}
   }
  }
 }
 private val processedStemsExporter=registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
  if(uri!=null&&idle){
   val tracks=audio();val mastering=master();val routing=TuneInsert.rack(DelaySync.rack(rack,exactBpm),songKey)
   if(tracks.isNotEmpty()){
    val archive=File(cacheDir,"processed-stems-"+UUID.randomUUID()+".zip")
    busy=true;status="Renderizando stems processados…"
    thread{try{ProcessedStemExport.render(tracks,archive,cacheDir,mastering,routing);contentResolver.openOutputStream(uri,"w")!!.use{out->archive.inputStream().use{it.copyTo(out)}};runOnUiThread{if(!closed){busy=false;status="Stems processados exportados."}}}catch(e:Exception){runOnUiThread{if(!closed){busy=false;status="Erro: "+e.message}}}finally{archive.delete()}}
   }
  }
 }
 private fun diagnosticSources(selectedOnly:Boolean=false):List<DiagnosticAudioComparison.Source>{
  val active=audio().map{it.id}.toSet()
  val scope=lanes.firstOrNull{it.id==selected}?.trackId
  return lanes.filter{!it.isBeat&&it.frames>0&&(!selectedOnly||it.trackId==scope)}.mapNotNull{lane->
   val unfrozen=if(lane.file.startsWith("freeze-"))lane.frozen?:lane else lane
   val source=DiagnosticAudioComparison.resolveSource(filesDir,unfrozen.file,unfrozen.tuneSource)?:return@mapNotNull null
   source.copy(clipIds=listOf(lane.id),trackIds=listOf(lane.trackId),activeClipIds=if(lane.id in active)listOf(lane.id)else emptyList())
  }.groupBy{it.file.canonicalPath}.values.map{group->group.first().copy(clipIds=group.flatMap{it.clipIds}.distinct(),trackIds=group.flatMap{it.trackIds}.distinct(),activeClipIds=group.flatMap{it.activeClipIds}.distinct())}
 }
 private var comparisonSelectedOnly by mutableStateOf(false)
 private fun comparisonFile():File=File(File(filesDir,"diagnostic-audio"),"comparison-"+java.security.MessageDigest.getInstance("SHA-256").digest(projectId.toByteArray(Charsets.UTF_8)).joinToString(""){ "%02x".format(it.toInt() and 255) }+".zip")
 private var comparisonRevision by mutableIntStateOf(0)
 private fun saveAudioComparison(share:Boolean){
  if(!idle||diagnosticExporting)return
  val sources=diagnosticSources(comparisonSelectedOnly)
  val tracks=audio()
  if(sources.isEmpty()||tracks.isEmpty()){if(share)diagnosticMessage="Nenhuma fonte vocal disponível ou mix vazia.";return}
  if(sources.none{it.activeClipIds.isNotEmpty()}){if(share)diagnosticMessage="Ative pelo menos uma pista vocal selecionada na mix.";return}
  val routing=TuneInsert.rack(DelaySync.rack(rack,exactBpm),songKey);val mastering=master()
  val destination=comparisonFile()
  val last=prefs.getString(projectKey("diagnosticTake"),"")
  val meta=JSONObject().put("render_utc_ms",System.currentTimeMillis()).put("render_type","offline_current_graph").put("selected_only",comparisonSelectedOnly).put("latest_capture",if(sources.any{it.file.name==last})JSONObject().put("source_index",sources.indexOfFirst{it.file.name==last}+1).put("session",prefs.getString(projectKey("diagnosticTakeSession"),"")).put("source_reported",prefs.getString(projectKey("diagnosticTakeSource"),"UNKNOWN")).put("input_reported",prefs.getString(projectKey("diagnosticTakeInput"),"UNKNOWN")) else JSONObject.NULL)
  busy=true;diagnosticExporting=true;diagnosticMessage="Salvando comparação de áudio fora da reprodução…"
  thread{
   val result=runCatching{
    DiagnosticAudioComparison.render(sources,tracks,mastering,routing,meta,destination,cacheDir)
   }
   if(result.isFailure||!share){
    runOnUiThread{busy=false;diagnosticExporting=false;diagnosticMessage=if(result.isSuccess)"Comparação local salva: original + mix processada." else "Comparação não salva; original preservado: "+result.exceptionOrNull()?.message}
   }else{
    val report=DiagnosticDelivery.newFile(applicationContext)
    diagnostics.export({DiagnosticReport.privateOutput(report)},{report.inputStream()}){check->
     val packaged=runCatching{
      require(check.ok){"Falha ao verificar histórico"}
      val out=File(report.parentFile,"EFG-audio-comparison-"+UUID.randomUUID()+".zip")
      DiagnosticAudioComparison.withReport(destination,report,out);out
     }
     report.delete()
     runOnUiThread{busy=false;diagnosticExporting=false;diagnosticMessage=if(packaged.isSuccess)"ZIP com áudio e histórico pronto para compartilhar." else "Falha ao preparar ZIP; comparação local preservada."
      packaged.getOrNull()?.let{runCatching{startActivity(DiagnosticDelivery.shareIntent(this,it))}.onFailure{diagnosticMessage="ZIP salvo localmente, compartilhamento indisponível."}}
     }
    }
   }
  }
 }
 private fun deliverDiagnostic(share:Boolean){
  if(diagnosticExporting)return
  diagnosticExporting=true;diagnosticMessage="Preparando relatório interno…"
  var file:File?=null
  diagnostics.export({
   DiagnosticDelivery.newFile(applicationContext).let{target->file=target;DiagnosticReport.privateOutput(target)}
  },{file?.inputStream()}){result->
   val target=file
   if(!result.ok||target==null){target?.delete();runOnUiThread{diagnosticExporting=false;diagnosticMessage="Falha no relatório interno ("+result.error+"). Histórico preservado."};return@export}
   val saved=if(share)result else DiagnosticDelivery.saveDownloads(applicationContext,target,result)
   runOnUiThread{
    diagnosticExporting=false;diagnosticReportFile=target
    val info=result.bytes.toString()+" B · "+result.records+" registros"
    if(share){
     diagnosticMessage="Relatório interno verificado: "+info
     runCatching{startActivity(DiagnosticDelivery.shareIntent(this,target))}.onFailure{diagnosticMessage="Relatório verificado ("+info+"), mas não foi possível abrir o compartilhamento. Use Compartilhar último."}
    }else diagnosticMessage=if(saved.ok)"Salvo e verificado em Downloads/EFG Studio: "+info else "Downloads não confirmado ("+saved.error+"). Relatório interno preservado ("+info+"). Use Compartilhar último."
   }
  }
 }
 private val diagnosticExporter=registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
  if(uri!=null){
   diagnosticExporting=true;diagnosticMessage="Gerando e verificando relatório…"
   diagnostics.export({contentResolver.openOutputStream(uri,"wt")},{contentResolver.openInputStream(uri)}){result->runOnUiThread{
    diagnosticExporting=false
    diagnosticMessage=if(result.ok)"Relatório verificado: "+result.bytes+" B · "+result.records+" registros. "+(if(result.records==0)"Nenhum evento disponível; reproduza o problema e exporte novamente." else "Compartilhe o arquivo para análise.") else "Exportação não confirmada ("+result.error+"). Histórico preservado. Tente salvar em outra pasta."
   }}
  }else diagnosticMessage="Exportação cancelada."
 }
 private var recoveredTakes by mutableStateOf<List<TakeRecovery.Entry>>(emptyList())
 private var recoveryDialog by mutableStateOf(false)
 private var recoveryFile:File?=null
 private val recoveryExporter=registerForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")){uri->
  val source=recoveryFile;recoveryFile=null
  if(uri!=null&&source!=null&&idle){busy=true;thread{val result=runCatching{val temp=File(cacheDir,"recover-"+UUID.randomUUID()+".wav");contentResolver.openOutputStream(uri,"w")!!.use{TakeRecovery.export(filesDir,source,temp,it)}};runOnUiThread{if(!closed){busy=false;status=if(result.isSuccess)"Take recuperado exportado; original preservado." else "Erro de recuperação: "+result.exceptionOrNull()?.message}}}}
 }
 private var exportName by mutableStateOf("")
 private var exportFormat by mutableStateOf(RenderFormat.PCM16)
 private var exportDither by mutableStateOf(false)
 private val exporter=registerForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")){uri->
  if(uri!=null&&idle){val tracks=audio();val mastering=master();val routing=TuneInsert.rack(DelaySync.rack(rack,exactBpm),songKey);val format=exportFormat;val dither=exportDither&&format!=RenderFormat.FLOAT32;busy=true;status="Exportando…";thread{try{Wav.mix(tracks,mix,mastering,routing,format,dither);contentResolver.openOutputStream(uri,"w")!!.use{out->mix.inputStream().use{it.copyTo(out)}};runOnUiThread{if(!closed){busy=false;status="Mix exportado."}}}catch(e:Exception){runOnUiThread{if(!closed){busy=false;status="Erro: "+e.message}}}}}
 }
 private val perm=registerForActivityResult(ActivityResultContracts.RequestPermission()){if(it)prepareRecord()else status="Microfone não autorizado."}
 private val calibrationPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()){if(it&&idle)calibrationConfirm=true else calibrationMessage="Microfone não autorizado."}
 private fun requestCalibration(){if(!idle)return;refreshUsbHardware();if(fastTrackPresent()){calibrationMessage="Fast Track II: não possui entrada de linha dedicada. Loopback elétrico bloqueado por segurança.";return};if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){calibrationPermission.launch(Manifest.permission.RECORD_AUDIO);return};calibrationConfirm=true}
 private fun startCalibration(){
  refreshUsbHardware();if(fastTrackPresent()){calibrationMessage="Fast Track II: loopback elétrico bloqueado por segurança.";return}
  if(!idle)return
  val usb=setOf(AudioDeviceInfo.TYPE_USB_DEVICE,AudioDeviceInfo.TYPE_USB_HEADSET)
  val routes=try{val i=AudioRoutes.resolve(audioManager,true,inputChoice);val o=AudioRoutes.resolve(audioManager,false,outputChoice);require(i!=null&&o!=null&&i.type in usb&&o.type in usb){"Selecione explicitamente entrada e saída USB."};i to o}catch(e:Exception){calibrationMessage=e.message?:"Rota indisponível";return}
  val source=captureMode;val raw=supportsRaw();val buffer=bufferFrames;val key=calibrationKey();val runEpoch=epoch;val bits24=capture24
  calibrationResult=null;calibrationMessage="Preparando teste de loopback…";busy=true;calibrating=true
  val reference=File(cacheDir,"cal-reference-"+UUID.randomUUID()+".wav");val take=File(cacheDir,"cal-take-"+UUID.randomUUID()+".wav")
  try{LoopbackCalibration.writeReference(reference)}catch(e:Exception){reference.delete();take.delete();busy=false;calibrating=false;calibrationMessage="Falha ao preparar teste: "+e.message;return}
  val signal="calibration-signal";val mic="calibration-input"
  val state=LiveDsp.Snapshot(mapOf(signal to LiveDsp.Control(gain=1f),mic to LiveDsp.Control(gain=0f)),monitor=false)
  status="Calibração USB · 4 segundos de sinal baixo"
  val session=LiveSession(listOf(LiveSession.Clip(signal,reference,0,0,0)),0,mic,take,state,routes.first,routes.second,buffer,source,raw,LoopbackCalibration.FRAMES,backend=audioBackend,capture24=bits24){result->
   val outcome=runCatching{
    require(result.error==null){result.error?:"Erro de áudio"};require(result.frames==LoopbackCalibration.FRAMES){"Teste interrompido"};require(result.source==source){"Fonte mudou por fallback. Selecione a fonte aberta e repita."};require(result.xruns==0){"XRuns durante teste: "+result.xruns+". Aumente o buffer e repita."};require(result.quality.clipped==0L){"Entrada saturada"}
    LoopbackCalibration.measure(LoopbackCalibration.readMono(take))
   }
   reference.delete();take.delete()
   runOnUiThread{live=null;busy=false;calibrating=false;if(!closed&&epoch==runEpoch&&calibrationKey()==key){calibrationResult=outcome.getOrNull();calibrationMessage=outcome.exceptionOrNull()?.message?:"Medição concluída. Confira e aplique se desejar.";status=calibrationMessage}}
  }
  live=session;session.start()
 }
 private val monitorPermission=registerForActivityResult(ActivityResultContracts.RequestPermission()){if(it){if(playing)toggleMonitor()else if(idle)startMonitor()}else status="Microfone não autorizado."}
 private fun startMonitor(){
  if(!idle)return
  val id=selected.takeIf{v->lanes.any{it.id==v}}?:run{status="Selecione uma pista para monitorar.";return}
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){monitorPermission.launch(Manifest.permission.RECORD_AUDIO);return}
  startLive(id,true)
 }
 private fun toggleMonitor(){
  if(busy)return
  if(monitorOnly){stopPlayer();status="Encerrando monitoramento…";return}
  if(recording||playing&&monitorLane.isNotEmpty()){monitor=!monitor;live?.snapshot=liveSnapshot();return}
  if(playing){
   if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){monitorPermission.launch(Manifest.permission.RECORD_AUDIO);return}
   if(lanes.none{it.id==selected})return
   monitor=true;playbackAfterStop=cursor;live?.stop();return
  }
  if(idle)startMonitor()
 }
 private fun requestRecord(){
  trace("record_request")
  if((playing||monitorOnly)&&!busy){if(recordAfterStop==null){recordAfterStop=cursor;status="Preparando gravação…";live?.stop()};return}
  if(!idle)return
  if(lanes.none{it.id==selected}||lanes.firstOrNull{it.id==selected}?.frames!=0){if(lanes.size>=32){status="Limite de 32 pistas.";return};add("Voz "+(lanes.size+1))}
  target=selected
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)prepareRecord()else perm.launch(Manifest.permission.RECORD_AUDIO)
 }
 private fun prepareRecord(){startLive(target)}
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState);diagnostics.event("app_open");refreshDevices();audioManager.registerAudioDeviceCallback(deviceCallback,Handler(Looper.getMainLooper()));paletteIndex=prefs.getInt("theme",0).coerceIn(palettes.indices);motion=prefs.getString("motion","Suave")?:"Suave";knobHaptics=prefs.getBoolean("knobHaptics",true);loadProjects();load();refreshProjectSummary()
  updates=UpdateCenter(this){label->updateLabel=label}
  if(savedInstanceState==null)receiveConnect(intent)
  setContent {
   val p=palettes[paletteIndex]
   val brand=BrandThemes.all.getOrNull(paletteIndex-5)
   val scheme=if(brand!=null) darkColorScheme(
    primary=Color(brand.primary),onPrimary=Color(brand.onAccent),primaryContainer=Color(brand.container),onPrimaryContainer=Color(brand.text),
    secondary=Color(brand.light),onSecondary=Color(brand.onAccent),secondaryContainer=Color(brand.raised),onSecondaryContainer=Color(brand.text),
    tertiary=Color(brand.light),onTertiary=Color(brand.onAccent),tertiaryContainer=Color(brand.raised),onTertiaryContainer=Color(brand.text),
    background=Color(brand.bg),onBackground=Color(brand.text),surface=Color(brand.card),onSurface=Color(brand.text),
    surfaceVariant=Color(brand.raised),onSurfaceVariant=Color(brand.muted),surfaceTint=Color(brand.primary),
    surfaceContainer=Color(brand.card),surfaceContainerHigh=Color(brand.raised),surfaceContainerHighest=Color(brand.raised),
    surfaceContainerLow=Color(brand.bg),surfaceContainerLowest=Color(brand.deep),
    outline=Color(brand.line),outlineVariant=Color(brand.line),inverseSurface=Color(brand.text),inverseOnSurface=Color(brand.deep),inversePrimary=Color(brand.container))
    else if(paletteIndex==4) lightColorScheme(primary=Color(p.accent),onPrimary=Color(p.onAccent),background=Color(p.bg),surface=Color(p.card),onSurface=Color(p.fg),onBackground=Color(p.fg),outline=Color(p.line),onSurfaceVariant=Color(p.muted))
    else darkColorScheme(primary=Color(p.accent),onPrimary=Color(p.onAccent),background=Color(p.bg),surface=Color(p.card),onSurface=Color(p.fg),onBackground=Color(p.fg),outline=Color(p.line),onSurfaceVariant=Color(p.muted))
   val themed=if(brand!=null)scheme else scheme.copy(
    primaryContainer=Color(p.line),onPrimaryContainer=Color(p.fg),secondary=Color(p.accent),onSecondary=Color(p.onAccent),secondaryContainer=Color(p.line),onSecondaryContainer=Color(p.fg),
    tertiary=Color(p.accent),onTertiary=Color(p.onAccent),tertiaryContainer=Color(p.line),onTertiaryContainer=Color(p.fg),
    surfaceVariant=Color(p.card),surfaceTint=Color(p.accent),surfaceContainer=Color(p.card),surfaceContainerHigh=Color(p.card),surfaceContainerHighest=Color(p.card),surfaceContainerLow=Color(p.bg),surfaceContainerLowest=Color(p.bg),
    outlineVariant=Color(p.line),inverseSurface=Color(p.fg),inverseOnSurface=Color(p.bg),inversePrimary=Color(p.line))
   MaterialTheme(colorScheme=themed){ CompositionLocalProvider(LocalContentColor provides themed.onSurface,LocalKnobHaptics provides knobHaptics){ Studio() } }
  }
 }

 @Composable private fun WaveMark(modifier:Modifier=Modifier,level:PeakMeter.Reading?=null){
  val color=MaterialTheme.colorScheme.primary
  Canvas(modifier){ listOf(.26f,.62f,1f,.62f,.26f).forEachIndexed{i,v->
   val x=size.width*(i+1)/6f;val h=size.height*.85f*v*(if(level==null)1f else (.15f+.85f*PeakMeter.fraction(if(i%2==0)level.left else level.right)))
   drawLine(color,Offset(x,(size.height-h)/2),Offset(x,(size.height+h)/2),strokeWidth=size.width/13f,cap=StrokeCap.Round)
  } }
 }
 @Composable private fun Brand(){
  Row(verticalAlignment=Alignment.CenterVertically){
   WaveMark(Modifier.size(28.dp),if(playing||recording||monitorOnly)peakFrame.master else null)
   Spacer(Modifier.width(6.dp))
   Text("EFG",color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold,fontSize=20.sp)
   Text(" Studio",fontWeight=FontWeight.Bold,fontSize=20.sp)
  }
 }

 private fun duration()=maxOf(30000,(lanes.maxOfOrNull{it.start+length(it)}?:0)/48+5000,cursor+1000).coerceAtMost(Wav.MAX_MS)
 private fun clock(ms:Int)=String.format(java.util.Locale.ROOT,"%02d:%02d",ms/60000,ms/1000%60)
 @Composable private fun Studio(){
  val configuration=LocalConfiguration.current
  val landscape=configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
  val wide=StudioLayoutPolicy.wideChrome(configuration.screenWidthDp,landscape)
  val inlineMixer=StudioLayoutPolicy.inlineMixer(configuration.screenHeightDp,landscape)
  var page by remember{mutableStateOf("Projetos")}
  LaunchedEffect(projectId,returnTransfer){if(returnTransfer.isNotEmpty())while(!returnConfirmed){
   if(getSharedPreferences("connectReceipts",MODE_PRIVATE).getBoolean(returnTransfer,false)){
    val raw=connectWorking
    if(raw!=null&&returnRevision.isNotEmpty()){val next=JSONObject(raw).put("parentRevisionId",JSONObject(raw).getString("revisionId")).put("revisionId",returnRevision).toString()
     if(prefs.edit().putString(projectKey("connectWorking"),next).remove(projectKey("returnTransfer")).remove(projectKey("returnRevision")).commit()){connectWorking=next;returnConfirmed=true}
    }
   }
   if(!returnConfirmed)delay(1000)
  }}
  LaunchedEffect(importedConnect){if(importedConnect>0)page="Estúdio"}
  var organizeEntry by remember{mutableStateOf<ProjectLibrary.Entry?>(null)}
  LaunchedEffect(Unit){
   val pending=projects.filter{it.audioCount<0&&it.id!=projectId}.map{it.id}
   for(id in pending){
    val result=withContext(Dispatchers.IO){runCatching{storedSummary(id)}.getOrNull()}
    val i=projects.indexOfFirst{it.id==id};if(i>=0&&projects[i].audioCount<0&&result!=null){projects[i]=projects[i].copy(audioCount=result.first,durationMs=result.second);saveProjects()}
   }
  }
  val waveforms=remember(projectId){mutableStateMapOf<String,Waveform.Envelope>()}
  val waveFiles=lanes.filter{it.frames>0&&it.file.isNotBlank()}.map{it.file}.distinct()
  LaunchedEffect(projectId,waveFiles){
   waveforms.keys.toList().filter{it !in waveFiles}.forEach{waveforms.remove(it)}
   for(name in waveFiles){
    if(waveforms.containsKey(name))continue
    val envelope=withContext(Dispatchers.IO){try{Waveform.read(File(filesDir,name))}catch(_:IOException){null}catch(_:IllegalArgumentException){null}}
    if(envelope!=null)waveforms[name]=envelope
   }
  }

  var mixOpen by remember{mutableStateOf(false)}
  var rackDock by remember(projectId){mutableStateOf(false)}
  var studioSlotsVisible by remember(projectId){mutableStateOf(false)}
  LaunchedEffect(rackDock){if(!rackDock)studioSlotsVisible=false}
  LaunchedEffect(inlineMixer){if(!inlineMixer&&rackDock){rackDock=false;if(page=="Estúdio")page="Mix"}}
  val laneHeight by animateDpAsState(if(mixOpen)158.dp else 76.dp,tween(if(motion=="Suave")220 else 0),label="mixHeight")
  var zoom by remember{mutableFloatStateOf(1f)}
  LaunchedEffect(importedConnect){if(importedConnect>0)zoom=1f}
  var clipSelected by remember(projectId){mutableStateOf("")}
  var removeClipId by remember{mutableStateOf("")}
  var projectDialog by remember{mutableStateOf(false)}
  var saveDialog by remember{mutableStateOf(false)}
  var saveName by remember{mutableStateOf("")}
  var historyProject by remember{mutableStateOf("")}
  var showChannelWave by remember(projectId){mutableStateOf(false)}
  var clipControl by remember{mutableStateOf("")}
  var fadeLane by remember{mutableStateOf("")}
  var noiseLane by remember{mutableStateOf("")}
  var noiseStrength by remember{mutableFloatStateOf(.65f)}
  var fadeInMs by remember{mutableFloatStateOf(0f)}
  var fadeOutMs by remember{mutableFloatStateOf(0f)}
  var controlLane by remember{mutableStateOf("")}
  var editValue by remember{mutableFloatStateOf(0f)}
  var projectTitle by remember{mutableStateOf("")}
  var tempoDialog by remember{mutableStateOf(false)};var tempoText by remember{mutableStateOf("")};var keyDialog by remember{mutableStateOf(false)};var removeTrackId by remember{mutableStateOf("")}
  var menu by remember{mutableStateOf(false)}
  var addDialog by remember{mutableStateOf(false)}
  var trackGroup by remember{mutableStateOf<String?>(null)}
  var fx by remember{mutableStateOf("")}
  var rackSelected by remember(projectId){mutableIntStateOf(0)}
  var automationChannel by remember(projectId){mutableStateOf<Int?>(null)}
  var rackMeters by remember{mutableStateOf<List<MixRack.Meter>>(emptyList())}
  LaunchedEffect(page,rackDock,playing,recording,monitorOnly){rackMeters=emptyList();if(page=="Mix"||(page=="Estúdio"&&rackDock))while(playing||recording||monitorOnly){rackMeters=live?.rackMeters.orEmpty();delay(80)}}
  var fxFrom by remember{mutableStateOf("Estúdio")}
  var tuneFrom by remember{mutableStateOf("Estúdio")}
  var addFx by remember{mutableStateOf(false)}
  var meterSlot by remember(projectId){mutableStateOf("")}
  var floatingSlot by remember(projectId){mutableStateOf<Pair<String,String>?>(null)}
  fun openFloating(owner:String,sid:String){fx=owner;meterSlot=sid;floatingSlot=owner to sid}
  fun closeFloating(){floatingSlot=null;meterSlot="";if(page!="FX")fx=""}
  var fxCategory by remember{mutableStateOf("")}
  var slotsDock by remember(projectId){mutableStateOf(false)}
  var chainPresetChannel by remember(projectId){mutableStateOf<Int?>(null)}
  var presetTarget by remember{mutableStateOf<Pair<String,Inserts.Slot>?>(null)}
  var presetName by remember{mutableStateOf("")}
  var spectrum by remember{mutableStateOf<FloatArray?>(null)}
  var inputSpectrum by remember{mutableStateOf<FloatArray?>(null)}
  var preLevel by remember{mutableStateOf<SignalMeter.Level?>(null)}
  var postLevel by remember{mutableStateOf<SignalMeter.Level?>(null)}
  var reductions by remember{mutableStateOf<Map<String,Float>>(emptyMap())}
  var tuneReading by remember{mutableStateOf<TuneInsert.Reading?>(null)}
  var tuneOutput by remember{mutableStateOf<TuneOutputMeter.Reading?>(null)}
  var rename by remember{mutableStateOf("")}
  var title by remember{mutableStateOf("")}
  LaunchedEffect(page,fx,meterSlot,rackSelected,selected){diagnosticPage=page;trace("view_context","fx_owner" to DiagnosticTrail.identifier(fx),"slot" to DiagnosticTrail.identifier(meterSlot),"channel" to rackSelected)}
  var intro by remember{mutableStateOf(motion=="Suave")}
  var reveal by remember{mutableStateOf(false)}
  val progress by animateFloatAsState(if(reveal)1f else 0f,tween(1400),label="intro")
  LaunchedEffect(Unit){if(intro){delay(200);reveal=true;delay(2400);intro=false}}
  LaunchedEffect(playing,recording,monitorOnly){while(playing||recording||monitorOnly){live?.let{if(!monitorOnly)cursor=it.positionMs;inputLevel=it.inputPeak;outputLevel=it.outputPeak;peakFrame=it.peakFrame;monitoring=it.monitorActive;dropouts=it.underruns;actualIn=it.actualInput;actualOut=it.actualOutput;actualBackend=it.actualBackend;actualBuffer=it.actualBuffer;actualCapture=it.actualCapture;actualBits=it.actualBits;captureStats=it.quality;livePitch=if(livePitchEnabled)it.livePitch else null
    val now=SystemClock.elapsedRealtime();val q=it.quality;val b=it.actualBuffer;val changes=diagnosticCounters.observe(it.underruns,b?.lostCaptureFrames?:0,q.overBudget,q.blocks,q.clipped,now,q.maxMs,b?.block?:256,b?.rate?:48000);if(changes.isNotEmpty())diagnostics.incident("audio_incident","session" to diagnosticSession,"position_ms" to it.positionMs,"backend" to it.actualBackend.name,"signals" to changes.joinToString(","),"xruns" to it.underruns,"fifo_loss" to b?.lostCaptureFrames,"input_queue" to b?.captureQueued,"output_queue" to b?.queued,"max_ms" to q.maxMs,"over_budget" to q.overBudget,"clipped" to q.clipped);if(now-diagnosticLastTick>=2000L||changes.isNotEmpty()){diagnosticLastTick=now;if(android.os.Build.VERSION.SDK_INT>=29)it.thermalStatus=getSystemService(android.os.PowerManager::class.java)?.currentThermalStatus?:0;diagnostics.event("audio_snapshot","session" to diagnosticSession,"position_ms" to it.positionMs,"backend" to it.actualBackend.name,"source" to it.actualCapture?.name,"wav_bits" to it.actualBits,"xruns" to it.underruns,"input_xruns" to b?.inputXruns,"output_xruns" to b?.outputXruns,"output_starvation" to b?.outputStarvation,"fifo_loss" to b?.lostCaptureFrames,"input_queue" to b?.captureQueued,"output_queue" to b?.queued,"input_buffer" to b?.input,"output_buffer" to b?.output,"block" to b?.block,"sample_rate" to b?.rate,"p95_ms" to q.p95Ms,"p99_ms" to q.p99Ms,"max_ms" to q.maxMs,"over_budget" to q.overBudget,"blocks" to q.blocks,"clipped" to q.clipped,"peak" to q.peak,"rms" to q.rms,"dc" to q.dc,"input_samples" to q.samples,"actual_input_type" to it.actualInputType,"actual_output_type" to it.actualOutputType,"output_route_verified" to it.outputRouteVerified,"input_route_verified" to it.inputRouteVerified,"recording_configuration" to it.recordingConfiguration,"output_precision" to it.outputPrecision,"output_format_fallback" to it.outputFormatFallback,"advertised_input_rates" to it.advertisedInputRates,"advertised_output_rates" to it.advertisedOutputRates,"capture_queue_peak_blocks" to it.captureQueuePeak,"clock_drift_ppm_estimate" to it.clockDriftPpm,"input_client_clock_hz_estimate" to it.inputClockRateHz,"output_client_clock_hz_estimate" to it.outputClockRateHz,"plugin_profile_kind_count_avg_ns_max_ns" to it.pluginProfile,"thermal_status" to (if(android.os.Build.VERSION.SDK_INT>=29)getSystemService(android.os.PowerManager::class.java)?.currentThermalStatus else null),"output_peak" to it.renderedQuality.peak,"output_rms" to it.renderedQuality.rms,"output_clipped" to it.renderedQuality.clipped,"output_samples" to it.renderedQuality.samples,"worst_work_position_ms" to it.worstWorkPositionMs,"pcm_cache_fills" to it.cacheStats.fills,"pcm_disk_bytes" to it.cacheStats.diskBytes,"pcm_requested_bytes" to it.cacheStats.requestedBytes,"pcm_read_ns" to it.cacheStats.readNs,"pcm_max_read_ns" to it.cacheStats.maxReadNs,"pcm_prefetch_hits" to it.cacheStats.prefetchHits,"pcm_sync_fills" to it.cacheStats.synchronousFills,"signals" to AudioDiagnosticPolicy.signals(it.underruns,b?.lostCaptureFrames?:0,q.overBudget,q.blocks,q.clipped).joinToString(","))}
   };delay(60)}}
  LaunchedEffect(page,fx,meterSlot,floatingSlot,playing,recording,monitorOnly){
   spectrum=null;inputSpectrum=null;preLevel=null;postLevel=null;reductions=emptyMap();tuneReading=null;tuneOutput=null
   val session=live
   if((page=="FX"||floatingSlot!=null)&&(playing||recording||monitorOnly)&&session!=null){
    session.analysisSlot=meterSlot;session.analysisLane=fx
    var previous:LiveSession.AnalysisFrame?=null
    try{while(true){val frame=session.analysisFrame;if(frame!=null&&frame.lane==fx&&frame.slot==meterSlot&&frame!==previous){previous=frame;reductions=frame.reduction;tuneReading=frame.tuneReading;val selectedKind=MixRack.index(fx)?.let{rack.channel(it).inserts}?.firstOrNull{it.id==meterSlot}?.kind?:lanes.firstOrNull{it.id==fx}?.let{slots(it).firstOrNull{item->item.id==meterSlot}?.kind};val isOpto=selectedKind==Inserts.Kind.OPTO||selectedKind?.let{Inserts.analogCompressor(it)}==true||selectedKind in setOf(Inserts.Kind.GATE,Inserts.Kind.LIMITER,Inserts.Kind.TUNE,Inserts.Kind.DELAY,Inserts.Kind.REVERB,Inserts.Kind.CHORUS,Inserts.Kind.WIDTH,Inserts.Kind.DRIVE,Inserts.Kind.SATURATOR);val measured=withContext(Dispatchers.Default){Triple((if(isOpto)null else SignalMeter.spectrum(frame.preL.copyOf(FxAnalysis.N),frame.preR.copyOf(FxAnalysis.N))) to (if(isOpto)null else SignalMeter.spectrum(frame.postL.copyOf(FxAnalysis.N),frame.postR.copyOf(FxAnalysis.N))),SignalMeter.measure(frame.preL,frame.preR) to SignalMeter.measure(frame.postL,frame.postR),if(selectedKind==Inserts.Kind.TUNE)TuneOutputMeter.measure(frame.postL,frame.postR)else null)};inputSpectrum=measured.first.first;spectrum=measured.first.second;preLevel=measured.second.first;postLevel=measured.second.second;tuneOutput=measured.third};delay(80)}}
    finally{session.analysisLane="";session.analysisSlot=""}
   }
  }
  var dismissedStatus by remember(status){mutableStateOf(false)}
  val active=lanes.firstOrNull{it.id==selected}
  val theme=MaterialTheme.colorScheme
  SideEffect{if(::updates.isInitialized)updates.setPalette(theme.background.toArgb(),theme.surface.toArgb(),theme.primary.toArgb(),theme.onSurface.toArgb())}
  fun leaveStudio(){if(idle){saveProgress();page="Projetos";mixOpen=false;rackDock=false;clipSelected=""}else status="Erro: finalize a gravação ou reprodução antes de sair."}
  fun openTune(){if(page!="Análise Vocal"){tuneFrom=if(page=="Projetos")"Estúdio" else page;page="Análise Vocal"}}
  BackHandler(enabled=page!="Projetos"){when(page){"FX"->page=fxFrom;"Análise Vocal"->page=tuneFrom;else->leaveStudio()}}
  @Composable fun SelectedBusWave(){
   val linked=lanes.filter{it.frames>0&&rack.assigned(it.id)==rackSelected}.map{l->ChannelClipView(l.name,l.start,l.trimIn,l.trimOut,length(l),waveforms[l.file],Color(laneColor(l)))}
   ChannelTimelinePreview(rack.channel(rackSelected).name,linked,cursor,!busy&&!recording,{seekTo(it)})
  }
  val pages=listOf("Estúdio","Mix","Letra","Projeto")
  val menuGroups=listOf("Sessão" to listOf("Estúdio","Mix","Letra","Projeto","Projetos"),"Produção" to listOf("Master","Análise Vocal","Arranjo"),"Aplicativo" to listOf("Importar EFG Connect","Personalizar","Atualizações"))
  @Composable fun PageTabs(modifier:Modifier){
   Row(modifier.fillMaxWidth().padding(vertical=if(wide)0.dp else 4.dp).background(MaterialTheme.colorScheme.surface,RoundedCornerShape(8.dp)),horizontalArrangement=Arrangement.spacedBy(3.dp)){pages.forEach{p->
    val activePage=page==p
    TextButton(onClick={page=p},contentPadding=PaddingValues(horizontal=if(wide)3.dp else 8.dp,vertical=4.dp),modifier=Modifier.weight(1f).background(if(activePage)theme.primaryContainer else Color.Transparent,RoundedCornerShape(7.dp)).then(if(activePage)Modifier.border(1.dp,theme.primary,RoundedCornerShape(7.dp))else Modifier)){
     Text(p,fontSize=if(wide)11.sp else 13.sp,maxLines=1,color=if(activePage)theme.onPrimaryContainer else theme.onSurfaceVariant,fontWeight=if(activePage)FontWeight.Bold else FontWeight.Normal)
    }
   }}
  }
  fun openMix(){if(page=="Mix"){page="Estúdio";rackDock=false;return};if(page=="Estúdio"&&inlineMixer){rackDock=!rackDock;if(rackDock){mixOpen=false;rackSelected=active?.let{rack.assigned(it.id)}?:0}}else{mixOpen=false;rackDock=false;rackSelected=active?.let{rack.assigned(it.id)}?:0;page="Mix"}}
  @Composable fun PluginControls(lane:Lane,s:Inserts.Slot,analyzing:Boolean,floating:Boolean){
          val pre=if(analyzing)inputSpectrum else null;val post=if(analyzing)spectrum else null
          if(!floating)FxKnob("Mix do slot",s.blend*100f,0f..100f,"%",canMix&&s.enabled){v->editSlot(lane.id,s.id){Inserts.intensity(it,v/100f)}}
          if(!floating)Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={presetTarget=lane.id to s;presetName=""},enabled=canMix){Text("Presets")};TextButton(onClick={meterSlot=s.id}){Text(if(analyzing)"✓ Analisando este FX" else "Analisar este FX")};HelpDot(s.kind.label,"Efeito individual da pista. Use bypass para comparar e Analisar para medir o sinal antes e depois deste plugin.")}
          if(s.kind in listOf(Inserts.Kind.FILTER,Inserts.Kind.EQ,Inserts.Kind.PARAMETRIC,Inserts.Kind.DRIVE))FxGraph(s,post,canMix&&s.enabled){f,g->editSlot(lane.id,s.id){it.copy(a=f,b=g)}}
          if(s.kind in listOf(Inserts.Kind.DEESSER,Inserts.Kind.DYNAMIC_EQ))FrequencyDynamicsPanel(s,pre,post,if(analyzing)reductions[s.id]else null)
          if(s.kind in listOf(Inserts.Kind.REVERB,Inserts.Kind.DELAY,Inserts.Kind.CHORUS,Inserts.Kind.LIMITER,Inserts.Kind.SATURATOR,Inserts.Kind.WIDTH))PluginSignalCard(s,if(analyzing)preLevel else null,if(analyzing)postLevel else null)
          if(s.model in PluginVariants.names){VariantPanel(s,if(analyzing)postLevel else null,canMix&&s.enabled){f->editSlot(lane.id,s.id,f)};return}
          when(s.kind){
           Inserts.Kind.MULTI_EQ->MultiEqPanel(s,pre,post,canMix&&s.enabled,bandReduction=reductions,output=if(analyzing)postLevel else null){v->editSlot(lane.id,s.id){it.copy(bands=v.take(MultiEq.MAX_BANDS))}}
           Inserts.Kind.FILTER->FxSlider("Corte",s.a,20f..500f,"Hz",s.enabled){v->editSlot(lane.id,s.id){it.copy(a=v)}}
           Inserts.Kind.EQ->{FxSlider("Graves",s.a,-12f..12f,"dB",s.enabled){v->editSlot(lane.id,s.id){it.copy(a=v)}};FxSlider("Médios",s.b,-12f..12f,"dB",s.enabled){v->editSlot(lane.id,s.id){it.copy(b=v)}};FxSlider("Agudos",s.c,-12f..12f,"dB",s.enabled){v->editSlot(lane.id,s.id){it.copy(c=v)}}}
           Inserts.Kind.PARAMETRIC->{FxSlider("Frequência",s.a,20f..20000f,"Hz",s.enabled){v->editSlot(lane.id,s.id){it.copy(a=v)}};FxSlider("Ganho",s.b,-18f..18f,"dB",s.enabled){v->editSlot(lane.id,s.id){it.copy(b=v)}};FxSlider("Q",s.c,.1f..12f,"",s.enabled){v->editSlot(lane.id,s.id){it.copy(c=v)}}}
           Inserts.Kind.OPTO->OptoPanel(s,if(analyzing)reductions[s.id]else null,canMix&&s.enabled){f->editSlot(lane.id,s.id,f)}
           Inserts.Kind.FET,Inserts.Kind.VCA,Inserts.Kind.VARIMU->AnalogCompressorPanel(s,if(analyzing)reductions[s.id]else null,canMix&&s.enabled){f->editSlot(lane.id,s.id,f)}
           Inserts.Kind.COMP->DigitalCompressorPanel(s,pre,post,if(analyzing)reductions[s.id]else null,if(analyzing)preLevel else null,if(analyzing)postLevel else null,canMix&&s.enabled){f->editSlot(lane.id,s.id,f)}
           Inserts.Kind.MULTIBAND->MultibandProPanel(s,pre,post,reductions,canMix&&s.enabled){f->editSlot(lane.id,s.id,f)}
           Inserts.Kind.TUNE->{
            TuneInsertPanel(s,songKey,canMix,if(analyzing)tuneReading else null,analyzing,monitorDry&&(recording||monitorOnly||playing&&monitorLane.isNotEmpty()),output=if(analyzing)tuneOutput else null){f->editSlot(lane.id,s.id,f)}
            OutlinedButton(onClick={openTuneGraph(lane.id,s)},enabled=idle&&graphLane(lane.id)!=null,modifier=Modifier.fillMaxWidth()){Text("EFG Tune Graph · editar notas")}
            if(graphLane(lane.id)==null)Text("Selecione um clipe vocal mono ligado a este canal.",fontSize=11.sp)
           }
           Inserts.Kind.GATE->NoiseGatePanel(s,canMix,if(analyzing)reductions[s.id] else null,if(analyzing)preLevel else null,if(analyzing)postLevel else null){f->editSlot(lane.id,s.id,f)}
           Inserts.Kind.DYNAMIC_EQ,Inserts.Kind.REVERB,Inserts.Kind.DELAY,Inserts.Kind.CHORUS,Inserts.Kind.DEESSER,Inserts.Kind.SATURATOR,Inserts.Kind.LIMITER,Inserts.Kind.WIDTH->SuitePanel(s,canMix,if(analyzing)reductions[s.id] else null,exactBpm){f->editSlot(lane.id,s.id,f)}
           Inserts.Kind.DRIVE->FxSlider("Drive",s.a,0f..1f,"",s.enabled){v->editSlot(lane.id,s.id){it.copy(a=v)}}
          }
  }
  Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background,contentColor=MaterialTheme.colorScheme.onBackground){
   Box(Modifier.fillMaxSize()){
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=10.dp)){
     Row(Modifier.height(if(wide)48.dp else 50.dp),verticalAlignment=Alignment.CenterVertically){
      Box{TextButton(onClick={menu=true}){Text("☰",fontSize=20.sp)};DropdownMenu(menu,{menu=false}){menuGroups.forEachIndexed{i,(group,entries)->
       if(i>0)HorizontalDivider()
       Text(group,modifier=Modifier.padding(horizontal=14.dp,vertical=6.dp),fontSize=11.sp,color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
       entries.forEach{p->DropdownMenuItem(text={Text(if(p=="Projetos")"Biblioteca de projetos" else if(p=="Master")"Masterização" else if(p=="Análise Vocal")"Analisador de tom" else p)},onClick={menu=false;if(p=="Importar EFG Connect"){if(idle)connectPicker.launch(arrayOf(EfgConnect.MIME,"application/zip","application/octet-stream"))}else if(p=="Atualizações"){if(idle)updates.show()else status="Finalize a sessão de áudio antes de atualizar."}else if(p=="Projetos")leaveStudio() else if(p=="Análise Vocal"){if(page!="Projetos"||idle)openTune()} else if(page!="Projetos"||idle)page=p})}
      }}}
      if(page!="Projetos")StudioIconButton("back","Salvar e voltar à biblioteca",idle){leaveStudio()}
      Brand();if(wide&&page!="Projetos"){Spacer(Modifier.width(6.dp));PageTabs(Modifier.weight(1f));Spacer(Modifier.width(6.dp))}else Spacer(Modifier.weight(1f))
      if(page!="Projetos")StudioIconButton("cloud","Salvar / exportar",idle){saveName=projects.firstOrNull{it.id==projectId}?.name?:"Projeto";saveDialog=true}
      StudioIconButton("download",updateLabel,idle){updates.show()}
      if(page!="Projetos")StudioIconButton("settings","Configurações"){page="Projeto"}
     }
     if(page!="Projetos"&&!wide)PageTabs(Modifier.fillMaxWidth())
     HorizontalDivider()
     when(page){
      "Estúdio"->{
       val visible=(min(duration(),30000)/zoom).toInt().coerceAtLeast(1000)
       var viewport by remember(projectId){mutableIntStateOf(TimelineMath.followWindow(0,cursor,visible))}
       var followPlayhead by remember(projectId){mutableStateOf(true)}
       val navigationDuration=duration()
       LaunchedEffect(cursor,visible,navigationDuration,followPlayhead){viewport=TimelineMath.viewportForCursor(viewport,cursor,visible,navigationDuration,followPlayhead)}
       fun browse(to:Int){followPlayhead=false;viewport=to}
       fun seekTimeline(to:Int){clipSelected="";followPlayhead=true;seekTo(to)}
       val window=viewport;val anchor=TimelineMath.playheadFraction(cursor,window,visible)
       val gestureWindow by rememberUpdatedState(window);val gestureVisible by rememberUpdatedState(visible);val gestureDuration by rememberUpdatedState(navigationDuration)
       val gestureCursor by rememberUpdatedState(cursor);val gestureSelection by rememberUpdatedState(clipSelected)
       val seekEnabled=!busy&&!recording
       StudioMetaBar(TimelineMath.clock(cursor),bpm,songKey,zoom,projects.firstOrNull{it.id==projectId}?.name?:"Sessão local",{tempoText=exactBpm.toString();tempoDialog=true},{factor->zoom=TimelineMath.pinchZoom(zoom,factor)},idle&&undoHistory.isNotEmpty(),idle&&redoHistory.isNotEmpty(),{editHistory(false);clipSelected=""},{editHistory(true);clipSelected=""},rhythmEnabled=idle,metronome=metronome,snapMode=snapMode,musicalRuler=musicalRuler,onMetronome={if(idle){metronome=!metronome;saveProjectInfo()}},onSnap={mode->if(idle){snapMode=mode;saveProjectInfo()}},onRuler={if(idle){musicalRuler=!musicalRuler;saveProjectInfo()}},meter=projectMeter,wide=wide,onKey={keyDialog=true},onIncident=if(playing||recording||monitorOnly)({diagnosticMark()})else null,returnPoint=returnPoint,returnEnabled=seekEnabled,onReturnToggle={toggleReturnPoint()})
       val headerWidth=StudioLayoutPolicy.trackPanelWidth(rackDock).dp
       val panelWidth=headerWidth+StudioLayoutPolicy.METER_WIDTH.dp
       val metersLive=playing||recording||monitorOnly
       val playlistLeft=MaterialTheme.colorScheme.background
       Box(Modifier.weight(1f).fillMaxWidth().background(playlistLeft).drawBehind{
        val x=TimelineMath.surfaceAnchorX(size.width,panelWidth.toPx(),0f)
        drawRect(StudioTimelineInk.background,topLeft=Offset(x,0f),size=androidx.compose.ui.geometry.Size((size.width-x).coerceAtLeast(0f),size.height))
       }.clipToBounds().timelinePinch(seekEnabled,panelWidth){factor->zoom=TimelineMath.pinchZoom(zoom,factor)}){
        Column(Modifier.fillMaxSize()){
         if(markers.isNotEmpty())Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
          SongArrangement.ordered(markers).forEach{mark->FilterChip(selected=kotlin.math.abs(cursor-mark.ms)<100,onClick={seekTo(mark.ms)},enabled=seekEnabled,label={Text(mark.name,fontSize=10.sp)})}
         }
         Row(Modifier.fillMaxWidth().height(44.dp),verticalAlignment=Alignment.CenterVertically){
           Row(Modifier.width(panelWidth),verticalAlignment=Alignment.CenterVertically){StudioAddTrack(idle&&lanes.size<32,buttonSize=44.dp){trackGroup=null;addDialog=true};Text(if(!followPlayhead)"Seguir ▶" else if(musicalRuler)"Compasso · "+projectMeter+"/4" else "Tempo",modifier=Modifier.weight(1f).clickable{followPlayhead=true;viewport=TimelineMath.viewportForCursor(viewport,cursor,visible,navigationDuration,true)},maxLines=1,fontSize=10.sp,color=if(followPlayhead)MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.primary)}
          TimelineRuler(window,visible,cursor,seekEnabled,Modifier.weight(1f).fillMaxHeight(),if(musicalRuler)bpm else null,exactBpm,projectMeter,firstBarOffset,duration=navigationDuration,onPan={browse(it)},onSeek={seekTimeline(it)})
         }
         // The black editing viewport alone receives timeline gestures. The blue
         // track panel shares vertical scroll but never moves horizontally.
         Box(Modifier.weight(1f).fillMaxWidth()){
          TimelineScrubArea(window,visible,navigationDuration,seekEnabled,Modifier.matchParentSize().padding(start=panelWidth),onPan={browse(it)},onSeek={seekTimeline(it)})
          Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(3.dp)){
        lanes.groupBy{it.trackId}.values.forEachIndexed{i,group->
         val l=group.firstOrNull{it.id==clipSelected}?:group.firstOrNull{it.id==selected}?:group.first()
         val storedColor=laneColor(l);val col=Color(if(paletteIndex==0&&storedColor==0xFF4FB0D8L)0xFF27BFF1L else storedColor);val fg=StudioTimelineInk.text
         if(clipSelected==l.id&&l.frames>0&&l.frozen==null){ClipActions(Modifier.fillMaxWidth(),l.name,col,idle,idle&&lanes.size<32&&TimelineMath.split(l.start,l.frames,l.trimIn,l.trimOut,snapFrame(cursor*48))!=null,idle&&lanes.size<32,{split(l);clipSelected=selected},{duplicateClip(l);clipSelected=selected},{removeClipId=l.id},{normalizeClip(l)},{controlLane=l.id;clipControl="Ganho do clipe";editValue=l.clipGainDb},{controlLane=l.id;clipControl="Deslocamento";editValue=l.start/48f},{fadeLane=l.id;fadeInMs=l.envelope.inFrames/48f;fadeOutMs=l.envelope.outFrames/48f},{noiseLane=l.id;noiseStrength=.65f},{clipSelected=""},canGain=canMix)}
         Box(Modifier.fillMaxWidth().height(StudioLayoutPolicy.trackHeight(androidx.compose.ui.platform.LocalDensity.current.fontScale).dp)){
         Row(Modifier.fillMaxWidth().fillMaxHeight(),verticalAlignment=Alignment.CenterVertically){
          StudioTrackHeader(i+1,l.name,l.icon,col,selected==l.id,l.muted,l.solo,canMix,{selected=l.id;clipSelected="";save()},{change(l.id){it.copy(muted=!it.muted)}},{change(l.id){it.copy(solo=!it.solo)}},idle&&l.frames==0,{target=l.id;importer.launch(arrayOf("audio/*","application/octet-stream"))},{rename=l.id;title=l.name},{selected=l.id;mixOpen=true;rackDock=false;save()},{fx=l.id;fxFrom="Estúdio";page="FX"},{selected=l.id;clipSelected=l.id;save()},l.frames>0,panelWidth=panelWidth,peak=peakFrame.tracks[l.id],metersLive=metersLive,onDelete={removeTrackId=l.trackId},canDelete=idle,pan=l.pan,onPan={v->change(l.id){it.copy(pan=v)}},routeLabel=rack.assigned(l.id).let{if(it==0)"M" else "%02d".format(it)},fxCount=slots(l).size)
          val liveLane by rememberUpdatedState(l);val liveGroup by rememberUpdatedState(group)
          Canvas(Modifier.weight(1f).fillMaxHeight().clipToBounds().pointerInput(l.id,seekEnabled,panelWidth){
           if(busy)return@pointerInput
           detectTapGestures(onLongPress={p->val at=TimelineMath.atX(p.x,size.width.toFloat(),gestureWindow,gestureVisible);val cur=liveGroup.lastOrNull{it.frames>0&&TimelineMath.contains(it.start,length(it),at)};if(cur!=null){selected=cur.id;clipSelected=cur.id;save()}},onTap={p->val at=TimelineMath.atX(p.x,size.width.toFloat(),gestureWindow,gestureVisible);val cur=liveGroup.lastOrNull{it.frames>0&&TimelineMath.contains(it.start,length(it),at)};if(cur!=null){selected=cur.id;clipSelected=cur.id;save()}else{clipSelected="";if(seekEnabled)seekTimeline(at)}})
          }.pointerInput(l.id,idle,seekEnabled,panelWidth){
           if(!seekEnabled)return@pointerInput
           var original:Lane?=null;var delta=0f;var mode=0;var span=1;var origin=0
           detectHorizontalDragGestures(onDragStart={p->
            val cur=liveGroup.firstOrNull{it.id==gestureSelection}?:liveLane;span=gestureVisible;origin=gestureWindow
            val left=(cur.start/48f-gestureWindow)*size.width/span
            val right=left+length(cur)/48f*size.width/span
            mode=TimelineMath.clipDragMode(p.x,left,right,12.dp.toPx())
            original=if(idle&&cur.frozen==null&&gestureSelection==cur.id&&cur.frames>0&&mode>=0)cur else null
            delta=0f
            if(original!=null){selected=cur.id}
           },onDragEnd={save()},onDragCancel={save()}){c,dx->
            val base=original;c.consume();delta+=dx
            if(base==null){clipSelected="";browse(TimelineMath.browseWindow(origin,delta,size.width.toFloat(),span,gestureDuration));return@detectHorizontalDragGestures}
            val shift=(delta*span/size.width.coerceAtLeast(1)*48).roundToInt()
            change(base.id,false){when(mode){
             1->{val shiftSafe=(snapFrame(base.start+shift)-base.start).coerceIn(-min(base.trimIn,base.start),length(base)-1);it.copy(start=base.start+shiftSafe,trimIn=base.trimIn+shiftSafe)}
             2->it.copy(trimOut=(base.trimOut-(snapFrame(base.start+length(base)+shift)-(base.start+length(base)))).coerceIn(maxOf(0,base.frames-base.trimIn-(Wav.MAX_FRAMES-base.start)),base.frames-base.trimIn-1))
             else->it.copy(start=snapFrame(base.start+shift).coerceIn(0,Wav.MAX_FRAMES-length(base)))
            }}
           }
          }){
           if(musicalRuler){MusicalGrid.ticks(window,visible,bpm,exactBpm,projectMeter,firstBarOffset).forEach{tick->val x=((tick.ms-window)/visible*size.width).toFloat();drawLine(StudioTimelineInk.grid.copy(alpha=if(tick.bar)1f else .45f),Offset(x,0f),Offset(x,size.height))}}else TimelineMath.timeTicks(window,visible).filter{it.major}.forEach{tick->val x=(tick.ms-window).toFloat()/visible*size.width;drawLine(StudioTimelineInk.grid,Offset(x,0f),Offset(x,size.height))}
           for(clip in group){val l=clip;val wave=waveforms[l.file];if(l.frames<=0)continue;val x0=size.width*(l.start/48f-window)/visible;val width=size.width*length(l)/48f/visible
            clipRect{
             val top=3.dp.toPx().coerceAtMost(size.height/4);val h=(size.height-2*top).coerceAtLeast(0f)
             drawRoundRect(col.copy(alpha=.13f),Offset(x0,top),androidx.compose.ui.geometry.Size(width,h),androidx.compose.ui.geometry.CornerRadius(7.dp.toPx()))
             drawRoundRect(col.copy(alpha=.55f),Offset(x0,top),androidx.compose.ui.geometry.Size(width,h),androidx.compose.ui.geometry.CornerRadius(7.dp.toPx()),style=androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
             val columns=wave?.let{Waveform.viewport(it,l.trimIn,l.trimOut,x0,width,ceil(size.width).toInt())}
             if(columns!=null){
              val center=size.height/2;val scale=h*.46f;val clipGain=ClipGain.linear(l.clipGainDb);val last=columns.high.lastIndex
              fun px(i:Int)=columns.left+(columns.right-columns.left)*i/last.coerceAtLeast(1)
              val shape=androidx.compose.ui.graphics.Path()
              shape.moveTo(columns.left,center-(columns.high[0]*clipGain).coerceIn(-1f,1f)*scale)
              for(i in 1..last)shape.lineTo(px(i),center-(columns.high[i]*clipGain).coerceIn(-1f,1f)*scale)
              for(i in last downTo 0)shape.lineTo(px(i),center-(columns.low[i]*clipGain).coerceIn(-1f,1f)*scale)
              shape.close();drawPath(shape,col.copy(alpha=.88f))
              drawLine(col.copy(alpha=.35f),Offset(columns.left,center),Offset(columns.right,center),strokeWidth=.65.dp.toPx())
             }
             if(l.envelope.inFrames>0||l.envelope.outFrames>0){val path=androidx.compose.ui.graphics.Path();for(k in 0..64){val f=k/64f;val x=x0+width*f;val y=top+h*(1-l.envelope.gainAt(l.trimIn+(length(l)-1)*k/64));if(k==0)path.moveTo(x,y)else path.lineTo(x,y)};drawPath(path,Color(0xFFFFDE73),style=androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))}
             if(clipSelected==l.id){drawRoundRect(fg,Offset(x0,1f),androidx.compose.ui.geometry.Size(width,(size.height-2).coerceAtLeast(1f)),androidx.compose.ui.geometry.CornerRadius(7.dp.toPx()),style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()));drawCircle(fg,5.dp.toPx(),Offset(x0,size.height/2));drawCircle(fg,5.dp.toPx(),Offset(x0+width,size.height/2))}
            }
           }
          }
         }
         }
        }
          }
         }
         }
         returnPoint?.let{point->ReturnPointLine(Modifier.matchParentSize(),panelWidth,TimelineMath.playheadFraction(point,window,visible))}
         GlobalPlayhead(Modifier.matchParentSize(),panelWidth,anchor)
       }
       if(mixOpen&&active!=null&&!rackDock){
        val l=active
        AlertDialog(onDismissRequest={mixOpen=false},title={Text("Mix · "+l.name)},text={Column(Modifier.fillMaxWidth().heightIn(max=360.dp).verticalScroll(rememberScrollState())){MixerStrip(index=lanes.indexOf(l)+1,name=l.name,color=Color(laneColor(l)),gain=l.gain,pan=l.pan,muted=l.muted,solo=l.solo,selected=true,enabled=canMix,fxCount=slots(l).size,route=rack.assigned(l.id),channels=rack.channels,onRoute={assignLane(l,it)},onChannelFx={mixOpen=false;rackSelected=rack.assigned(l.id);if(inlineMixer){rackDock=true;studioSlotsVisible=true}else{slotsDock=true;page="Mix"}},onSelect={},onGain={v->change(l.id){it.copy(gain=v)}},onPan={v->change(l.id){it.copy(pan=v)}},onMute={change(l.id){it.copy(muted=!it.muted)}},onSolo={change(l.id){it.copy(solo=!it.solo)}},onFx={mixOpen=false;fx=l.id;fxFrom="Estúdio";page="FX"},position=l.start/48f,maxPosition=maxOf(1f,(Wav.MAX_FRAMES-length(l))/48f),positionEnabled=idle&&l.frames>0,onPosition={v->change(l.id){it.copy(start=v.toInt()*48)}})}},confirmButton={TextButton(onClick={mixOpen=false}){Text("Fechar")}})
       }
       if(rackDock){
        Column(Modifier.weight(if(studioSlotsVisible)1.8f else .95f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)){
         AnimatedVisibility(visible=studioSlotsVisible,enter=expandVertically(animationSpec=tween(if(motion=="Suave")180 else 0))+fadeIn(animationSpec=tween(if(motion=="Suave")150 else 0)),exit=shrinkVertically(animationSpec=tween(120))+fadeOut()){
          Crossfade(targetState=rackSelected,animationSpec=tween(if(motion=="Suave")160 else 0),label="studioChannelSlots"){channel->
           StudioSlotsStrip(channel,rack.channel(channel),canMix,Modifier.fillMaxWidth(),{editSlots(MixRack.id(channel),it)},{sid->openFloating(MixRack.id(channel),sid)},{chainPresetChannel=channel})
          }
         }
         MixRackPanel(rack,rackSelected,{rackSelected=it},rackMeters,lanes.map{it.id to it.name},canMix,Modifier.weight(1f).background(MaterialTheme.colorScheme.surface,RoundedCornerShape(10.dp)).padding(2.dp),{updateRack(it)},{i->rackSelected=i;studioSlotsVisible=true},compact=true,masterPeak=peakFrame.master,metersLive=metersLive,rackPeaks=peakFrame.rack,inlineControls=true)
        }
       }

      }
      "Projetos"->{ProjectLibraryPanel(projects.toList(),projectId,idle,playing,cursor,{projectTitle="";projectDialog=true},{id->historyProject=id},{id->listenProject(id)},{pauseTransport()},{organizeEntry=it},{id->projects.firstOrNull{it.id==id}?.let{updateLibraryEntry(it.copy(favorite=!it.favorite))}},Modifier.weight(1f))}
      "Mix"->{
       Column(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
        TextButton(onClick={automationChannel=rackSelected},enabled=idle,modifier=Modifier.fillMaxWidth(),contentPadding=PaddingValues(2.dp)){Text("Automação · "+rack.channel(rackSelected).name+"  · "+(rack.channel(rackSelected).gainAutomation.size+rack.channel(rackSelected).panAutomation.size)+" pontos",fontSize=12.sp)}
        Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
         MixRackPanel(rack,rackSelected,{rackSelected=it;showChannelWave=false},rackMeters,lanes.map{it.id to it.name},canMix,Modifier.weight(1f),{updateRack(it)},{i->rackSelected=i;slotsDock=true},masterPeak=peakFrame.master,metersLive=playing||recording||monitorOnly,rackPeaks=peakFrame.rack,channelPreview=if(showChannelWave&&!slotsDock){{SelectedBusWave()}}else null)
         if(slotsDock&&wide)MixerSlotsDock(rackSelected,rack.channel(rackSelected),canMix,Modifier.width(224.dp).fillMaxHeight(),{slotsDock=false},{editSlots(MixRack.id(rackSelected),it)},{sid->openFloating(MixRack.id(rackSelected),sid)},{chainPresetChannel=rackSelected})
        }
        if(slotsDock&&!wide){
         Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Cadeia FX · "+rack.channel(rackSelected).name,Modifier.weight(1f),fontSize=12.sp,color=theme.primary);TextButton(onClick={slotsDock=false},contentPadding=PaddingValues(2.dp)){Text("Recolher ▴",fontSize=11.sp)}}
         StudioSlotsStrip(rackSelected,rack.channel(rackSelected),canMix,Modifier.fillMaxWidth(),{editSlots(MixRack.id(rackSelected),it)},{sid->openFloating(MixRack.id(rackSelected),sid)},{chainPresetChannel=rackSelected})
        }
       }
      }
      "FX"->{
       val busIndex=MixRack.index(fx);val limit=if(busIndex!=null)MixRack.SLOTS else 12
       val lane=busIndex?.let{rackLane(it)}?:lanes.firstOrNull{it.id==fx}
       Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={page=fxFrom}){Text("← Voltar")};Text(lane?.name?:"Pista",fontWeight=FontWeight.Bold);Spacer(Modifier.weight(1f))}
        if(lane!=null){
         StudioSectionLabel("Cadeia de efeitos",slots(lane).size.toString()+"/"+limit)
         if(busIndex==null&&lane.frames>0){OutlinedButton(onClick={if(lane.frozen==null)freezeLane(lane)else unfreezeLane(lane)},enabled=idle,modifier=Modifier.fillMaxWidth()){Text(if(lane.frozen==null)"Congelar FX da pista" else "Descongelar e restaurar fonte")};if(lane.frozen!=null)Text("Pista congelada · edições de áudio bloqueadas; volume, pan e roteamento continuam disponíveis.",fontSize=11.sp)}
         Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={meterSlot=""}){Text(if(meterSlot.isEmpty())"✓ Medir pista" else "Medir pista")};HelpDot("Análise","Selecione Analisar no plugin para medir apenas a entrada e saída dele. Medir pista mostra toda a cadeia.")}
         Disclosure("Análise de sinal",true){StereoSignalMeters(preLevel,postLevel,if(meterSlot.isEmpty())"pista · pré/pós cadeia" else "plugin selecionado");if(meterSlot.isEmpty())SpectrumPanel(inputSpectrum,spectrum,"Cadeia completa · entrada / saída")}
         slots(lane).forEachIndexed{i,s->key(s.id){Disclosure((i+1).toString()+". "+FxPresets.label(s)+(if(s.enabled)"" else " · bypass"),i==0){
          Row(verticalAlignment=Alignment.CenterVertically){Switch(s.enabled,{v->editSlot(lane.id,s.id){it.copy(enabled=v)}},enabled=canMix);TextButton(onClick={editSlots(lane.id){all->all.toMutableList().also{java.util.Collections.swap(it,i,i-1)}}},enabled=canMix&&i>0){Text("↑")};TextButton(onClick={editSlots(lane.id){all->all.toMutableList().also{java.util.Collections.swap(it,i,i+1)}}},enabled=canMix&&i<slots(lane).lastIndex){Text("↓")};TextButton(onClick={editSlots(lane.id){all->all.filterNot{it.id==s.id}}},enabled=canMix){Text("Remover")}}
          val analyzing=meterSlot==s.id
          PluginControls(lane,s,analyzing,false)
         }}}
         StudioSectionLabel("Biblioteca de plugins","${Inserts.Kind.values().size} efeitos")
         OutlinedButton(onClick={addFx=!addFx},enabled=canMix&&slots(lane).size<limit,modifier=Modifier.fillMaxWidth()){Text(if(addFx)"− Fechar biblioteca" else "+ Adicionar efeito")}
          if(addFx)ThemedPluginLibrary(fxCategory,{fxCategory=it},canMix&&slots(lane).size<limit,allowTune=(busIndex!=0&&!lane.isBeat)){k,model->editSlots(lane.id){it+PluginVariants.create(UUID.randomUUID().toString(),k,model)};addFx=false}
         if(busIndex==null)Disclosure("Sidechain · roteamento individual",false){
          TextButton(onClick={change(lane.id){it.copy(sidechain="")}},enabled=canMix){Text(if(lane.sidechain.isEmpty())"✓ Desligado" else "Desligar")}
          lanes.filter{it.id!=lane.id}.forEach{source->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(lane.sidechain==source.id,{change(lane.id){it.copy(sidechain=source.id)}},enabled=canMix);Text(source.name)}}
          FxSlider("Redução",lane.duck,0f..1f,"",lane.sidechain.isNotEmpty()){v->change(lane.id){it.copy(duck=v)}}
         }
         Text(if(busIndex!=null)"Canal independente · entradas e saídas configuradas na mesa Mix." else "FX da pista antes do roteamento para a mesa Mix.",style=MaterialTheme.typography.bodySmall)
        }
       }
      }
      "Arranjo"->{ArrangementPanel(markers,cursor,idle,{name->markers=SongArrangement.add(markers,UUID.randomUUID().toString(),name,cursor);saveMarkers()},{id,name->markers=SongArrangement.rename(markers,id,name);saveMarkers()},{ms->seekTo(ms);page="Estúdio"},{id->markers=markers.filterNot{it.id==id};saveMarkers()},Modifier.weight(1f))}
      "Análise Vocal"->{Column(Modifier.weight(1f)){
        Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={page=tuneFrom}){Text("← Voltar")};Text("Analisador de tom",fontWeight=FontWeight.Bold)}
       var refId by remember(projectId,selected){mutableStateOf("")}
       val targetLane=lanes.firstOrNull{it.id==selected&&it.frames>0&&it.frozen==null}
       val reference=lanes.firstOrNull{it.id==refId&&it.frames>0&&it.id!=selected}
       Disclosure("Alinhar dobra vocal",false){
        Text("Pista a mover: "+(targetLane?.name?:"Selecione uma pista no Estúdio"),fontSize=12.sp)
        var choosing by remember{mutableStateOf(false)}
        Box{OutlinedButton(onClick={choosing=true},enabled=idle){Text(reference?.name?:"Escolher referência")};DropdownMenu(choosing,{choosing=false}){lanes.filter{it.frames>0&&it.id!=selected}.forEach{v->DropdownMenuItem(text={Text(v.name)},onClick={refId=v.id;alignment=null;choosing=false})}}}
        OutlinedButton(onClick={if(reference!=null&&targetLane!=null)compareVocals(reference,targetLane)},enabled=idle&&reference!=null&&targetLane!=null){Text("Calcular sugestão ±200 ms")}
        alignment?.let{v->Text("Posição sugerida: "+(v.start/48)+" ms · correlação "+String.format(java.util.Locale.ROOT,"%.2f",v.score));Button(onClick={if(lanes.contains(v.target)&&lanes.contains(v.reference)){change(v.target.id){it.copy(start=v.start)};alignment=null}},enabled=idle&&lanes.contains(v.target)&&lanes.contains(v.reference)){Text("Aplicar deslocamento")}}
        Text("Compara até 8 s de envelopes. Não faz warp nem sincroniza sílabas; confirme pelo ouvido.",fontSize=11.sp)
       }
       val tuneLane=lanes.firstOrNull{it.id==selected}
       VocalPitchPanel(vocalPitch,vocalPitchLane,idle&&lanes.any{it.id==selected&&it.frames>0},{analyzeVocal()},Modifier.weight(1f),canRestore=idle&&tuneLane?.let{it.file.startsWith("tune-")&&it.tuneSource.isNotBlank()&&it.frozen==null}==true,onRestore={restoreTune()},liveEnabled=livePitchEnabled,liveReading=livePitch,onLiveEnabled={livePitchEnabled=it;live?.livePitchEnabled=it;if(!it)livePitch=null})
      }}
      "Master"->{Column(Modifier.weight(1f).verticalScroll(rememberScrollState())){Disclosure("EFG Master · Dinâmica",true){Text("Compressor e limitador estéreo vinculados · sem lookahead");Row(Modifier.horizontalScroll(rememberScrollState())){MasterDynamics.Mode.entries.forEach{mode->FilterChip(selected=masterMode==mode,onClick={masterMode=mode;save()},label={Text(mode.label)},enabled=canMix)}};Switch(masterOn,{masterOn=it;save()},enabled=canMix);Text("Ganho "+String.format(java.util.Locale.ROOT,"%.1f dB",masterGain));Slider(masterGain,{masterGain=it;save()},valueRange=-12f..12f,enabled=canMix&&masterOn);Text("Teto "+String.format(java.util.Locale.ROOT,"%.1f dBFS",masterCeiling));Slider(masterCeiling,{masterCeiling=it;save()},valueRange=-6f..-.1f,enabled=canMix&&masterOn);Text("Master estéreo ao vivo e no render. Coesão/Presença: detector RMS e joelho suave. Teto por pico de amostra. Não é True Peak.");OutlinedButton(onClick={preview()},enabled=idle&&audio().isNotEmpty()){Text("Ouvir master")};OutlinedButton(onClick={exportName="EFG-master.wav"},enabled=idle&&audio().isNotEmpty()){Text("Exportar WAV")}};Disclosure("Medição offline do master",true){Text("LUFS integrado com gate e curto (últimos 3 s completos). True Peak FIR 4× (192 kHz), ITU-R BS.1770-5 Anexo 2. Validação normativa completa pendente.");OutlinedButton(onClick={analyzeMaster()},enabled=idle&&audio().isNotEmpty()){Text("Medir render atual")};masterMeter?.let{m->val label:(Double?)->String={v->v?.let{String.format(java.util.Locale.ROOT,"%.1f",it)}?:"—"};Text("Integrado: "+label(m.integrated)+" LUFS");Text("Curto: "+label(m.shortTerm)+" LUFS");Text("Pico amostra: "+label(m.samplePeak)+" dBFS");Text("True Peak: "+label(m.estimatedPeak)+" dBTP");Text("Última medição: render anterior; repita após editar.",fontSize=11.sp)}}}}
      "Letra"->{
       Column(Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text("Letra · "+(projects.firstOrNull{it.id==projectId}?.name?:"Projeto"),fontWeight=FontWeight.Bold,fontSize=17.sp)
        Text("Salvamento local automático · "+lyrics.length+" caracteres",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        val raw=connectWorking
        if(raw!=null){Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={returnToLyricLab()},enabled=packageName=="com.efg.studio"&&idle&&(returnTransfer.isEmpty()||returnConfirmed)){Text(if(packageName=="com.efg.studio")"Devolver ao LyricLab" else "Retorno indisponível no Lab")};Text(if(returnConfirmed)"Importado ✓"else if(returnTransfer.isNotEmpty())"Sem confirmação"else "EFG Connect",fontSize=10.sp)};ConnectLyricEditor(raw,cursor,!recording&&!busy,canMix,{updateConnectLyrics(it)},{seekTo(it)},Modifier.weight(1f).fillMaxWidth())}
        else {if(prefs.contains(projectKey("connectManifest")))Text("Letra local alterada em versão anterior. Manifesto original preservado; reimporte do LyricLab para recuperar vínculos sem sobrescrever.",fontSize=11.sp);TextButton(enabled=idle,onClick={runCatching{ConnectLyrics.importMarked(lyrics)}.onSuccess{(text,title)->lyrics=text;if(title.isNotBlank())renameProject(title);saveProjectInfo()}.onFailure{status="Erro: "+it.message}}){Text("Interpretar {estruturas} e tema")};OutlinedTextField(value=lyrics,onValueChange={lyrics=it.take(100000);saveProjectInfo()},placeholder={Text("Escreva sua letra…")},modifier=Modifier.fillMaxWidth().weight(1f))}
       }
      }
      "Projeto"->{
       Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
        var name by remember(projectId){mutableStateOf(projects.firstOrNull{it.id==projectId}?.name.orEmpty())}
        var tempo by remember(projectId,bpm){mutableStateOf(bpm.toString())}
        Text("Configurações do projeto",fontWeight=FontWeight.Bold,fontSize=20.sp)
        Disclosure("Identidade musical",true){
         OutlinedTextField(name,{name=it.take(64)},label={Text("Nome do projeto")},singleLine=true,modifier=Modifier.fillMaxWidth())
         TextButton(onClick={renameProject(name)},enabled=name.isNotBlank()){Text("Salvar nome")}
         OutlinedTextField(tempo,{v->tempo=v.filter{it.isDigit()}.take(3);tempo.toIntOrNull()?.takeIf{it in 20..300}?.let{bpm=it;exactBpm=it.toDouble();saveProjectInfo()}},label={Text("BPM (20–300)")},singleLine=true,enabled=idle,modifier=Modifier.fillMaxWidth())
         if(beatImportNote.isNotBlank())Text(beatImportNote,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
         OutlinedButton(onClick={analyzeBeat()},enabled=idle&&lanes.any{it.id==selected&&it.frames>0}){Text("Analisar pista selecionada")}
         beatAnalysis?.let{result->
          Text("Estimativa BPM: "+(result.bpm?.toString()?:"inconclusiva")+" · Tom: "+(result.key?:"inconclusivo"),fontWeight=FontWeight.Bold,fontSize=12.sp)
          Text("Pontuação ritmo: "+String.format(java.util.Locale.ROOT,"%.2f",result.tempoScore)+" · margem tonal: "+String.format(java.util.Locale.ROOT,"%.2f",result.keyScore)+". BPM pode estar em metade/dobro; confirme pelo ouvido.",fontSize=11.sp)
          if(result.alternatives.isNotEmpty())Row(Modifier.horizontalScroll(rememberScrollState())){result.alternatives.forEach{candidate->TextButton(onClick={exactBpm=candidate;bpm=candidate.roundToInt();tempo=bpm.toString();saveProjectInfo();live?.snapshot=liveSnapshot()},enabled=idle){Text(String.format(java.util.Locale.ROOT,"%.2f BPM",candidate))}}}
          Row{TextButton(onClick={result.bpm?.let{bpm=it;exactBpm=result.exactBpm?:it.toDouble();tempo=it.toString();saveProjectInfo()}},enabled=idle&&result.bpm!=null){Text("Aplicar BPM")};TextButton(onClick={result.key?.let{songKey=it;saveProjectInfo()}},enabled=idle&&result.key!=null){Text("Aplicar tom")}}
         }
         Text("Grade: "+exactBpm+" BPM · "+projectMeter+"/4 · início "+firstBarOffset+" s. Delay sincronizado acompanha BPM exato do projeto. O beat importado não é transposto.",fontSize=11.sp)
         if(prefs.contains(projectKey("connectManifest")))Text("Origem: LyricLab · manifesto original, compassos, letra livre e intervalos preservados localmente.",fontSize=11.sp)
         ProjectChoice("Tonalidade",songKey,listOf("Não definida" to "Não definida")+listOf("C","C♯","D","E♭","E","F","F♯","G","A♭","A","B♭","B").flatMap{k->listOf("$k maior" to "$k maior","$k menor" to "$k menor")},true){songKey=it;saveProjectInfo()}
        }
        Disclosure("Ritmo e grade musical",true){
         Row(verticalAlignment=Alignment.CenterVertically){Text("Régua por compassos · 4/4",modifier=Modifier.weight(1f));Switch(musicalRuler,{musicalRuler=it;saveProjectInfo()},enabled=idle)}
         ProjectChoice("Snap de edição",snapMode.name,MusicalGrid.Snap.entries.map{it.name to it.label},idle){snapMode=MusicalGrid.Snap.parse(it);saveProjectInfo()}
         Row(verticalAlignment=Alignment.CenterVertically){Text("Metrônomo",modifier=Modifier.weight(1f));Switch(metronome,{metronome=it;saveProjectInfo()},enabled=idle)}
         Text("Snap alinha cortes, bordas e deslocamentos à grade. Metrônomo audível só na reprodução e REC com fones/USB; não entra no WAV exportado ou gravado digitalmente. Use fones para evitar vazamento acústico. Tempo constante, compasso 4/4 e início da grade em zero.",fontSize=11.sp)
        }
        Disclosure("Interface USB · reconhecimento",true){
         val usbInputs=audioDevices.filter{it.isSource&&UsbAudioHardware.usb(it)}
         val usbOutputs=audioDevices.filter{it.isSink&&UsbAudioHardware.usb(it)}
         val hardware=usbHardware.filter{it.audio||it.fastTrack}
         if(hardware.isEmpty())Text("Nenhuma interface física de áudio USB identificada.",fontSize=12.sp)
         hardware.forEach{h->
          Text(h.label+" · "+h.id,fontWeight=FontWeight.Bold)
          Text("Hardware enumerado pelo USB Host; não confirma captura.",fontSize=11.sp)
         }
         if(fastTrackPresent()){
          val inMatch=UsbAudioProfile.match(usbHardware,usbInputs.size)
          val outMatch=UsbAudioProfile.match(usbHardware,usbOutputs.size)
          fun matchLabel(m:UsbAudioProfile.Match)=when(m){
           UsbAudioProfile.Match.UNIQUE->"rota USB única (associação provável)"
           UsbAudioProfile.Match.WAITING->"aguardando rota Android"
           UsbAudioProfile.Match.AMBIGUOUS->"ambígua; escolha manualmente"
           UsbAudioProfile.Match.ABSENT->"desconectada"
          }
          Text("Entrada: "+matchLabel(inMatch),fontSize=12.sp)
          Text("Saída: "+matchLabel(outMatch),fontSize=12.sp)
          OutlinedButton(onClick={useFastTrack()},enabled=idle&&inMatch==UsbAudioProfile.Match.UNIQUE&&outMatch==UsbAudioProfile.Match.UNIQUE){Text("Usar Fast Track automaticamente")}
          Text("Ganho e Direct Monitor são físicos. A sessão mantém 48 kHz / mono; resolução conforme configuração e abertura efetiva. Nenhum ganho digital é aplicado ao arquivo original.",fontSize=11.sp)
         }
         usbInputs.forEach{d->Text("IN · "+AudioRoutes.label(d),fontSize=12.sp);Text(UsbAudioHardware.capabilities(d),fontSize=10.sp)}
         usbOutputs.forEach{d->Text("OUT · "+AudioRoutes.label(d),fontSize=12.sp);Text(UsbAudioHardware.capabilities(d),fontSize=10.sp)}
         Text("Capacidades anunciadas pelo Android não são o formato efetivamente aberto. Confirme a entrada e saída reais abaixo durante REC.",fontSize=11.sp)
         OutlinedButton(onClick={refreshDevices()}){Text("Reexaminar USB")}
        }
        Disclosure("Entrada e saída de áudio",true){
         Row(verticalAlignment=Alignment.CenterVertically){Text("Interface e driver automáticos",Modifier.weight(1f));Switch(automaticAudio,{automaticAudio=it;oboeBlockedRoute="";actualBackend=null;actualIn=null;actualOut=null;actualBuffer=null;saveProjectInfo()},enabled=idle)}
         Text("Entrada prevista: "+plannedLabel(true),fontSize=12.sp,color=MaterialTheme.colorScheme.primary)
         Text("Saída prevista: "+plannedLabel(false),fontSize=12.sp,color=MaterialTheme.colorScheme.primary)
         ProjectChoice("Input · entrada",if(automaticAudio||audioDevices.none{it.isSource&&AudioRoutes.key(it)==inputChoice})"" else inputChoice,listOf("" to "Automático (USB / Android)")+audioDevices.filter{it.isSource}.distinctBy{AudioRoutes.key(it)}.map{AudioRoutes.key(it) to AudioRoutes.label(it)},idle&&!automaticAudio){inputChoice=it;restoreCalibration();actualIn=null;actualBuffer=null;saveProjectInfo()}
         Text("Entrada real: "+(actualIn?:"aguardando gravação"),fontSize=12.sp)
         ProjectChoice("Output · saída",if(automaticAudio||audioDevices.none{it.isSink&&AudioRoutes.key(it)==outputChoice})"" else outputChoice,listOf("" to "Automático (USB / Android)")+audioDevices.filter{it.isSink}.distinctBy{AudioRoutes.key(it)}.map{AudioRoutes.key(it) to AudioRoutes.label(it)},idle&&!automaticAudio){outputChoice=it;restoreCalibration();actualOut=null;actualBuffer=null;saveProjectInfo()}
         Text("Saída real: "+(actualOut?:"aguardando reprodução"),fontSize=12.sp)
         OutlinedButton(onClick={refreshDevices()}){Text("Atualizar dispositivos")}
         Text("Seleção aplicada ao iniciar a sessão. Android pode recusar combinações. Monitoramento por fone com fio/USB.",fontSize=11.sp)
         Row(verticalAlignment=Alignment.CenterVertically){Text("Retorno limpo (sem FX)",modifier=Modifier.weight(1f));Switch(monitorDry,{monitorDry=it;live?.snapshot=liveSnapshot()},enabled=!busy)}
        }
        Disclosure("Qualidade da captura",true){
         Row(verticalAlignment=Alignment.CenterVertically){Text("Captura WAV 24 bits · experimental",modifier=Modifier.weight(1f));Switch(capture24,{capture24=it;restoreCalibration();actualBits=null;saveProjectInfo()},enabled=idle)}
         Text("Android Standard e Oboe: solicitam PCM Float e gravam WAV PCM24 sem passar por PCM16. Se o formato não abrir, a sessão falha sem reduzir a resolução silenciosamente. Não comprova resolução do conversor/driver. Saída ao vivo prioriza Float32; Android Standard pode abrir PCM16 como alternativa registrada. Exportação WAV segue o formato selecionado.",fontSize=11.sp)
         Text("Formato do arquivo: "+(actualBits?.let{"WAV $it bits"}?:"aguardando REC")+" · resolução física não certificada",fontSize=12.sp)
         val captureConfig=live?.recordingConfiguration?.let{runCatching{JSONObject(it)}.getOrNull()}
         if(captureConfig!=null){
          fun encoding(key:String):String=when(captureConfig.optInt(key,-1)){2->"PCM16";4->"Float32";21->"PCM24";22->"PCM32";else->"não informado"}
          Text("Cliente: "+encoding("client_encoding")+" · dispositivo: "+encoding("device_encoding"),fontSize=11.sp)
         }
         actualBuffer?.let{b->Text("XRuns entrada: "+(b.inputXruns?.toString()?:"indisponível")+" · saída: "+(b.outputXruns?.toString()?:"indisponível")+" · fila saída vazia: "+(b.outputStarvation?.toString()?:"indisponível"),fontSize=11.sp)}
         Text("Saída de software: "+(live?.outputPrecision?:"aguardando sessão")+" · motor 48 kHz",fontSize=12.sp)
         Text("Taxas anunciadas pela entrada: "+(live?.advertisedInputRates?:"não informadas"),fontSize=11.sp)
         if((live?.thermalStatus?:0)>=3)Text("Proteção térmica: espectro de plugins pausado; áudio preservado.",fontSize=11.sp)
         ProjectChoice("Fonte solicitada",captureMode.name,CaptureQuality.Mode.entries.map{it.name to it.label},idle){v->captureMode=CaptureQuality.mode(v);restoreCalibration();actualCapture=null;captureStats=CaptureQuality.Stats();saveProjectInfo()}
         Text("UNPROCESSED anunciado pelo Android: "+if(supportsRaw())"sim" else "não",fontSize=12.sp)
         Text("Fonte aberta: "+(actualCapture?.label?:"inicie o monitor ou REC"),fontSize=12.sp)
         if(actualCapture!=null&&actualCapture!=captureMode)Text("Fallback ativo: "+actualCapture?.label,fontSize=12.sp,color=MaterialTheme.colorScheme.error)
         Text("RAW prioriza UNPROCESSED; VOICE_RECOGNITION é o fallback sem AGC/NS previsto pelo Android, não RAW certificado. MIC compatibilidade só por escolha manual. O HAL/interface ainda pode aplicar DSP não observável.",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
         if(captureStats.samples>0){
          val peak=if(captureStats.peak>0f)String.format(java.util.Locale.ROOT,"%.1f",20*log10(captureStats.peak)) else "−∞"
          Text("Pico da entrada pré-FX: "+peak+" dBFS",fontSize=12.sp)
          val gainState=CaptureQuality.gainStatus(captureStats.peak,captureStats.clipped)
          val guidance=when(gainState){
           CaptureQuality.GainStatus.NO_SIGNAL->"Sem sinal: confira microfone, cabo e rota."
           CaptureQuality.GainStatus.LOW->"Sinal baixo: confira o ganho físico e a fonte de entrada. Não compense automaticamente no áudio cru."
           CaptureQuality.GainStatus.HEADROOM->"Margem de entrada adequada."
           CaptureQuality.GainStatus.HOT->"Pico elevado: preserve margem para transientes."
           CaptureQuality.GainStatus.CLIPPED->"Saturação detectada: reduza o ganho físico."
          }
          Text(guidance,fontSize=12.sp,color=if(gainState==CaptureQuality.GainStatus.HEADROOM)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
          val rms=if(captureStats.rms>0.0)String.format(java.util.Locale.ROOT,"%.1f",20*log10(captureStats.rms)) else "−∞"
          Text("RMS do take: "+rms+" dBFS · DC: "+String.format(java.util.Locale.ROOT,"%.3f%%",captureStats.dc*100),fontSize=12.sp)
          Text("Picos recomendados: −18 a −6 dBFS; ajuste o pré-amplificador físico, não o fader. Medição não altera a gravação.",fontSize=11.sp)
          Text("Amostras no limite PCM: "+captureStats.clipped+" / "+captureStats.samples,fontSize=12.sp,color=if(captureStats.clipped>0)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
          if(captureStats.clipped>0)Text("Reduza o ganho físico da placa e repita o teste.",fontSize=11.sp)
         }
         if(captureStats.blocks>0){
          fun ms(v:Double)=String.format(java.util.Locale.ROOT,"%.2f ms",v)
          Text("Processamento de bloco: p95 "+ms(captureStats.p95Ms)+" · p99 "+ms(captureStats.p99Ms),fontSize=12.sp)
          Text("Máximo "+ms(captureStats.maxMs)+" · acima do orçamento: "+captureStats.overBudget+"/"+captureStats.blocks,fontSize=11.sp)
          Text("Mede leitura de arquivos, processamento e análise, excluindo espera de captura e escrita bloqueante na saída. Percentis aproximados (0,1 ms, teto 100 ms); não são latência física.",fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
         }
        }
        Disclosure("Diagnóstico de áudio · caixa-preta",true){
         Text("Caixa-preta: histórico técnico sem áudio por padrão. Comparação PCM opcional, local, com original intacto e render atual após efeitos; só compartilha mediante sua ação.",fontSize=11.sp)
         val audioOptIn=remember(projectId,comparisonRevision){prefs.getBoolean(projectKey("diagnosticAudioOptIn"),false)}
         Row(verticalAlignment=Alignment.CenterVertically){Switch(audioOptIn,{enabled->prefs.edit().putBoolean(projectKey("diagnosticAudioOptIn"),enabled).apply();comparisonRevision++},enabled=idle);Text("Salvar comparação após reprodução",fontSize=11.sp)}
         val vocalSources=diagnosticSources(comparisonSelectedOnly)
         Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){FilterChip(selected=!comparisonSelectedOnly,onClick={comparisonSelectedOnly=false},label={Text("Todas as vozes",fontSize=11.sp)},enabled=idle);FilterChip(selected=comparisonSelectedOnly,onClick={comparisonSelectedOnly=true},label={Text("Pista selecionada",fontSize=11.sp)},enabled=idle)}
         Text("${vocalSources.size} fontes vocais disponíveis · antigas e novas. Fontes sem original comprovado serão identificadas como tal.",fontSize=11.sp)
         OutlinedButton(onClick={saveAudioComparison(true)},enabled=idle&&!diagnosticExporting&&vocalSources.any{it.activeClipIds.isNotEmpty()},modifier=Modifier.fillMaxWidth()){Text("Gerar e compartilhar ZIP com áudio",fontSize=11.sp)}
         Text("Take original = PCM salvo na gravação. Arquivos importados ou editados sem fonte recuperável não são rotulados como RAW. Render offline inclui todos os canais ativos e Master; não captura falhas exclusivas da saída física.",fontSize=10.sp)
         val signals=AudioDiagnosticPolicy.signals(dropouts,actualBuffer?.lostCaptureFrames?:0,captureStats.overBudget,captureStats.blocks,captureStats.clipped)
         Text(if(signals.isEmpty())"Sem indicadores de falha nos dados disponíveis." else "Indicadores: "+signals.joinToString(", "),fontSize=12.sp,color=MaterialTheme.colorScheme.primary)
         Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){OutlinedButton(onClick={diagnosticMark()},modifier=Modifier.weight(1f)){Text("Marcar chiado/estalo",fontSize=11.sp)};Button(onClick={deliverDiagnostic(true)},enabled=!diagnosticExporting,modifier=Modifier.weight(1f)){Text(if(diagnosticExporting)"Verificando…" else "Compartilhar relatório",fontSize=11.sp)}}
         Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
          OutlinedButton(onClick={if(android.os.Build.VERSION.SDK_INT>=29)deliverDiagnostic(false)else diagnosticExporter.launch("EFG-audio-diagnostics.jsonl.txt")},enabled=!diagnosticExporting,modifier=Modifier.weight(1f)){Text("Salvar em Downloads",fontSize=11.sp)}
          OutlinedButton(onClick={diagnosticReportFile?.let{file->runCatching{startActivity(DiagnosticDelivery.shareIntent(this@MainActivity,file))}.onFailure{diagnosticMessage="Não foi possível compartilhar o último relatório. Gere outro."}}},enabled=!diagnosticExporting&&diagnosticReportFile!=null,modifier=Modifier.weight(1f)){Text("Compartilhar último",fontSize=11.sp)}
         }
         TextButton(onClick={diagnosticExporter.launch("EFG-audio-diagnostics.jsonl.txt")},enabled=!diagnosticExporting){Text("Escolher outra pasta",fontSize=11.sp)}
         if(diagnosticMessage.isNotBlank())Text(diagnosticMessage,fontSize=11.sp)
         Text("O relatório pode identificar causas prováveis; ruído físico sem erro digital pode não gerar indicador. Envie o arquivo ao ChatGPT para análise.",fontSize=10.sp)
        }
        Disclosure("Recuperação de gravações",true){
         Text("Exporte takes interrompidos sem sobrescrever gravações ou projetos.",fontSize=11.sp)
         OutlinedButton(onClick={busy=true;thread{val found=TakeRecovery.list(filesDir);runOnUiThread{if(!closed){busy=false;recoveredTakes=found;recoveryDialog=true}}}},enabled=idle){Text("Procurar takes recuperáveis")}
        }
        Disclosure("Motor de áudio · Buffer Size",true){
         Row(verticalAlignment=Alignment.CenterVertically){Text((actualBackend?:plannedBackend()).label,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));HelpDot("Buffer Size","Buffer menor pode reduzir atraso de monitoramento, mas exige processamento mais rápido. Se houver estalos ou XRuns, aumente o tamanho. O Android pode aplicar um tamanho diferente.")}
         ProjectChoice("Motor manual",audioBackend.name,AudioBackend.entries.map{it.name to it.label},idle&&!automaticAudio){v->audioBackend=AudioBackend.parse(v);restoreCalibration();actualBackend=null;actualBuffer=null;actualIn=null;actualOut=null;dropouts=0;saveProjectInfo()}
         if(automaticAudio){Text("Automático: Oboe com USB compatível; Android Standard sem USB ou após falha. Mudança de rota encerra o take com segurança.",fontSize=11.sp);if(oboeBlockedRoute.isNotEmpty())TextButton(onClick={oboeBlockedRoute="";actualBackend=null},enabled=idle){Text("Tentar Oboe novamente")}}
         if((actualBackend?:plannedBackend())==AudioBackend.OBOE)Text("Oboe / AAudio experimental. Rota USB validada ao abrir; Android Standard é fallback se não abrir. Não altera o formato WAV solicitado.",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
         ProjectChoice("Buffer solicitado",bufferFrames.toString(),AudioBufferConfig.choices.map{v->v.toString() to if(v==0)"Automático" else "$v frames · "+String.format(java.util.Locale.ROOT,"%.2f ms",AudioBufferConfig.milliseconds(v))},idle){v->bufferFrames=AudioBufferConfig.normalize(v.toIntOrNull()?:0);restoreCalibration();actualBuffer=null;saveProjectInfo()}
         Row(verticalAlignment=Alignment.CenterVertically){Text("Buffer adaptativo USB",modifier=Modifier.weight(1f));Switch(autoStableBuffer,{autoStableBuffer=it;saveProjectInfo()},enabled=idle)}
         Text("Com Automático e sem compensação/calibração fixa, inicia em 256 frames e aprende por rota, incluindo microfone interno, aumentando na próxima sessão após XRuns, perdas ou picos de DSP. Não muda durante REC. Calibração fixa e buffer manual prevalecem.",fontSize=11.sp)
         Text("Taxa da sessão: 48 kHz · captura "+(if(capture24)"24 bits (experimental)" else "16 bits"),fontSize=12.sp)
         Text("Bloco DSP padrão: "+AudioBufferConfig.block(bufferFrames)+" frames",fontSize=12.sp)
         val measured=actualBuffer
         if(measured!=null){
          fun fmt(frames:Int)=frames.toString()+" frames · "+String.format(java.util.Locale.ROOT,"%.2f ms",AudioBufferConfig.milliseconds(frames,measured.rate))
          Text("Buffer solicitado nesta sessão: "+if(measured.requested==0)"Automático" else fmt(measured.requested),fontSize=12.sp)
          Text("Bloco DSP efetivo: "+fmt(measured.block),fontSize=12.sp)
          Text("Buffer saída aplicado: "+fmt(measured.output),fontSize=12.sp)
          Text("Capacidade saída: "+measured.capacity+" frames",fontSize=11.sp)
          Text("Buffer captura: "+(measured.input?.let{fmt(it)}?:"sem captura"),fontSize=12.sp)
          Text("Fila de saída estimada: "+(measured.queued?.let{fmt(it)}?:"indisponível"),fontSize=12.sp)
          Text("Modo de baixa latência: "+if(measured.lowLatency)"aceito pelo Android" else "não concedido pelo Android",fontSize=12.sp)
          Text("XRuns / falhas de transporte: "+(if(dropouts<0)"indisponível" else dropouts.toString()),fontSize=12.sp,color=if(dropouts>0)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
          if(actualBackend==AudioBackend.OBOE){
           Text("XRuns entrada: "+(measured?.inputXruns?.toString()?:"indisponível")+" · perdas FIFO: "+(measured?.lostCaptureFrames?.toString()?:"—"),fontSize=11.sp)
           Text("Fila captura: "+(measured?.captureQueued?.let{"$it frames"}?:"—"),fontSize=11.sp)
           Text("Relógios duplex (diagnóstico): "+(measured?.clockOffsetFrames?.let{String.format(java.util.Locale.ROOT,"%+.1f ms",it/48f)}?:"indisponível/instável"),fontSize=11.sp)
           measured?.clockSpreadFrames?.let{Text("Variação dos relógios: "+String.format(java.util.Locale.ROOT,"%.2f ms",it/48f),fontSize=11.sp)}
          }
         }else Text("Inicie uma reprodução ou gravação para consultar os buffers reais.",fontSize=11.sp)
         Text("Valores em ms são durações de buffer, não a latência física total. O ajuste vale na próxima sessão; confira a compensação após mudar o buffer.",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Disclosure("Compensação de latência",true){
         Row(verticalAlignment=Alignment.CenterVertically){Text("Sincronizar pelos relógios de áudio",modifier=Modifier.weight(1f));Switch(autoTakeTiming,{autoTakeTiming=it;saveProjectInfo()},enabled=idle)}
         Text("Android Standard: timestamps consistentes e sem XRuns. Calibração fixa ou manual diferente de zero prevalecem. Oboe duplex: relógios somente diagnósticos; manual/loopback para posicionar takes. Estimativa, não latência física.",fontSize=11.sp)
         if(takeTimingNote.isNotEmpty())Text(takeTimingNote,fontSize=12.sp)
         Text("Ajuste manual: "+latencyMs+" ms",fontWeight=FontWeight.Bold)
         Slider(latencyMs.toFloat(),{setManualTiming(it.roundToInt())},valueRange=-500f..500f,enabled=idle)
         Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={setManualTiming(0)},enabled=idle){Text("Zerar")};if(savedCalibration()!=null&&!hasCalibration())TextButton(onClick={restoreCalibration();saveProjectInfo()},enabled=idle){Text("Usar calibração salva")}}
         Text(if(hasCalibration())"Calibração do perfil ativa." else if(latencyMs!=0)"Ajuste manual ativo." else if(autoTakeTiming)"Sincronização automática solicitada." else "Sem compensação.",fontSize=11.sp)
         Text("Valor positivo adianta o take; negativo atrasa. Só afeta a posição de novas gravações, nunca reescreve o WAV. Limites do projeto são preservados.",fontSize=11.sp)
         Text("Loopback USB: conecte uma saída de linha a uma entrada de linha compatível, com ganho baixo, phantom power e monitoramento direto desligados. Não use saída amplificada nem entrada de microfone. Desconecte os fones durante o teste.",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
         Row(verticalAlignment=Alignment.CenterVertically){OutlinedButton(onClick={requestCalibration()},enabled=idle){Text("Calibrar loopback")};if(calibrating)TextButton(onClick={stopPlayer()}){Text("Cancelar")}}
         if(calibrationMessage.isNotBlank())Text(calibrationMessage,fontSize=11.sp)
         calibrationResult?.let{r->
          Text("Deslocamento mediano: "+String.format(java.util.Locale.ROOT,"%.2f ms",r.medianMs),fontWeight=FontWeight.Bold)
          Text("3 medidas · dispersão "+String.format(java.util.Locale.ROOT,"%.2f ms",r.spreadMs)+" · correlação mínima "+String.format(java.util.Locale.ROOT,"%.2f",r.minCorrelation),fontSize=11.sp)
          Text("Resultado mede o posicionamento do take no motor atual, não o round-trip físico isolado. Em zero, antecipação usa trim não destrutivo; o WAV original é mantido.",fontSize=11.sp)
          Button(onClick={applyCalibration()},enabled=idle){Text("Aplicar "+r.compensationMs+" ms")}
         }
        }
        OutlinedButton(onClick={page="Projetos"},enabled=idle){Text("Biblioteca de projetos")}
        OutlinedButton(onClick={page="Personalizar"}){Text("Personalização do aplicativo")}
       }
      }
      else->Column(Modifier.weight(1f).verticalScroll(rememberScrollState())){
       StudioSectionLabel("Personalização","Identidade EFG")
       Disclosure("Temas e cores",true){palettes.forEachIndexed{i,p->
        Row(Modifier.fillMaxWidth().clickable{paletteIndex=i;save()},verticalAlignment=Alignment.CenterVertically){
         RadioButton(paletteIndex==i,{paletteIndex=i;save()});Column(Modifier.weight(1f).padding(vertical=6.dp)){
          Text(p.name,fontWeight=if(paletteIndex==i)FontWeight.Bold else FontWeight.Normal,color=if(paletteIndex==i)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
          Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){(BrandThemes.all.getOrNull(i-5)?.swatches ?: listOf(p.bg,p.card,p.accent,p.fg)).forEach{hex->Box(Modifier.size(22.dp).background(Color(hex),RoundedCornerShape(4.dp)).border(1.dp,MaterialTheme.colorScheme.outline,RoundedCornerShape(4.dp)))}}
          BrandThemes.all.getOrNull(i-5)?.let{b->Text(b.description,fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
         }
        }
       }}
       Disclosure("Controles e feedback",false){Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Cliques táteis dos knobs");Text("Vibração breve nos pontos da escala, se o Android permitir.",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)};Switch(knobHaptics,{knobHaptics=it;prefs.edit().putBoolean("knobHaptics",it).apply()})};Text("Arraste verticalmente para ajuste contínuo. Frequências amplas usam escala logarítmica.",fontSize=11.sp)}
       Disclosure("Animações",false){listOf("Suave","Reduzida","Desligada").forEach{m->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(motion==m,{motion=m;save()});Text(m)}}}
       Disclosure("Atualizações",true){Text(updateLabel);OutlinedButton(onClick={updates.show()},enabled=idle){Text("Central de atualizações")};Text("Conexão usada somente para baixar versões. O estúdio funciona offline.")}
       Disclosure("Sobre",false){val version=remember{packageManager.getPackageInfo(packageName,0).versionName.orEmpty()};Text("EFG Studio $version · Projetos locais");Text("EFG Tune: insert vocal não destrutivo. Analisador de tom separado.")}
      }
     }
     if(page!="Projetos"){
      if(!dismissedStatus&&(busy||status.startsWith("Erro")||status.startsWith("Áudio:")))StudioNotice(status,busy){dismissedStatus=true}
      @Composable fun Transport(modifier:Modifier){StudioTransportDock(page=="Mix"||page=="Estúdio"&&rackDock,!busy&&!recording,!busy&&!recording,!busy&&(playing||recording||monitorOnly),!busy&&!recording&&!playing&&audio().isNotEmpty(),playing&&!busy,recording,
       {openMix()},{rewindTransport()},{requestRecord()},{stopTransport()},{preview()},{pauseTransport()},monitorRequested=monitor,monitorActive=monitoring,canMonitor=!busy,onMonitor={toggleMonitor()},modifier=modifier)}
      if(wide)Row(Modifier.fillMaxWidth().padding(bottom=2.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
       StudioMasterDock(peakFrame.master,playing||recording||monitorOnly,peakFrame.output?.alarm==true,Modifier.weight(.85f));Transport(Modifier.weight(1.15f))
      }else{StudioMasterDock(peakFrame.master,playing||recording||monitorOnly,peakFrame.output?.alarm==true);Transport(Modifier.fillMaxWidth())}
     }else if(!dismissedStatus&&(busy||status.startsWith("Erro")))StudioNotice(status,busy){dismissedStatus=true}
    }
    if(intro){Surface(Modifier.fillMaxSize().clickable{intro=false},color=MaterialTheme.colorScheme.background){Box(contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){WaveMark(Modifier.size(70.dp));Text("EFG Studio",fontSize=32.sp,fontWeight=FontWeight.Bold);Box(Modifier.width(220.dp).height(3.dp).background(MaterialTheme.colorScheme.outline)){Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(MaterialTheme.colorScheme.primary))};Text("RECORD · MIX · MASTER")}}}}
   }
  }
  floatingSlot?.let{(owner,sid)->
   val lane=MixRack.index(owner)?.let{rackLane(it)}?:lanes.firstOrNull{it.id==owner}
   val s=lane?.let{slots(it).firstOrNull{item->item.id==sid}}
   if(lane==null||s==null){LaunchedEffect(owner,sid){closeFloating()}}else key(owner,sid){
    Dialog(onDismissRequest={closeFloating()},properties=DialogProperties(usePlatformDefaultWidth=false,dismissOnClickOutside=false)){
     Surface(Modifier.fillMaxWidth(.97f).fillMaxHeight(.92f),shape=RoundedCornerShape(12.dp),color=theme.surfaceContainerLowest,border=androidx.compose.foundation.BorderStroke(1.dp,theme.primary.copy(alpha=.7f))){
      Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
       Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){Text(FxPresets.label(s),fontSize=16.sp,fontWeight=FontWeight.Bold,color=theme.primary);Text(lane.name,fontSize=11.sp,color=theme.onSurfaceVariant,maxLines=1)}
        TextButton(onClick={presetTarget=owner to s;presetName=""},enabled=canMix,contentPadding=PaddingValues(2.dp)){Text("Presets",fontSize=11.sp)}
        TextButton(onClick={editSlot(owner,sid){it.copy(enabled=!it.enabled)}},enabled=canMix,contentPadding=PaddingValues(2.dp)){Text(if(s.enabled)"ON" else "OFF",fontSize=11.sp)}
        TextButton(onClick={closeFloating()},contentPadding=PaddingValues(2.dp)){Text("×",fontSize=23.sp)}
       }
       HorizontalDivider()
       if(s.kind==Inserts.Kind.TUNE){
        TunePluginViewport(Modifier.weight(1f).fillMaxWidth()){PluginFaceTheme(s){PluginControls(lane,s,true,true)}}
       }else PluginViewport(Modifier.weight(1f).fillMaxWidth()){
        PluginFaceTheme(s){PluginControls(lane,s,true,true)}
       }
       Column(Modifier.fillMaxWidth()){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Mix slot "+(s.blend*100).roundToInt()+"%",fontSize=10.sp);Slider(s.blend.coerceIn(0f,1f),{v->editSlot(owner,sid){Inserts.intensity(it,v)}},enabled=canMix&&s.enabled,modifier=Modifier.weight(1f).height(30.dp))}
        var remove by remember{mutableStateOf(false)}
        Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.CenterEnd){Text("Remover plugin",Modifier.clickable(enabled=canMix){remove=true}.padding(5.dp),color=theme.error,fontSize=10.sp)}
        if(remove)AlertDialog(onDismissRequest={remove=false},title={Text("Remover "+FxPresets.label(s)+"?")},confirmButton={TextButton(onClick={editSlots(owner){all->all.filterNot{it.id==sid}};closeFloating()}){Text("Remover")}},dismissButton={TextButton(onClick={remove=false}){Text("Cancelar")}})
       }
       HorizontalDivider()
       val end=(lanes.maxOfOrNull{it.start+length(it)}?:0).div(48).coerceIn(1,(Wav.MAX_MS-1))
       var seeking by remember{mutableStateOf<Float?>(null)}
       Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(TimelineMath.clock((seeking?.toInt()?:cursor)),fontSize=11.sp,color=theme.primary);Text(returnPoint?.let{"Retorno "+TimelineMath.clock(it)}?:"Fixar retorno",Modifier.clickable(enabled=!busy&&!recording){toggleReturnPoint()}.padding(4.dp),fontSize=10.sp,color=if(returnPoint!=null)Color(0xFFFFCE70) else theme.primary);Text(TimelineMath.clock(end),fontSize=11.sp)}
       Slider((seeking?:cursor.toFloat()).coerceIn(0f,end.toFloat()),{seeking=it},enabled=!busy&&!recording,valueRange=0f..end.toFloat(),onValueChangeFinished={seeking?.let{seekTo(it.toInt())};seeking=null},modifier=Modifier.fillMaxWidth().height(30.dp))
       Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){
        TextButton(onClick={rewindTransport()},enabled=!busy&&!recording,contentPadding=PaddingValues(2.dp)){Text("|◀")}
        TextButton(onClick={seekTo((cursor-5000).coerceAtLeast(0))},enabled=!busy&&!recording,contentPadding=PaddingValues(2.dp)){Text("−5s")}
        TextButton(onClick={if(playing)pauseTransport()else preview()},enabled=!busy&&!recording&&(playing||audio().isNotEmpty()),contentPadding=PaddingValues(2.dp)){Text(if(playing)"Ⅱ" else "▶",fontSize=22.sp,color=theme.primary)}
        TextButton(onClick={stopTransport()},enabled=!busy&&(playing||recording||monitorOnly),contentPadding=PaddingValues(2.dp)){Text("■")}
        TextButton(onClick={seekTo((cursor+5000).coerceAtMost(end))},enabled=!busy&&!recording,contentPadding=PaddingValues(2.dp)){Text("+5s")}
       }
      }
     }
    }
   }
  }
  graphDraft?.let{d->TuneGraphDialog(d.lane.name,d.notes,d.duration,{graphDraft=null},{edits->applyTuneGraph(d,edits)})}
  incomingConnect?.let{uri->AlertDialog(onDismissRequest={incomingConnect=null},title={Text("Importar do LyricLab")},text={Text("Será criada uma nova cópia do projeto. O instrumental será verificado e a letra e marcações preservadas. Nenhum projeto existente será substituído.")},confirmButton={TextButton(onClick={importConnect(uri)},enabled=idle){Text("Importar nova cópia")}},dismissButton={TextButton(onClick={incomingConnect=null;incomingReceipt=null;returnProvider=null}){Text("Cancelar")}})}
  organizeEntry?.let{entry->OrganizeProjectDialog(entry,{organizeEntry=null},{next->updateLibraryEntry(next);organizeEntry=null})}
  chainPresetChannel?.let{channel->
   val state=rack.channel(channel)
   MixChainPresetDialog(channel,state,canMix,idle,{prefs.getString("mix-chain-presets-v1",null)},{raw->prefs.edit().putString("mix-chain-presets-v1",raw).commit()},{preset,append->
    if(!idle)false else runCatching{
     trace("chain_preset_apply","channel" to channel,"append" to append)
     val next=MixChainPresets.apply(rack,channel,preset,append)
     updateRack(next)
     rack==next
    }.getOrDefault(false)
   },{chainPresetChannel=null})
  }
  presetTarget?.let{(laneId,slot)->
   val key="fx-presets-"+slot.kind.name
   val customs=remember(key){mutableStateOf(prefs.getString(key,"[]")?:"[]")}
   val saved=runCatching{JSONArray(customs.value)}.getOrElse{JSONArray()}
   fun applyPreset(value:Inserts.Slot){trace("plugin_preset_apply","owner" to DiagnosticTrail.identifier(laneId),"slot" to DiagnosticTrail.identifier(slot.id),"kind" to slot.kind.name);editSlots(laneId){list->list.map{if(it.id==slot.id)FxPresets.apply(it,value)else it}};presetTarget=null}
   AlertDialog(onDismissRequest={presetTarget=null},title={Text("Presets · "+FxPresets.label(slot))},text={Column(Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState())){
    Text("De fábrica",fontWeight=FontWeight.Bold)
    FxPresets.forSlot(slot).forEach{p->TextButton(onClick={applyPreset(p.slot)},modifier=Modifier.fillMaxWidth()){Text(p.name)}}
    Text("Meus presets",fontWeight=FontWeight.Bold)
    for(i in 0 until saved.length()){val entry=saved.optJSONObject(i)?:continue;val value=decodeSlots(entry)?.firstOrNull()?:continue;TextButton(onClick={applyPreset(value)},modifier=Modifier.fillMaxWidth()){Text(entry.optString("name"))}}
    OutlinedTextField(presetName,{presetName=it.take(64)},label={Text("Nome do preset")},singleLine=true)
    Button(enabled=presetName.isNotBlank()&&(0 until saved.length()).none{saved.optJSONObject(it)?.optString("name")==presetName.trim()},onClick={val next=JSONArray(customs.value);next.put(JSONObject().put("name",presetName.trim()).put("inserts",encodeSlots(Lane("preset","Preset",inserts=listOf(slot)))));if(prefs.edit().putString(key,next.toString()).commit()){customs.value=next.toString();presetName=""}}){Text("Salvar preset atual")}
   }},confirmButton={TextButton(onClick={presetTarget=null}){Text("Fechar")}})
  }
  if(historyProject.isNotEmpty()){
   val id=historyProject;val entry=projects.firstOrNull{it.id==id}
   val versions=remember(id){ProjectRevisions.list(filesDir,id)}
   AlertDialog(onDismissRequest={historyProject=""},title={Text(entry?.name?:"Histórico")},text={Column(Modifier.fillMaxWidth().heightIn(max=360.dp).verticalScroll(rememberScrollState())){
    Button(onClick={switchProject(id);zoom=1f;page="Estúdio";historyProject=""},enabled=idle,modifier=Modifier.fillMaxWidth()){Text("Abrir versão atual")}
    if(versions.isEmpty())Text("Nenhum salvamento explícito ainda.",fontSize=12.sp)
    versions.forEach{v->val date=java.text.SimpleDateFormat("dd/MM/yyyy · HH:mm:ss",java.util.Locale.getDefault()).format(java.util.Date(v.created));TextButton(onClick={if(restoreRevision(id,v.file)){zoom=1f;page="Estúdio";historyProject=""}},enabled=idle,modifier=Modifier.fillMaxWidth()){Text(date+" · "+v.name)}}
    Text("Restaurar uma versão cria uma cópia de segurança do estado atual.",fontSize=11.sp)
   }},confirmButton={TextButton(onClick={historyProject=""}){Text("Fechar")}})
  }
  if(recoveryDialog)AlertDialog(onDismissRequest={recoveryDialog=false},title={Text("Takes recuperáveis")},text={Column(Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState())){
   if(recoveredTakes.isEmpty())Text("Nenhum take parcial recuperável.")
   recoveredTakes.forEachIndexed{i,e->TextButton(onClick={recoveryFile=e.file;recoveryDialog=false;recoveryExporter.launch("EFG-take-recuperado-"+(i+1)+".wav")},enabled=idle){Text("Take "+(i+1)+" · "+e.bits+" bits · "+String.format(java.util.Locale.ROOT,"%.1f s",e.frames/48000.0))}}
   Text("A recuperação cria um WAV separado. Importe-o manualmente na pista desejada.",fontSize=11.sp)
  }},confirmButton={TextButton(onClick={recoveryDialog=false}){Text("Fechar")}})
  if(exportName.isNotEmpty())AlertDialog(onDismissRequest={exportName=""},title={Text("Exportar WAV")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
   Text("Mix estéreo · 48 kHz · offline",fontSize=12.sp)
   RenderFormat.entries.forEach{format->Row(Modifier.fillMaxWidth().clickable{exportFormat=format},verticalAlignment=Alignment.CenterVertically){RadioButton(selected=exportFormat==format,onClick={exportFormat=format});Text(format.label)}}
   Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=exportDither&&exportFormat!=RenderFormat.FLOAT32,onCheckedChange={exportDither=it},enabled=exportFormat!=RenderFormat.FLOAT32);Text("Dither TPDF (opcional)")}
   Text(if(exportFormat==RenderFormat.FLOAT32)"Float32 preserva valores acima de 0 dBFS para edição externa; reduza o ganho antes de converter. Importação Float32 ainda não suportada." else "PCM inteiro limita picos acima de 0 dBFS. Dither adiciona ruído de quantização controlado somente na exportação.",fontSize=11.sp)
  }},confirmButton={TextButton(onClick={val name=exportName;exportName="";exporter.launch(name)},enabled=idle){Text("Exportar")}},dismissButton={TextButton(onClick={exportName=""}){Text("Cancelar")}})
  if(saveDialog)AlertDialog(onDismissRequest={saveDialog=false},title={Text("Salvar projeto / exportar")},text={Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedTextField(saveName,{saveName=it.take(64)},label={Text("Nome do projeto")},singleLine=true)
   Text("Salvar cria uma versão com data e hora. Exportação cria um arquivo de áudio separado.",fontSize=12.sp)
   Button(onClick={renameProject(saveName);if(saveRevision())saveDialog=false},enabled=idle&&saveName.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Salvar versão e continuar")}
   OutlinedButton(onClick={renameProject(saveName);saveDialog=false;stemsExporter.launch(saveName.trim().replace('/','_')+"-stems.zip")},enabled=idle&&lanes.any{it.frames>0}&&saveName.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Stems WAV secos · ZIP")}
   OutlinedButton(onClick={renameProject(saveName);saveDialog=false;processedStemsExporter.launch(saveName.trim().replace('/','_')+"-stems-fx.zip")},enabled=idle&&audio().isNotEmpty()&&saveName.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Stems processados · Float32 ZIP")}
   Text("Processados: contribuições dos buses ao Master, mais mix final. Pistas diretas ao Master são agrupadas; use canais separados para stems individuais.",fontSize=11.sp)
   OutlinedButton(onClick={renameProject(saveName);saveDialog=false;exportName=saveName.trim().replace('/','_')+".wav"},enabled=idle&&audio().isNotEmpty()&&saveName.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Exportar WAV · 48 kHz")}
  }},confirmButton={TextButton(onClick={renameProject(saveName);if(saveRevision()){saveDialog=false;leaveStudio()}},enabled=idle&&saveName.isNotBlank()){Text("Salvar e sair")}},dismissButton={TextButton(onClick={saveDialog=false}){Text("Cancelar")}})
  if(noiseLane.isNotEmpty()){
   val lane=lanes.firstOrNull{it.id==noiseLane}
   AlertDialog(onDismissRequest={noiseLane=""},title={Text("Redução de ruído")},text={Column{
    Text("Os primeiros 250 ms visíveis precisam conter somente ruído ambiente, sem voz ou música. Confirme pelo ouvido antes de aplicar.")
    Text("Intensidade: "+(noiseStrength*100).roundToInt()+"%")
    Slider(noiseStrength,{noiseStrength=it},valueRange=0f..1f)
    Text("Filtro espectral offline. Mantém duração e WAV original; Undo restaura.",fontSize=11.sp)
   }},confirmButton={TextButton(onClick={lane?.let{denoiseClip(it,noiseStrength)};noiseLane=""},enabled=idle&&lane!=null&&length(lane)>=ClipDenoise.PROFILE){Text("Confirmar e aplicar")}},dismissButton={TextButton(onClick={noiseLane=""}){Text("Cancelar")}})
  }
  if(fadeLane.isNotEmpty()){
   val lane=lanes.firstOrNull{it.id==fadeLane}
   val maxMs=((lane?.let{length(it)}?:1)/48f).coerceIn(1f,10000f)
   AlertDialog(onDismissRequest={fadeLane=""},title={Text("Fades do clipe")},text={Column{
    Text("Fade In · "+fadeInMs.roundToInt()+" ms")
    Slider(fadeInMs.coerceIn(0f,maxMs),{fadeInMs=it},valueRange=0f..maxMs)
    Text("Fade Out · "+fadeOutMs.roundToInt()+" ms")
    Slider(fadeOutMs.coerceIn(0f,maxMs),{fadeOutMs=it},valueRange=0f..maxMs)
    Text("Curva linear antes dos efeitos. O WAV original não é alterado.",fontSize=11.sp)
   }},confirmButton={TextButton(onClick={if(lane!=null&&idle)change(lane.id){it.copy(envelope=it.envelope.withIn(it.trimIn,length(it),fadeInMs.roundToInt()).withOut(it.frames-it.trimOut,length(it),fadeOutMs.roundToInt()))};fadeLane=""},enabled=idle&&lane!=null){Text("Aplicar")}},dismissButton={TextButton(onClick={fadeLane=""}){Text("Cancelar")}})
  }
  if(clipControl.isNotEmpty()){
   val lane=lanes.firstOrNull{it.id==controlLane}
   if(lane!=null)ClipParameterDialog(lane.name,lane.clipGainDb,lane.start/48f,(Wav.MAX_FRAMES-length(lane))/48f,canMix,{db,ms->
    if(canMix)change(lane.id){it.copy(clipGainDb=ClipGain.safe(db),start=if(idle)(ms.roundToInt()*48).coerceIn(0,Wav.MAX_FRAMES-length(it))else it.start)}
    clipControl=""
   },{clipControl=""},positionEnabled=idle,onGainChange={db->if(canMix)change(lane.id){it.copy(clipGainDb=ClipGain.safe(db))}})
  }
  if(projectDialog)AlertDialog(onDismissRequest={projectDialog=false},title={Text("Novo projeto")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
   OutlinedTextField(projectTitle,{projectTitle=it.take(64)},label={Text("Nome do projeto")},singleLine=true)
   Button(onClick={projectDialog=false;chooseNewBeat(projectTitle)},enabled=idle&&projectTitle.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Importar instrumental")}
   Text("Importa um áudio existente e analisa BPM e tom antes de abrir o projeto.",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
   OutlinedButton(onClick={newProject(projectTitle);zoom=1f;page="Estúdio";projectDialog=false},enabled=idle&&projectTitle.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Começar vazio")}
  }},confirmButton={TextButton(onClick={projectDialog=false}){Text("Cancelar")}})
  if(calibrationConfirm)AlertDialog(onDismissRequest={calibrationConfirm=false},title={Text("Confirmar loopback físico")},text={Text("Confirme que a saída de linha USB está conectada à entrada de linha compatível, ganho baixo, phantom power e monitoramento direto desligados, sem fones ou alto-falantes. O teste usa um sinal baixo por 4 segundos; não grava no projeto.")},confirmButton={TextButton(onClick={calibrationConfirm=false;startCalibration()}){Text("Iniciar teste")}},dismissButton={TextButton(onClick={calibrationConfirm=false}){Text("Cancelar")}})
  if(addDialog)AlertDialog(onDismissRequest={addDialog=false},title={Text(trackGroup?:"Adicionar pista")},text={Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())){
   if(trackGroup==null){TrackIdentity.studioGroups.keys.forEach{group->TextButton(onClick={trackGroup=group},modifier=Modifier.fillMaxWidth()){Row(verticalAlignment=Alignment.CenterVertically){StudioGlyph(when(group){"Vocal"->"mic";"Percussão"->"wave";"Instrumento"->"eq";else->"wave"},MaterialTheme.colorScheme.primary);Spacer(Modifier.width(8.dp));Text(group+"  ›")}}}}
   else{TextButton(onClick={trackGroup=null}){Text("‹ Categorias")};TrackIdentity.studioGroups[trackGroup].orEmpty().forEach{preset->TextButton(onClick={add(preset.name,preset.color,preset.icon);addDialog=false},modifier=Modifier.fillMaxWidth()){Row(verticalAlignment=Alignment.CenterVertically){StudioGlyph(if(preset.icon=="mic")"mic"else "wave",Color(preset.color));Spacer(Modifier.width(8.dp));Text(preset.name);Spacer(Modifier.weight(1f));Text("+")}}};if(trackGroup=="Beat / Áudio")TextButton(onClick={addDialog=false;directBeatPicker.launch(arrayOf("audio/*","application/octet-stream"))}){Text("Importar beat")}}
  }},confirmButton={TextButton(onClick={addDialog=false}){Text("Fechar")}})
  if(tempoDialog){val value=tempoText.replace(',','.').toDoubleOrNull()?.takeIf{it.isFinite()&&it in 20.0..300.0}
   AlertDialog(onDismissRequest={tempoDialog=false},title={Text("BPM")},text={Column{OutlinedTextField(tempoText,{tempoText=it.take(8)},singleLine=true,isError=value==null);Row(Modifier.horizontalScroll(rememberScrollState())){listOf(80,90,100,120,140,150).forEach{v->TextButton(onClick={tempoText=v.toString()}){Text(v.toString())}}}}},confirmButton={TextButton(enabled=value!=null&&canMix,onClick={value?.let{exactBpm=it;bpm=it.roundToInt();saveProjectInfo();live?.snapshot=liveSnapshot()};tempoDialog=false}){Text("Aplicar")}},dismissButton={TextButton(onClick={tempoDialog=false}){Text("Cancelar")}})
  }
  if(keyDialog)AlertDialog(onDismissRequest={keyDialog=false},title={Text("Tonalidade")},text={Column(Modifier.heightIn(max=300.dp).verticalScroll(rememberScrollState())){TextButton(onClick={songKey="Não definida";saveProjectInfo();live?.snapshot=liveSnapshot();keyDialog=false}){Text("Não definida")};listOf("C","C♯","D","E♭","E","F","F♯","G","A♭","A","B♭","B").forEach{k->Row{listOf("maior","menor").forEach{mode->TextButton(onClick={songKey="$k $mode";saveProjectInfo();live?.snapshot=liveSnapshot();keyDialog=false},modifier=Modifier.weight(1f)){Text("$k $mode")}}}}}},confirmButton={TextButton(onClick={keyDialog=false}){Text("Fechar")}})
  automationChannel?.let{i->MixAutomationDialog(rack.channel(i),cursor,{automationChannel=null}){channel->if(idle)updateRack(rack.edit(i){channel});automationChannel=null}}
  if(removeTrackId.isNotEmpty())AlertDialog(onDismissRequest={removeTrackId=""},title={Text("Excluir pista?")},text={Text("A pista será retirada do projeto; os arquivos WAV originais continuam armazenados.")},confirmButton={TextButton(enabled=idle,onClick={val ids=lanes.filter{it.trackId==removeTrackId}.map{it.id}.toSet();lanes.removeAll{it.id in ids};rack=rack.copy(assignments=rack.assignments-ids);for(i in lanes.indices)if(lanes[i].sidechain in ids)lanes[i]=lanes[i].copy(sidechain="");if(selected in ids)selected=lanes.firstOrNull()?.id.orEmpty();if(clipSelected in ids)clipSelected="";save();removeTrackId=""}){Text("Excluir")}},dismissButton={TextButton(onClick={removeTrackId=""}){Text("Cancelar")}})
  if(removeClipId.isNotEmpty())AlertDialog(onDismissRequest={removeClipId=""},title={Text("Remover clipe?")},text={Text("O arquivo WAV original permanece salvo, mas o clipe será removido da sessão.")},confirmButton={TextButton(onClick={lanes.firstOrNull{it.id==removeClipId}?.let{removeClip(it)};clipSelected="";removeClipId=""}){Text("Remover")}},dismissButton={TextButton(onClick={removeClipId=""}){Text("Cancelar")}})
  if(rename.isNotEmpty())AlertDialog(onDismissRequest={rename=""},title={Text("Nome da pista")},text={OutlinedTextField(title,{title=it},singleLine=true)},confirmButton={TextButton(onClick={if(title.isNotBlank())change(rename){it.copy(name=title.take(48))};rename=""}){Text("Salvar")}},dismissButton={TextButton(onClick={rename=""}){Text("Cancelar")}})
 }
 @Composable private fun FxSlider(name:String,value:Float,range:ClosedFloatingPointRange<Float>,unit:String,active:Boolean,onChange:(Float)->Unit){
  FxKnob(name,value.coerceIn(range.start,range.endInclusive),range,unit,canMix&&active,onChange)
 }
 @Composable private fun Disclosure(title:String,initial:Boolean,body:@Composable ()->Unit){
  var open by remember(title){mutableStateOf(false)}
  Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface,contentColor=MaterialTheme.colorScheme.onSurface),shape=RoundedCornerShape(8.dp),border=androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.outline)){
   Column(Modifier.fillMaxWidth()){
    Row(Modifier.fillMaxWidth().clickable{open=!open}.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
     Text(title,fontWeight=FontWeight.Medium,modifier=Modifier.weight(1f),color=MaterialTheme.colorScheme.onSurface);Text(if(open)"⌃" else "⌄",color=MaterialTheme.colorScheme.primary)
    }
    if(motion=="Suave"){AnimatedVisibility(open){Column(Modifier.padding(horizontal=12.dp,vertical=6.dp)){body()}}}
    else if(open){Column(Modifier.padding(horizontal=12.dp,vertical=6.dp)){body()}}
   }
  }
 }

 override fun onStart(){super.onStart();activityVisible=true}
 override fun onResume(){super.onResume();live?.let{if(playing)cursor=it.positionMs};refreshDevices();usbPollHandler.removeCallbacks(usbPoll);usbPollHandler.post(usbPoll);if(::updates.isInitialized)updates.resume()}
 override fun onPause(){usbPollHandler.removeCallbacks(usbPoll);if(::updates.isInitialized)updates.pause();super.onPause()}
 override fun onStop(){activityVisible=false;epoch++;capture=false
  val token=backgroundPlaybackToken
  if(playing&&!recording&&!monitorOnly&&monitorLane.isEmpty()&&token!=null&&BackgroundPlaybackService.owns(token)){
   live?.let{cursor=it.positionMs};diagnostics.event("background_playback","session" to token,"position_ms" to cursor)
  }else stopPlayer()
  saveProgress();super.onStop()
 }
 override fun onDestroy(){usbPollHandler.removeCallbacks(usbPoll);audioManager.unregisterAudioDeviceCallback(deviceCallback);if(::updates.isInitialized)updates.close();closed=true;capture=false;stopPlayer();backgroundPlaybackToken?.let{BackgroundPlaybackService.end(this,it)};backgroundPlaybackToken=null;super.onDestroy()}
}
