package com.efg.studio

import android.media.*
import android.os.Process
import java.io.*
import kotlin.math.*
import kotlin.concurrent.thread
import java.util.concurrent.atomic.AtomicInteger

/** Streaming prototype. Transport owns one worker; never reads Compose state from it. */
class LiveSession(private val clips:List<Clip>,private val startFrame:Int,private val micId:String?,
 private val take:File?,initial:LiveDsp.Snapshot,private val preferredIn:AudioDeviceInfo?,private val preferredOut:AudioDeviceInfo?,private val requestedBuffer:Int=0,private val captureMode:CaptureQuality.Mode=CaptureQuality.Mode.MIC,private val rawSupported:Boolean=false,private val sessionLimit:Int?=null,private val backend:AudioBackend=AudioBackend.STANDARD,private val clickBpm:Int=0,private val clickExactBpm:Double=clickBpm.toDouble(),private val clickMeter:Int=4,private val clickOffset:Double=0.0,private val capture24:Boolean=false,private val monitorPlayback:Boolean=false,private val done:(Result)->Unit){
 data class Clip(val id:String,val file:File,val start:Int,val trimIn:Int,val trimOut:Int,val clipGainDb:Float=0f,val envelope:ClipEnvelope=ClipEnvelope())
 data class Result(val frames:Int,val error:String?,val quality:CaptureQuality.Stats=CaptureQuality.Stats(),val source:CaptureQuality.Mode?=null,val xruns:Int=0,val timestampOffset:Int?=null)
 data class AnalysisFrame(val lane:String,val slot:String,val preL:FloatArray,val preR:FloatArray,val postL:FloatArray,val postR:FloatArray,val reduction:Map<String,Float>,val tuneReading:TuneInsert.Reading?=null)
 @Volatile var analysisLane=""
 @Volatile var analysisSlot=""
 @Volatile var analysisFrame:AnalysisFrame?=null;private set
 @Volatile var rackMeters:List<MixRack.Meter> = emptyList();private set
 @Volatile var peakFrame=PeakMeter.Frame();private set
 @Volatile var actualBuffer:AudioBufferConfig.Actual?=null;private set
 @Volatile var actualCapture:CaptureQuality.Mode?=null;private set
 @Volatile var actualBackend:AudioBackend=backend;private set
 @Volatile var backendFallback:String?=null;private set
 @Volatile var actualBits:Int?=null;private set
 @Volatile var quality=CaptureQuality.Stats();private set
 /** PCM actually submitted to the output; independent of microphone statistics. */
 @Volatile var renderedQuality=CaptureQuality.Stats();private set
 @Volatile var worstWorkPositionMs:Int?=null;private set
 @Volatile var actualInputType:Int?=null;private set
 @Volatile var inputRouteVerified=false;private set
 @Volatile var outputRouteVerified=false;private set
 @Volatile var recordingConfiguration:String?=null;private set
 @Volatile var acceptedDryFrames=0L;private set
 @Volatile var captureQueuePeak:Int?=null;private set
 @Volatile var clockDriftPpm:Double?=null;private set
 @Volatile var inputClockRateHz:Double?=null;private set
 @Volatile var outputClockRateHz:Double?=null;private set
 @Volatile var pluginProfile:String?=null;private set
 @Volatile var outputPrecision:String?=null;private set
 @Volatile var outputFormatFallback:String?=null;private set
 @Volatile var pcmPayloadVerified:Boolean?=null;private set
 @Volatile var pcmPayloadSha256:String?=null;private set
 @Volatile var thermalStatus:Int=0
 @Volatile var advertisedInputRates:String?=null;private set
 @Volatile var advertisedOutputRates:String?=null;private set
 @Volatile var actualOutputType:Int?=null;private set
 data class CacheStats(val fills:Long=0,val diskBytes:Long=0,val requestedBytes:Long=0,val readNs:Long=0,val maxReadNs:Long=0,val prefetchHits:Long=0,val synchronousFills:Long=0)
 @Volatile var cacheStats=CacheStats();private set
 @Volatile var actualInput:String?=null;private set
 @Volatile var actualOutput:String?=null;private set
 private val fixedSnapshot=initial
 @Volatile var snapshot=initial
 @Volatile private var stopping=false
 private val seekRequest=AtomicInteger(-1)
 fun seek(ms:Int){if(take==null&&!stopping)seekRequest.set(ms.coerceIn(0,(Wav.MAX_MS-1))*48)}
 @Volatile var positionMs=startFrame/48;private set
 @Volatile var inputPeak=0f;private set
 @Volatile var outputPeak=0f;private set
 @Volatile var monitorActive=false;private set
 @Volatile var livePitchEnabled=false
 @Volatile internal var livePitch:LivePitchTracker.Reading?=null;private set
 @Volatile var underruns=0;private set
 fun stop(){stopping=true}
 fun start(){thread(name="EFG-live"){run()}}
 private fun safeRoute(out:AudioTrack):Boolean{
  return when(out.routedDevice?.type){
   AudioDeviceInfo.TYPE_WIRED_HEADSET,AudioDeviceInfo.TYPE_WIRED_HEADPHONES,AudioDeviceInfo.TYPE_USB_HEADSET,AudioDeviceInfo.TYPE_USB_DEVICE -> true
   else -> false
  }
 }
 @Suppress("MissingPermission")
 private fun run(){
  val block=AudioBufferConfig.block(requestedBuffer)
  val ids=clips.map{it.id}+listOfNotNull(micId)
  val micIndex=if(micId==null)-1 else ids.lastIndex
  val files=ArrayList<RandomAccessFile>()
  val prefetch=java.util.concurrent.Executors.newSingleThreadExecutor{r->Thread(r,"EFG-pcm-prefetch").apply{isDaemon=true}}
  val captureEffects=mutableListOf<android.media.audiofx.AudioEffect>()
  var output:AudioTrack?=null;var input:AudioRecord?=null;var native:OboeIo?=null;var dry:DryTakeWriter?=null;var pump:CaptureReadPump?=null
  var captured=0;var error:String?=null
  var floatOutput=false;val producerFirst=java.util.concurrent.atomic.AtomicLong(-1L)
  var readFrames=0L;var firstSavedInputFrame=-1L;val offsets=ArrayList<Int>(9);var lastTimestampCheck=0L;val nativeClock=TakeTiming.ClockDiagnostics();val drift=TakeTiming.DriftDiagnostics();val inputClock=TakeTiming.RateDiagnostics();val outputClock=TakeTiming.RateDiagnostics()
  val bits=if(capture24&&micId!=null)24 else 16
  val inputEncoding=if(bits==24)AudioFormat.ENCODING_PCM_FLOAT else AudioFormat.ENCODING_PCM_16BIT
  val diagnostic=CaptureQuality.Meter()
  val renderedDiagnostic=CaptureQuality.Meter()
  var worstWorkNs=0L
  val pitchTracker=LivePitchTracker();var tracking=false
  var ownedMixer:LiveDsp.Mixer?=null
  try{
   Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
   val profiler=PluginWorkProfiler();PluginWorkProfiler.current.set(profiler)
   val infos=clips.map{Wav.info(it.file)}
   val lengths=clips.indices.map{Wav.clipLength(infos[it].frames,clips[it].trimIn,clips[it].trimOut)}
   clips.forEach{files.add(RandomAccessFile(it.file,"r"))}
   val clipGains=clips.map{ClipGain.linear(it.clipGainDb)}
   val readers=infos.mapIndexed{i,info->PcmReadWindow(files[i],info.offset,info.offset+info.frames.toLong()*info.frameBytes,PcmReadWindow.capacityFor(infos.size),prefetch)}
   val end=sessionLimit?.coerceIn(1,Wav.MAX_FRAMES)?:if(micId!=null&&!monitorPlayback)Wav.MAX_FRAMES else ((clips.indices.maxOfOrNull{clips[it].start+lengths[it]}?:startFrame)+max(snapshot.channels.values.maxOfOrNull{FxSuite.tailFrames(it.inserts)}?:0,snapshot.rack.tailFrames())+snapshot.rack.channels.sumOf{FxSuite.tuneTail(it.inserts)}).coerceAtMost(Wav.MAX_FRAMES)
   require(startFrame in 0..Wav.MAX_FRAMES)
   // Allocate mixer/plugin state before either output or microphone starts.
   var dsp=LiveDsp.Mixer(ids,block).also{ownedMixer=it;it.prewarm(snapshot,micIndex)}
   if(take!=null&&micId!=null)dry=DryTakeWriter(take,bits,block)
   if(backend==AudioBackend.OBOE){
    try{native=OboeIo(preferredIn,preferredOut,micId!=null,requestedBuffer,captureMode,rawSupported,bits==24)}catch(e:Exception){
     // No audio has been written yet: retry with the same explicit routes and format.
     backendFallback=e.message?:"Oboe indisponível";actualBackend=AudioBackend.STANDARD
    }
   }
   if(native!=null){
    actualOutput=preferredOut?.let{AudioRoutes.label(it)};actualInput=preferredIn?.let{AudioRoutes.label(it)}
    floatOutput=true;outputPrecision="FLOAT32"
    if(micId!=null){
     actualCapture=captureMode;actualBits=bits
     // Native open verifies client format, rate and channel count. HAL format/effects are unknown.
     recordingConfiguration=org.json.JSONObject().put("backend","OBOE").put("client_rate",Wav.RATE).put("client_encoding",inputEncoding).put("client_channels",1).put("device_encoding",org.json.JSONObject.NULL).put("device_rate",org.json.JSONObject.NULL).put("device_channels",org.json.JSONObject.NULL).put("device_effects",org.json.JSONObject.NULL).put("source_requested",captureMode.name).put("physical_resolution_verified",false).toString()
    }
   }else{
   fun openTrack(encoding:Int):AudioTrack{
    val outMin=AudioTrack.getMinBufferSize(Wav.RATE,AudioFormat.CHANNEL_OUT_STEREO,encoding)
    require(outMin>0){"Formato de saída indisponível"}
    val candidate=AudioTrack.Builder()
     .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
     .setAudioFormat(AudioFormat.Builder().setSampleRate(Wav.RATE).setEncoding(encoding).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
     .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(AudioBufferConfig.allocationBytes(requestedBuffer,outMin,2,if(encoding==AudioFormat.ENCODING_PCM_FLOAT)4 else 2))
     .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY).build()
    if(candidate.state!=AudioTrack.STATE_INITIALIZED||candidate.audioFormat!=encoding||candidate.sampleRate!=Wav.RATE||candidate.channelCount!=2){candidate.release();error("Formato real de saída divergente")}
    return candidate
   }
   val track=try{openTrack(AudioFormat.ENCODING_PCM_FLOAT).also{floatOutput=true}}catch(e:Exception){
    outputFormatFallback=e.javaClass.simpleName;openTrack(AudioFormat.ENCODING_PCM_16BIT)
   }
   output=track;outputPrecision=if(floatOutput)"FLOAT32"else "PCM16"
   if(preferredOut!=null)check(track.setPreferredDevice(preferredOut)){"Android recusou a saída solicitada"}
   if(requestedBuffer!=0)track.setBufferSizeInFrames(AudioBufferConfig.requested(requestedBuffer))
   if(micId!=null){
    val min=AudioRecord.getMinBufferSize(Wav.RATE,AudioFormat.CHANNEL_IN_MONO,inputEncoding)
    require(min>0){"Microfone indisponível"}
    var failure:Exception?=null
    for(mode in CaptureQuality.candidates(captureMode,rawSupported)){
     val source=when(mode){CaptureQuality.Mode.MIC->MediaRecorder.AudioSource.MIC;CaptureQuality.Mode.RAW->MediaRecorder.AudioSource.UNPROCESSED;CaptureQuality.Mode.VOICE->MediaRecorder.AudioSource.VOICE_RECOGNITION}
     var candidate:AudioRecord?=null
     try{
      val rec=AudioRecord(source,Wav.RATE,AudioFormat.CHANNEL_IN_MONO,inputEncoding,maxOf(min,AudioBufferConfig.requested(requestedBuffer)*(if(bits==24)4 else 2)))
      candidate=rec;check(rec.state==AudioRecord.STATE_INITIALIZED&&rec.audioFormat==inputEncoding&&rec.sampleRate==Wav.RATE&&rec.channelCount==1){"Formato/taxa/canal de captura não inicializou"}
      input=rec;actualCapture=mode;actualBits=bits;break
     }catch(e:Exception){failure=e;candidate?.release()}
    }
    val rec=input?:throw IllegalStateException("Fonte de captura solicitada indisponível; MIC compatibilidade só por seleção manual.",failure)
    if(preferredIn!=null)check(rec.setPreferredDevice(preferredIn)){"Android recusou a entrada solicitada"}
    // All Android Standard routes are music inputs, not only USB. Never intentionally retain speech DSP.
    // The HAL may still contain hidden processing; this only handles exposed session effects.
    val session=rec.audioSessionId
    fun disable(name:String,factory:()->android.media.audiofx.AudioEffect?){
     val effect=runCatching{factory()}.getOrNull()?:return
     captureEffects.add(effect)
     runCatching{effect.setEnabled(false)}
     val active=runCatching{effect.enabled}.getOrNull()
     check(active!=true){"Processamento de entrada ativo ($name); gravação interrompida para preservar o take cru."}
    }
    disable("AGC"){android.media.audiofx.AutomaticGainControl.create(session)}
    disable("NS"){android.media.audiofx.NoiseSuppressor.create(session)}
    disable("AEC"){android.media.audiofx.AcousticEchoCanceler.create(session)}
    rec.startRecording();check(rec.recordingState==AudioRecord.RECORDSTATE_RECORDING){"Microfone não iniciou"}
   }
   }
   val track=output
   val oboe=native
   val click=if(clickBpm in 20..300&&sessionLimit==null)MusicalGrid.Click(clickBpm,clickExactBpm,clickMeter,clickOffset)else null
   val micPeaks=PeakMeter.Accumulator(rawInput=true)
   val left=Array(ids.size){FloatArray(block)};val right=Array(ids.size){FloatArray(block)}
   val raw=ByteArray(block*6);val rawMic=ByteArray(block*(bits/8));val mic=ShortArray(block);val floatMic=FloatArray(block);val mixed=ShortArray(block*2);val floatMixed=FloatArray(block*2)
   val tap=FloatArray(TuneOutputMeter.FRAMES);val preL=FloatArray(tap.size);val preR=FloatArray(tap.size);val postL=FloatArray(tap.size);val postR=FloatArray(tap.size);var tapOffset=0;var tapLane="";var tapSlot=""
   var position=startFrame;var origin=startFrame;var writtenFrames=0L;var headBase=0L
   track?.play()
   if(sessionLimit==null&&(input!=null||oboe!=null&&take!=null&&micId!=null)){
    val rec=input
    val writer=dry
    val producerPcm=ByteArray(block*(bits/8))
    var sourcePosition=0L;var unknownRoute=0
    pump=CaptureReadPump(block,bits==24,readSource={shorts,floats,count->
     val requested=if(writer!=null)minOf(count,(end-startFrame-acceptedDryFrames).coerceAtLeast(0L).toInt())else count
     if(requested<=0||stopping)0 else {
      val n=if(oboe!=null){if(bits==24)oboe.readFloat(floats,requested)else oboe.read(shorts,requested)}else if(bits==24)rec!!.read(floats,0,requested,AudioRecord.READ_BLOCKING)else rec!!.read(shorts,0,requested,AudioRecord.READ_BLOCKING)
      if(n<=0)n else {
       val first=sourcePosition;sourcePosition+=n
       val routed=if(oboe!=null)preferredIn else rec?.routedDevice
       if(preferredIn!=null&&routed!=null)check(routed.id==preferredIn.id){"Rota de entrada mudou durante captura"}
       if(preferredIn!=null&&routed==null){check(++unknownRoute<40){"Entrada não confirmada"};0}
       else if(stopping)0 else {
        unknownRoute=0
        if(writer!=null){
         for(j in 0 until n){val v=if(bits==24)floats[j].also{check(it.isFinite()){"PCM Float inválido"}}.coerceIn(-1f,1f)*32768f else shorts[j].toFloat();PcmSamples.write(producerPcm,j*(bits/8),v,bits)}
         writer.offer(producerPcm,n)
         producerFirst.compareAndSet(-1L,first);acceptedDryFrames+=n
        }
        n
       }
      }
     }
    },beforeRead={Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)},threadName=if(oboe!=null)"EFG-oboe-capture"else "EFG-standard-capture")
   }
   fun head():Long=oboe?.head()?:((track!!.playbackHeadPosition.toLong()) and 0xffffffffL)
   fun reportBuffer(queued:Long?){
    if(oboe!=null){val v=oboe.info();underruns=v[5];actualBuffer=AudioBufferConfig.Actual(requestedBuffer,block,v[0].takeIf{it>=0},v[1],v[2],v[3],v[4]==1,v[6].takeIf{it in 0..v[7]},v[8].takeIf{it>=0},v[9],v[10].takeIf{it>=0},nativeClock.estimate().takeIf{v[5]==0},nativeClock.spread().takeIf{v[5]==0},v[11].takeIf{it>=0},v[12])}
    else {val t=track!!;underruns=t.underrunCount;actualBuffer=AudioBufferConfig.Actual(requestedBuffer,block,input?.bufferSizeInFrames,t.bufferSizeInFrames,t.bufferCapacityInFrames,t.sampleRate,t.performanceMode==AudioTrack.PERFORMANCE_MODE_LOW_LATENCY,queued?.takeIf{it in 0..t.bufferCapacityInFrames.toLong()}?.toInt(),outputXruns=t.underrunCount)}
   }
   headBase=head()
   reportBuffer(null)
   var routeChecks=0;var inputChecks=0;var meterTick=0;var peakFrames=0;var hadSafeMonitor=false;var readTimeouts=0
   while(!stopping){
    val seek=seekRequest.getAndSet(-1)
    if(seek>=0&&take==null){if(oboe!=null)oboe.seek()else{track!!.pause();track.flush()};position=seek.coerceIn(0,(end-1).coerceAtLeast(0));origin=position;positionMs=position/48;dsp.close();dsp=LiveDsp.Mixer(ids,block).also{ownedMixer=it};peakFrames=0;peakFrame=PeakMeter.Frame();tapOffset=0;analysisFrame=null;writtenFrames=0;headBase=head();track?.play()}
    if(position>=end)break
    var n=min(block,end-position)
    val rec=input
    var workStart=System.nanoTime()
    if(rec!=null||oboe!=null&&micId!=null){
     val read=if(pump!=null)pump!!.read(mic,floatMic,n)else if(oboe!=null){if(bits==24)oboe.readFloat(floatMic,n)else oboe.read(mic,n)}else if(bits==24)rec!!.read(floatMic,0,n,AudioRecord.READ_BLOCKING)else rec!!.read(mic,0,n,AudioRecord.READ_BLOCKING)
     check(read>=0){"Captura interrompida: $read"};if(read==0){check(++readTimeouts<20){"Entrada sem resposta"};continue};readTimeouts=0;n=read;readFrames+=n;workStart=System.nanoTime()
     val routed=if(oboe!=null)preferredIn else rec?.routedDevice;actualInput=routed?.let{AudioRoutes.label(it)};actualInputType=routed?.type
     if(preferredIn!=null){check(routed?.id==preferredIn.id || (routed==null&&inputChecks<40)){"Entrada solicitada não é a rota real; captura interrompida"}}
     var peak=0f
     for(j in 0 until n){val v=if(bits==24)floatMic[j].also{check(it.isFinite()){"PCM Float inválido; captura interrompida sem substituir amostras por silêncio"}}.coerceIn(-1f,1f)*32768f else mic[j].toFloat();floatMic[j]=v;PcmSamples.write(rawMic,j*(bits/8),v,bits);peak=max(peak,abs(v))}
     if(preferredIn!=null&&routed==null){if(pump!=null&&dry!=null)error("Rota não confirmada após captura; take parcial preservado");inputChecks++;check(inputChecks<40){"Entrada não confirmada"};continue}
     // Native read validates the actual AAudio device IDs before returning PCM.
     inputRouteVerified=routed!=null
     if(advertisedInputRates==null&&routed!=null)advertisedInputRates=routed.sampleRates.joinToString(",").ifEmpty{"unspecified"}
     if(android.os.Build.VERSION.SDK_INT>=29&&rec!=null&&(recordingConfiguration==null||meterTick==0)){
      recordingConfiguration=runCatching{rec.activeRecordingConfiguration?.let{cfg->
       org.json.JSONObject().put("client_rate",cfg.clientFormat.sampleRate).put("device_rate",cfg.format.sampleRate).put("client_encoding",cfg.clientFormat.encoding).put("device_encoding",cfg.format.encoding).put("client_channels",cfg.clientFormat.channelCount).put("device_channels",cfg.format.channelCount).put("device_type",cfg.audioDevice?.type?:org.json.JSONObject.NULL).put("client_silenced",cfg.isClientSilenced).put("client_effects",org.json.JSONArray(cfg.clientEffects.map{it.type.toString()})).put("device_effects",org.json.JSONArray(cfg.effects.map{it.type.toString()})).toString()
      }}.getOrNull()
     }
     for(j in 0 until n){val v=floatMic[j];micPeaks.add(v,v)}
     if(bits==24)diagnostic.captureFloat(floatMic,n)else diagnostic.capture(mic,n)
     if(livePitchEnabled&&sessionLimit==null){if(!tracking){pitchTracker.reset();tracking=true};pitchTracker.push(floatMic,n);livePitch=pitchTracker.reading}else if(tracking){pitchTracker.reset();tracking=false;livePitch=null}
     if(dry!=null){if(pump!=null){if(firstSavedInputFrame<0)firstSavedInputFrame=producerFirst.get()}else{if(firstSavedInputFrame<0)firstSavedInputFrame=readFrames-n;dry.offer(rawMic,n);acceptedDryFrames+=n;captured+=n}};inputPeak=peak/32768f
    }
    val state=if(sessionLimit!=null)fixedSnapshot else snapshot
    for(i in ids.indices){left[i].fill(0f,0,n);right[i].fill(0f,0,n)}
    for(i in clips.indices){
     val c=clips[i];val info=infos[i];val control=state.channels[c.id];val gain=control?.clipGainDb?.let{ClipGain.linear(it)}?:clipGains[i];val envelope=control?.clipEnvelope?:c.envelope;val begin=max(position,c.start);val finish=min(position+n,c.start+lengths[i]);val count=finish-begin
     if(count<=0)continue
     readers[i].read(info.offset+(begin-c.start+c.trimIn).toLong()*info.frameBytes,raw,count*info.frameBytes)
     fun sample(k:Int)=PcmSamples.read(raw,k,info.bits)
     for(j in 0 until count){val k=begin-position+j;val p=j*info.frameBytes;val g=gain*envelope.gainAt(begin-c.start+c.trimIn+j);left[i][k]=sample(p)*g;right[i][k]=if(info.channels==2)sample(p+info.sampleBytes)*g else left[i][k]}
    }
    if(micIndex>=0)for(j in 0 until n){left[micIndex][j]=floatMic[j];right[micIndex][j]=floatMic[j]}
    val routedOut=if(oboe!=null)preferredOut else track?.routedDevice;actualOutput=routedOut?.let{AudioRoutes.label(it)};actualOutputType=routedOut?.type
    if(advertisedOutputRates==null&&routedOut!=null)advertisedOutputRates=routedOut.sampleRates.joinToString(",").ifEmpty{"unspecified"}
    if(preferredOut!=null){check(routedOut?.id==preferredOut.id || (routedOut==null&&routeChecks<40)){"Saída solicitada não é a rota real; sessão interrompida"}}
    routeChecks++
    val safe=if(oboe!=null)preferredOut!=null else safeRoute(track!!)
    val listenOnly=micId!=null&&take==null&&!monitorPlayback
    if(hadSafeMonitor&&!safe&&state.monitor&&listenOnly)throw IllegalStateException("Saída de monitoramento desconectada; áudio interrompido por segurança")
    monitorActive=micIndex>=0&&state.monitor&&safe
    if(monitorActive)hadSafeMonitor=true
    if(listenOnly&&!safe&&routeChecks>=40)throw IllegalStateException("Conecte fones com fio ou saída USB para monitorar; alto-falante/Bluetooth não permitido")
    val suppressAnalysis=thermalStatus>=3
    val requestedSlot=if(suppressAnalysis)""else analysisSlot
    dsp.requestedSlot=requestedSlot
    dsp.requestedTap=if(suppressAnalysis)""else analysisLane
    outputPeak=dsp.render(left,right,n,state,micIndex,monitorActive,mixed,if(floatOutput)floatMixed else null,timelineFrame=position)
    peakFrames+=n
    if(peakFrames>=3072){peakFrame=dsp.peakFrame(if(micIndex>=0)micPeaks.read()else null);peakFrames=0}
    if(++meterTick>=max(1,3072/block)){rackMeters=dsp.rackMeters();meterTick=0}
    val requested=if(suppressAnalysis)""else analysisLane
    if(requested!=tapLane||requestedSlot!=tapSlot){tapLane=requested;tapSlot=requestedSlot;tapOffset=0;analysisFrame=null}
    if(tapLane.isNotEmpty()){
     val takeCount=min(n,tap.size-tapOffset)
     if(dsp.copyStereoTap(tapLane,preL,preR,postL,postR,tapOffset,takeCount)){tapOffset+=takeCount;if(tapOffset==tap.size){analysisFrame=AnalysisFrame(tapLane,tapSlot,preL.copyOf(),preR.copyOf(),postL.copyOf(),postR.copyOf(),(MixRack.index(tapLane)?.let{state.rack.channel(it).inserts}?:state.channels[tapLane]?.inserts.orEmpty()).filter{it.enabled}.flatMap{s->listOf(s.id to dsp.gainReduction(tapLane,s.id))+(if(s.kind==Inserts.Kind.MULTI_EQ)s.bands.filter{it.enabled&&it.dynamic}.map{b->val key=s.id+"/"+b.id;key to dsp.gainReduction(tapLane,key)}else if(s.kind==Inserts.Kind.MULTIBAND)(0..2).map{k->val key=s.id+"/"+k;key to dsp.gainReduction(tapLane,key)}else emptyList())}.toMap(),dsp.tuneReading(tapLane,tapSlot));tapOffset=0}}
    }
    if(click!=null&&!listenOnly&&(micId==null||safe)){if(floatOutput)click.mixFloat(floatMixed,n,position)else click.mix(mixed,n,position)}
    if((preferredOut!=null&&routedOut==null)||(listenOnly&&!monitorActive)){mixed.fill(0,0,n*2);if(floatOutput)floatMixed.fill(0f,0,n*2)}
    if(floatOutput)LiveOutputPrecision.normalize(floatMixed,n*2)
    val workNs=System.nanoTime()-workStart
    diagnostic.work(workNs,n)
    if(workNs>worstWorkNs){worstWorkNs=workNs;worstWorkPositionMs=position/48}
    var sent=0;var writeTimeouts=0
    while(sent<n*2&&!stopping){
     val k=if(oboe!=null)oboe.writeFloat(floatMixed,sent,n*2-sent)else if(floatOutput)track!!.write(floatMixed,sent,n*2-sent,AudioTrack.WRITE_BLOCKING)else track!!.write(mixed,sent,n*2-sent,AudioTrack.WRITE_BLOCKING)
     if(k==0&&oboe!=null){check(++writeTimeouts<20){"Oboe: saída sem resposta"};continue}
     check(k>0){"Saída interrompida: $k"};writeTimeouts=0;sent+=k
    }
    if(sent>0){if(floatOutput){LiveOutputPrecision.diagnosticUnits(floatMixed,sent);renderedDiagnostic.captureFloat(floatMixed,sent)}else renderedDiagnostic.capture(mixed,sent);outputRouteVerified=routedOut!=null}
    writtenFrames+=sent/2;position+=n
    val consumedNow=if(oboe!=null)(head()-headBase).coerceAtLeast(0L)else (head()-headBase) and 0xffffffffL
    positionMs=(origin+consumedNow.coerceIn(0L,writtenFrames)).toInt()/48
    if(take!=null&&sessionLimit==null&&rec!=null&&track!=null&&firstSavedInputFrame>=0&&writtenFrames-lastTimestampCheck>=4800){
     lastTimestampCheck=writtenFrames
     val ti=AudioTimestamp();val to=AudioTimestamp()
     if(rec.getTimestamp(ti,AudioTimestamp.TIMEBASE_MONOTONIC)==AudioRecord.SUCCESS&&track.getTimestamp(to)&&ti.framePosition>=firstSavedInputFrame&&to.framePosition>=headBase){
      inputClock.add(ti.framePosition,ti.nanoTime);outputClock.add(to.framePosition,to.nanoTime);inputClockRateHz=inputClock.hz();outputClockRateHz=outputClock.hz()
      TakeTiming.timestampOffset(ti.framePosition,ti.nanoTime,to.framePosition-headBase,to.nanoTime,firstSavedInputFrame)?.let{if(offsets.size<9)offsets.add(it);drift.add(ti.nanoTime,it);clockDriftPpm=drift.ppm()}
     }
    }
    if(oboe!=null&&take!=null&&sessionLimit==null&&firstSavedInputFrame>=0&&writtenFrames-lastTimestampCheck>=4800){
     lastTimestampCheck=writtenFrames
     oboe.timestamps()?.let{t->if(t.size==4&&t[0]>=firstSavedInputFrame){inputClock.add(t[0],t[1]);outputClock.add(t[2],t[3]);inputClockRateHz=inputClock.hz();outputClockRateHz=outputClock.hz();TakeTiming.timestampOffset(t[0],t[1],t[2],t[3],firstSavedInputFrame)?.let{nativeClock.add(it);drift.add(t[1],it);clockDriftPpm=drift.ppm()}}}
    }
    if(track!=null)underruns=track.underrunCount
    if(meterTick==0){captureQueuePeak=pump?.maximumQueued;pluginProfile=profiler.report();quality=diagnostic.snapshot();renderedQuality=renderedDiagnostic.snapshot();cacheStats=CacheStats(readers.sumOf{it.fills},readers.sumOf{it.diskBytes},readers.sumOf{it.requestedBytes},readers.sumOf{it.readNs},readers.maxOfOrNull{it.maxReadNs}?:0L,readers.sumOf{it.prefetchHits},readers.sumOf{it.synchronousFills});val consumed=if(oboe!=null)(head()-headBase).coerceAtLeast(0)else (head()-headBase) and 0xffffffffL;reportBuffer(writtenFrames-consumed)}
   }
   if(peakFrames>0)peakFrame=dsp.peakFrame(if(micIndex>=0)micPeaks.read()else null)
   // Let queued playback finish on natural completion, not on user stop.
   if(!stopping&&take==null){val remaining=writtenFrames-(if(oboe!=null)(head()-headBase).coerceAtLeast(0)else (head()-headBase) and 0xffffffffL)
    if(oboe!=null){
     oboe.beginDrain()
     val deadline=System.nanoTime()+500_000_000L
     while(!stopping&&head()-headBase<writtenFrames&&System.nanoTime()<deadline)Thread.sleep(2)
     check(stopping||head()-headBase>=writtenFrames){"Oboe: saída não drenou completamente"}
     if(!stopping)positionMs=(origin+writtenFrames).toInt()/48
    }else if(remaining>0)Thread.sleep(min(150L,remaining*1000/48000))}
  }catch(e:Exception){error=e.message?:e.javaClass.simpleName}
  finally{
   monitorActive=false;livePitch=null
   captureQueuePeak=pump?.maximumQueued;pluginProfile=PluginWorkProfiler.current.get()?.report();PluginWorkProfiler.current.remove()
   pump?.requestStop();try{input?.stop()}catch(_:Exception){};var captureJoined=true;try{pump?.awaitStop()}catch(e:Exception){captureJoined=false;if(error==null)error=e.message}
   if(error==null)error=pump?.failureReason()
   try{ownedMixer?.close()}catch(_:Exception){}
   try{native?.let{val v=it.info();underruns=v[5];actualBuffer=actualBuffer?.copy(queued=v[6].takeIf{q->q in 0..v[7]},inputXruns=v[8].takeIf{q->q>=0},lostCaptureFrames=v[9],captureQueued=v[10].takeIf{q->q>=0},outputXruns=v[11].takeIf{q->q>=0},outputStarvation=v[12])}}catch(_:Exception){};if(!captureJoined)pump?.joinForCleanup();try{native?.close()}catch(_:Exception){}
   try{input?.stop()}catch(_:Exception){};captureEffects.forEach{runCatching{it.release()}};try{input?.release()}catch(_:Exception){}
   // Read the final Standard output counter before pause/flush/release.
   output?.let{t->runCatching{underruns=t.underrunCount;actualBuffer=actualBuffer?.copy(outputXruns=underruns)}}
   try{output?.pause();output?.flush()}catch(_:Exception){};try{output?.release()}catch(_:Exception){}
   try{dry?.finish()?.let{saved->captured=saved.frames;pcmPayloadVerified=saved.payloadVerified;pcmPayloadSha256=saved.payloadSha256;if(saved.error!=null)error=saved.error else if(saved.frames.toLong()!=acceptedDryFrames)error="Integridade PCM: frames aceitos e persistidos divergentes"}}catch(e:Exception){error="Falha ao finalizar take; parcial preservado: "+e.message;captured=0}
   prefetch.shutdownNow();files.forEach{try{it.close()}catch(_:Exception){}}
   // DryTakeWriter owns the temporary file and never deletes an existing take.
   quality=diagnostic.snapshot();renderedQuality=renderedDiagnostic.snapshot();done(Result(captured,error,quality,actualCapture,underruns,if(error==null&&underruns==0)TakeTiming.stableOffset(offsets)else null))
  }
 }
}
