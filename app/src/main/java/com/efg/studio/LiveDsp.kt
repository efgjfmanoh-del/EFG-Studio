package com.efg.studio

import kotlin.math.*

/** Block DSP. Input and output samples use signed PCM16 units, intermediate float. */
object LiveDsp {
 data class Control(val gain:Float=.7f,val pan:Float=0f,val muted:Boolean=false,val solo:Boolean=false,
  val hp:Boolean=false,val drive:Float=0f,val source:String="",val duck:Float=0f,val inserts:List<Inserts.Slot>?=null,val clipGainDb:Float?=null,val clipEnvelope:ClipEnvelope?=null,val trackId:String="")
 data class Snapshot(val channels:Map<String,Control>,val master:Wav.Master=Wav.Master(),val monitor:Boolean=false,val rack:MixRack.State=MixRack.State(),val monitorDry:Boolean=false)
 class Mixer(private val ids:List<String>,private val block:Int):AutoCloseable{
  private val rackEngine=MixRack.Engine(block)
  private val trackPeaks=Array(ids.size){PeakMeter.Accumulator(floatStage=true)}
  private val masterPeak=PeakMeter.Accumulator()
  private val outputPeak=PeakMeter.Accumulator()
  fun peakFrame(input:PeakMeter.Reading?=null):PeakMeter.Frame{
   val master=masterPeak.read()
   val readings=trackPeaks.map{it.read()}
   return PeakMeter.Frame(ids.indices.associate{ids[it] to readings[leaders[it]]}+trackLeaders.mapValues{readings[it.value]},master,input,outputPeak.read(),rackEngine.readPeakWindow(master))
  }
  fun rackMeters()=rackEngine.meters()
  private val left=Array(ids.size){FloatArray(block)}
  private val right=Array(ids.size){FloatArray(block)}
  private val chains=Array(ids.size){Inserts.Chain()}
  override fun close(){chains.forEach{it.close()};rackEngine.close()}
  private val env=FloatArray(ids.size)
  private val previousL=FloatArray(ids.size)
  private val previousR=FloatArray(ids.size)
  private val controls=Array(ids.size){Control()}
  private val sources=IntArray(ids.size)
  private val leaders=IntArray(ids.size){it}
  private var trackLeaders=emptyMap<String,Int>()
  private fun leaderFor(id:String):Int=ids.indexOf(id).takeIf{it>=0}?.let{leaders[it]}?:trackLeaders[id]?:-1
  private val destinations=IntArray(ids.size)
  private val slotLists=Array<List<Inserts.Slot>>(ids.size){emptyList()}
  private val missingControl=Control(muted=true)
  private var priorSnapshot:Snapshot?=null
  private var priorMicIndex=Int.MIN_VALUE
  private val trackAlign=Array(ids.size){AlignmentDelay()}
  private var rackPlan:MixLatency.Plan?=null
  private var trackLatencyFrames=0
  var nominalLatencyFrames=0;private set
  var masterInputLatencyFrames=0;private set
  private var hasSolo=false
  private val masterDynamics=MasterDynamics.Processor()
  private var masterGain=1f
  private var ceiling=32767f
  private val audible=BooleanArray(ids.size)
  private var initialized=false
  fun tuneReading(lane:String,slot:String):TuneInsert.Reading?{MixRack.index(lane)?.let{return rackEngine.tuneReading(it,slot)};val i=leaderFor(lane);return if(i<0)null else chains[i].tuneReading(slot)}
  fun gainReduction(lane:String,slot:String):Float{MixRack.index(lane)?.let{return rackEngine.reduction(it,slot)};val i=leaderFor(lane);return if(i<0)0f else chains[i].reductionDb(slot)}
  private var tapId=""
  var requestedTap=""
  var requestedSlot=""
  private var tapSlot=""
  private var slotTap:Inserts.Chain.Tap?=null
  private val tapInL=FloatArray(block);private val tapInR=FloatArray(block);private val tapOutL=FloatArray(block);private val tapOutR=FloatArray(block)
  fun copyStereoTap(id:String,preL:FloatArray,preR:FloatArray,postL:FloatArray,postR:FloatArray,offset:Int,n:Int):Boolean{
   if(MixRack.index(id)!=null)return rackEngine.copyTap(id,preL,preR,postL,postR,offset,n)
   if(leaderFor(id)!=leaderFor(tapId)||id.isEmpty()||leaderFor(id)<0||(tapSlot.isNotEmpty()&&slotTap?.found!=true))return false
   tapInL.copyInto(preL,offset,0,n);tapInR.copyInto(preR,offset,0,n);tapOutL.copyInto(postL,offset,0,n);tapOutR.copyInto(postR,offset,0,n);return true
  }
  fun copyTap(id:String,dest:FloatArray,offset:Int,n:Int):Boolean{
   val i=leaderFor(id);if(i<0)return false
   for(j in 0 until n)dest[offset+j]=(left[i][j]+right[i][j])*.5f
   return true
  }
  fun prepare(snapshot:Snapshot,micIndex:Int=-1){
   if(priorSnapshot!==snapshot||priorMicIndex!=micIndex){
    for(i in ids.indices){
     val control=snapshot.channels[ids[i]]?:missingControl
     controls[i]=control
     destinations[i]=snapshot.rack.assigned(ids[i])
     slotLists[i]=control.inserts?:Inserts.legacy(control.hp,control.drive)
    }
    val groups=linkedMapOf<String,Int>()
    for(i in ids.indices){val group=if(i==micIndex)ids[i] else controls[i].trackId.ifBlank{ids[i]};leaders[i]=groups.getOrPut(group){i}}
    trackLeaders=groups+snapshot.channels.mapNotNull{(id,c)->groups[c.trackId.ifBlank{id}]?.let{id to it}}.toMap()
    for(i in ids.indices)sources[i]=leaderFor(controls[i].source)
    hasSolo=controls.indices.any{leaders[it]==it&&controls[it].solo&&!controls[it].muted}
    masterGain=10f.pow(snapshot.master.gainDb.coerceIn(-12f,12f)/20f)
    ceiling=32767f*10f.pow(snapshot.master.ceilingDb.coerceIn(-6f,-.1f)/20f)
    masterDynamics.configure(snapshot.master)
    // Do not delay backing tracks while a microphone is being captured.
    val compensate=micIndex<0
    val maxTrack=if(compensate)ids.indices.filter{leaders[it]==it}.maxOfOrNull{MixLatency.frames(slotLists[it])}?:0 else 0
    val direct=BooleanArray(MixRack.COUNT)
    for(i in ids.indices){
     val isLeader=leaders[i]==i
     trackAlign[i].configure(if(compensate&&isLeader)maxTrack-MixLatency.frames(slotLists[i]) else 0)
     if(isLeader)direct[destinations[i]]=true
    }
    trackLatencyFrames=maxTrack
    rackPlan=if(compensate)MixLatency.plan(snapshot.rack,direct)else null
    nominalLatencyFrames=maxTrack+(rackPlan?.master?:0)
    masterInputLatencyFrames=maxTrack+(rackPlan?.input?.get(0)?.coerceAtLeast(0)?:0)
    priorMicIndex=micIndex
    priorSnapshot=snapshot
   }
  }
  /** Prepare only initial live session before opening the audio route; no samples consumed. */
  fun prewarm(snapshot:Snapshot,micIndex:Int=-1){
   prepare(snapshot,micIndex)
   for(i in ids.indices)if(leaders[i]==i&&(i!=micIndex||(snapshot.monitor&&!snapshot.monitorDry)))chains[i].prewarm(slotLists[i])
   rackEngine.prewarm(snapshot.rack)
  }
  fun render(inputL:Array<FloatArray>,inputR:Array<FloatArray>,frames:Int,snapshot:Snapshot,micIndex:Int,monitor:Boolean,out:ShortArray,floatOut:FloatArray?=null,masterInputs:Array<FloatArray>?=null,timelineFrame:Int=-1):Float{
   require(frames in 1..block && out.size>=frames*2 && (floatOut==null||floatOut.size>=frames*2))
   prepare(snapshot,micIndex)
   tapId=ids.getOrNull(leaderFor(requestedTap)).orEmpty()
   if(tapSlot!=requestedSlot){tapSlot=requestedSlot;slotTap=if(tapSlot.isEmpty())null else Inserts.Chain.Tap(tapSlot,tapInL,tapInR,tapOutL,tapOutR)}
   for(i in ids.indices)if(leaders[i]==i){inputL[i].copyInto(left[i],0,0,frames);inputR[i].copyInto(right[i],0,0,frames)}
   for(i in ids.indices)if(leaders[i]!=i){val leader=leaders[i];for(j in 0 until frames){left[leader][j]+=inputL[i][j];right[leader][j]+=inputR[i][j]}}
   for(i in ids.indices){
    if(leaders[i]!=i)continue
    val c=controls[i];audible[i]=!c.muted&&(!hasSolo||c.solo)
    val pan=c.pan.coerceIn(-1f,1f);val gain=c.gain.coerceIn(0f,1f)
    val gl=if(audible[i])gain*min(1f,1-pan)else 0f
    val gr=if(audible[i])gain*min(1f,1+pan)else 0f
    val fromL=if(initialized)previousL[i]else gl;val fromR=if(initialized)previousR[i]else gr
    val tap=ids[i]==tapId
    if(tap&&tapSlot.isEmpty()){left[i].copyInto(tapInL,0,0,frames);right[i].copyInto(tapInR,0,0,frames)}
    chains[i].process(if(i==micIndex&&(!monitor||snapshot.monitorDry))emptyList()else slotLists[i],left[i],right[i],frames,if(tap)slotTap else null)
    if(tap&&tapSlot.isEmpty()){left[i].copyInto(tapOutL,0,0,frames);right[i].copyInto(tapOutR,0,0,frames)}
    if(fromL==gl&&fromR==gr){for(j in 0 until frames){left[i][j]*=gl;right[i][j]*=gr}}
    else for(j in 0 until frames){val t=(j+1f)/frames
     left[i][j]*=fromL+(gl-fromL)*t;right[i][j]*=fromR+(gr-fromR)*t
    }
    trackAlign[i].process(left[i],right[i],frames)
    previousL[i]=gl;previousR[i]=gr
   }
   initialized=true
   rackEngine.begin(snapshot.rack,frames,requestedTap,requestedSlot,rackPlan)
   for(j in 0 until frames){
    for(i in ids.indices){
     if(leaders[i]!=i)continue
     var g=1f;val s=sources[i];val c=controls[i]
     if(s in ids.indices && s!=i && c.duck>0f){
      val detector=max(abs(left[s][j]),abs(right[s][j]))/32768f
      val coefficient=if(detector>env[i]).9979f else .99986f
      env[i]=coefficient*env[i]+(1-coefficient)*detector
      g=1f-c.duck.coerceIn(0f,1f)*((env[i]-.035f)/.20f).coerceIn(0f,1f)*.85f
     }
     val postL=left[i][j]*g;val postR=right[i][j]*g
     trackPeaks[i].add(postL,postR)
     if(i!=micIndex||(monitor&&!snapshot.monitorDry)){rackEngine.add(destinations[i],j,postL,postR)}
    }
   }
   rackEngine.process(snapshot.rack,frames,masterInputs,timelineFrame,trackLatencyFrames)
   var peakOut=0f;var finalL=0f;var finalR=0f;var legacyMinGain=1f
   for(j in 0 until frames){
    var l=rackEngine.left(j);var r=rackEngine.right(j)
    if(snapshot.master.enabled&&snapshot.master.mode!=MasterDynamics.Mode.LEGACY){
     masterDynamics.process(l,r);l=masterDynamics.left;r=masterDynamics.right;legacyMinGain=min(legacyMinGain,masterDynamics.reduction)
    }else if(snapshot.master.enabled){
     l*=masterGain;r*=masterGain;val peak=max(abs(l),abs(r));val knee=ceiling*.55f
     val compressed=if(peak>knee)knee+(peak-knee)/3f else peak
     val g=if(peak>0f)min(1f,min(ceiling,compressed)/peak)else 1f
     legacyMinGain=min(legacyMinGain,g);l*=g;r*=g
    }
    masterPeak.add(l,r)
    // Dry monitor bypasses all track/bus/master inserts; fixed safe attenuation.
    if(monitor&&snapshot.monitorDry&&micIndex in ids.indices){l+=inputL[micIndex][j]*.25f;r+=inputR[micIndex][j]*.25f}
    outputPeak.add(l,r)
    finalL=max(finalL,abs(l)/32768f);finalR=max(finalR,abs(r)/32768f)
    if(floatOut!=null){floatOut[j*2]=l;floatOut[j*2+1]=r}
    val a=l.roundToInt().coerceIn(-32768,32767);val b=r.roundToInt().coerceIn(-32768,32767)
    out[j*2]=a.toShort();out[j*2+1]=b.toShort();peakOut=max(peakOut,max(abs(a),abs(b))/32768f)
   }
   rackEngine.finalMasterMeter(finalL,finalR,-20f*log10(legacyMinGain.coerceAtLeast(.000001f)))
   return peakOut
  }
 }
}
