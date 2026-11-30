package com.efg.studio

import kotlin.math.*

/** Per-channel insert chain. Each instance owns its filter and envelope history. */
object Inserts {
 enum class Kind(val label:String,val category:String){FILTER("EFG Filter","Equalizadores"),EQ("EFG EQ · 3 bandas","Equalizadores"),PARAMETRIC("EFG EQ · Paramétrico","Equalizadores"),MULTI_EQ("EFG EQ Professional","Equalizadores"),COMP("EFG Compressor Digital Pro","Compressores"),FET("EFG FET Compressor","Compressores"),VCA("EFG VCA Compressor","Compressores"),VARIMU("EFG Vari-Mu Compressor","Compressores"),OPTO("EFG Opto Compressor","Compressores"),DRIVE("EFG Drive","Saturação"),DYNAMIC_EQ("EFG EQ Dynamic","Equalizadores"),MULTIBAND("EFG Multiband Compressor","Compressores"),REVERB("EFG Reverb","Ambiência"),DELAY("EFG Delay","Ambiência"),CHORUS("EFG Chorus","Modulação"),DEESSER("EFG De-Esser","Limpeza de áudio"),GATE("EFG Noise Gate","Limpeza de áudio"),SATURATOR("EFG Saturator","Saturação"),LIMITER("EFG Limiter","Limitação e estéreo"),WIDTH("EFG Stereo Width","Limitação e estéreo"),TUNE("EFG Tune · Vocal Pitch","Afinação vocal")}
 data class Slot(val id:String,val kind:Kind,val enabled:Boolean=true,val a:Float=0f,val b:Float=0f,val c:Float=0f,val attack:Float=5f,val release:Float=100f,val mix:Float=1f,val bands:List<MultiEq.Band> = emptyList(),val extra:Float=0f,val extra2:Float=0f,val model:String="",val blend:Float=1f,val compressionBands:List<BandDynamics> = emptyList(),val tuneExcluded:Int=0,val tuneHumanize:Float=0f,val tuneExpression:Float=0f)
 data class BandDynamics(val threshold:Float=-18f,val ratio:Float=3f,val makeup:Float=0f,val attack:Float=5f,val release:Float=100f,val enabled:Boolean=true)
 fun bandDynamics(s:Slot,index:Int)=s.compressionBands.getOrNull(index)?:BandDynamics(s.a,s.b,s.c,s.attack,s.release)
 fun analogCompressor(kind:Kind)=kind==Kind.FET||kind==Kind.VCA||kind==Kind.VARIMU
 fun compressionAnalyzer(kind:Kind)=kind==Kind.COMP||kind==Kind.MULTIBAND
 fun nativeMix(kind:Kind)=kind in setOf(Kind.TUNE,Kind.COMP,Kind.FET,Kind.VCA,Kind.VARIMU,Kind.OPTO,Kind.DYNAMIC_EQ,Kind.DEESSER,Kind.GATE,Kind.MULTIBAND,Kind.DELAY,Kind.REVERB,Kind.CHORUS,Kind.SATURATOR,Kind.WIDTH)
 fun intensity(s:Slot)=s.blend
 fun intensity(s:Slot,value:Float)=s.copy(blend=value.coerceIn(0f,1f))
 fun legacy(hp:Boolean,drive:Float):List<Slot> = buildList{
  if(hp)add(Slot("legacy-filter",Kind.FILTER,a=80f))
  if(drive>0f)add(Slot("legacy-drive",Kind.DRIVE,a=drive))
 }
 fun newSlot(id:String,kind:Kind)=when(kind){
  Kind.FILTER->Slot(id,kind,a=80f)
  Kind.EQ->Slot(id,kind)
  Kind.MULTI_EQ->Slot(id,kind,bands=MultiEq.defaultBands())
  Kind.PARAMETRIC->Slot(id,kind,a=1000f,b=0f,c=1f)
  Kind.COMP->Slot(id,kind,a=-18f,b=3f,c=0f)
  Kind.FET->Slot(id,kind,a=0f,b=4f,c=0f,attack=.3f,release=80f)
  Kind.VCA->Slot(id,kind,a=-18f,b=4f,c=0f,attack=10f,release=100f,extra=4f)
  Kind.VARIMU->Slot(id,kind,a=-16f,b=0f,c=0f,attack=30f,release=300f)
  Kind.OPTO->Slot(id,kind,a=35f,b=0f,c=0f,attack=15f,release=150f,mix=1f)
  Kind.DRIVE->Slot(id,kind,a=.25f)
  Kind.DYNAMIC_EQ->Slot(id,kind,a=3000f,b=-24f,c=2f,extra=9f)
  Kind.DEESSER->Slot(id,kind,a=6500f,b=-24f,extra=9f,attack=2f,release=60f)
  Kind.MULTIBAND->Slot(id,kind,a=-18f,b=3f,extra=250f,extra2=3000f)
  Kind.GATE->Slot(id,kind,a=-48f,b=18f,c=90f,attack=2f,release=180f,extra=5f)
  Kind.LIMITER->Slot(id,kind,a=-1f,b=0f,release=80f)
  Kind.DELAY->Slot(id,kind,a=250f,b=.35f,c=1f,extra=.3f,extra2=1f,mix=.25f)
  Kind.TUNE->Slot(id,kind,c=1f,attack=15f,mix=.95f)
  Kind.REVERB->Slot(id,kind,a=.7f,b=1.8f,c=.4f,mix=.22f)
  Kind.CHORUS->Slot(id,kind,a=.7f,b=5f,mix=.25f)
  Kind.SATURATOR->Slot(id,kind,a=6f,b=-3f,mix=.5f)
  Kind.WIDTH->Slot(id,kind,a=1f)
 }
 class Chain:AutoCloseable {
  private class State(val kind:Kind,val model:String){
   val low=FloatArray(2);val high=FloatArray(2);val prior=FloatArray(2);val hp=FloatArray(2)
   var gain=1f;var detectorPower=0f;val detectorLow=FloatArray(2)
   val blendRamp=ParameterRamp(240)
   val detectorAlign=if(kind==Kind.COMP||kind==Kind.OPTO||analogCompressor(kind))AlignmentDelay() else null
   val analog=if(analogCompressor(kind))AnalogCompressor.Processor(kind) else null
   val opto=if(kind==Kind.OPTO)OptoCompressor.Processor() else null
   val multi=if(kind==Kind.MULTI_EQ)MultiEq.Processor() else null
   var eqSlot:Slot?=null;var eqBands:List<MultiEq.Band> = emptyList()
   val suite=if(kind in listOf(Kind.FILTER,Kind.EQ,Kind.PARAMETRIC,Kind.MULTI_EQ,Kind.COMP,Kind.OPTO,Kind.FET,Kind.VCA,Kind.VARIMU,Kind.DRIVE,Kind.TUNE))null else FxSuite.Processor(kind,model)
   val tune=if(kind==Kind.TUNE)TuneInsert.Processor() else null
   val dryAlign=if(kind==Kind.TUNE)AlignmentDelay().also{it.configure(LiveTuneShift.DELAY)}else null
   fun close(){tune?.close()}
   val z1=DoubleArray(2);val z2=DoubleArray(2)
  }
  private val states=HashMap<String,State>()
  private var activeSlots:List<Slot>?=null
  private var dryL=FloatArray(256);private var dryR=FloatArray(256)
  override fun close(){states.values.forEach{it.close()};states.clear();activeSlots=null}
  fun reductionDb(id:String):Float{val split=id.indexOf("/");if(split>=0){val st=states[id.substring(0,split)]?:return 0f;val key=id.substring(split+1);return st.multi?.reduction(key)?:key.toIntOrNull()?.let{st.suite?.bandReduction(it)}?:0f};return states[id]?.let{it.multi?.maximumReduction()?:it.opto?.reduction?:it.analog?.reduction?:it.suite?.reduction?:if(it.kind==Kind.COMP)(-20f*log10(it.gain.coerceAtLeast(.000001f))).coerceAtLeast(0f)else 0f}?:0f}
  fun tuneReading(id:String):TuneInsert.Reading?=states[id]?.tune?.reading
  private fun db(v:Float)=10f.pow(v/20f)
  private fun coefficient(hz:Float)=exp(-2f*PI.toFloat()*hz/48000f)
  class Tap(val id:String,val preL:FloatArray,val preR:FloatArray,val postL:FloatArray,val postR:FloatArray){var found=false}
  private fun stateFor(s:Slot):State{
   val old=states[s.id]
   return if(old?.kind==s.kind&&old.model==s.model)old else State(s.kind,s.model).also{old?.close();states[s.id]=it}
  }
  /** Allocate processor state without feeding samples or advancing envelopes/delay lines. */
  fun prewarm(slots:List<Slot>){for(s in slots)if(s.enabled)stateFor(s)}
  fun process(slots:List<Slot>,left:FloatArray,right:FloatArray,n:Int,tap:Tap?=null,detectorL:FloatArray?=null,detectorR:FloatArray?=null){
   if(tap!=null)tap.found=false
   if(activeSlots!==slots){val keep=slots.map{it.id}.toSet();val iter=states.entries.iterator();while(iter.hasNext()){val e=iter.next();if(e.key !in keep){e.value.close();iter.remove()}};activeSlots=slots}
   var prefixLatency=0
   val profiler=PluginWorkProfiler.current.get()
   for(s in slots){
    val capture=tap?.takeIf{it.id==s.id}
    if(capture!=null){left.copyInto(capture.preL,0,0,n);right.copyInto(capture.preR,0,0,n)}
    if(!s.enabled){states.remove(s.id)?.close();if(capture!=null){left.copyInto(capture.postL,0,0,n);right.copyInto(capture.postR,0,0,n);capture.found=true};continue}
    val profileStart=if(profiler!=null)System.nanoTime()else 0L
    val state=stateFor(s)
    val blend=s.blend.coerceIn(0f,1f)
    state.blendRamp.target(blend)
    val needsBlend=state.blendRamp.value!=1f||blend!=1f
    // Always advance the delayed dry path, including at 100%, for seamless blend edits.
    if(state.dryAlign!=null){if(n>dryL.size){dryL=FloatArray(n);dryR=FloatArray(n)};left.copyInto(dryL,0,0,n);right.copyInto(dryR,0,0,n);state.dryAlign.process(dryL,dryR,n)}
    if(needsBlend&&state.dryAlign==null){if(n>dryL.size){dryL=FloatArray(n);dryR=FloatArray(n)};left.copyInto(dryL,0,0,n);right.copyInto(dryR,0,0,n)}
    when(s.kind){
     Kind.TUNE->{state.tune!!.process(s,left,right,n);prefixLatency+=LiveTuneShift.DELAY}
     Kind.FILTER->{val alpha=coefficient(s.a.coerceIn(20f,500f))
      for(i in 0 until n)for(k in 0..1){val buf=if(k==0)left else right;val x=buf[i];val y=alpha*(state.hp[k]+x-state.prior[k]);state.prior[k]=x;state.hp[k]=y;buf[i]=y}
     }
     Kind.EQ->{val lo=coefficient(250f);val hi=coefficient(3000f);val gl=db(s.a.coerceIn(-12f,12f));val gm=db(s.b.coerceIn(-12f,12f));val gh=db(s.c.coerceIn(-12f,12f))
      for(i in 0 until n)for(k in 0..1){val buf=if(k==0)left else right;val x=buf[i];state.low[k]=lo*state.low[k]+(1-lo)*x;state.high[k]=hi*state.high[k]+(1-hi)*x
       val y=state.low[k]*gl+(state.high[k]-state.low[k])*gm+(x-state.high[k])*gh;buf[i]=if(s.model=="console")AnalogColor.sample(y/32768f,1.15f,4)*32768f else y}
     }
     Kind.MULTI_EQ->{if(PluginVariants.analog(s)){if(state.eqSlot!==s){state.eqSlot=s;state.eqBands=PluginVariants.effective(s)};state.multi!!.process(state.eqBands,left,right,n);val g=db(s.a.coerceIn(-12f,12f));for(i in 0 until n){left[i]*=g;right[i]*=g}}else state.multi!!.process(s.bands,left,right,n)}
     Kind.PARAMETRIC->{val b=FxAnalysis.bell(s.a,s.b,s.c)
      for(i in 0 until n)for(k in 0..1){val buf=if(k==0)left else right;val x=buf[i].toDouble();val y=b.b0*x+state.z1[k];state.z1[k]=b.b1*x-b.a1*y+state.z2[k];state.z2[k]=b.b2*x-b.a2*y;buf[i]=y.toFloat()}
     }
     Kind.OPTO->state.opto!!.process(s,left,right,n,detectorL,detectorR,state.detectorAlign!!,prefixLatency)
     Kind.FET,Kind.VCA,Kind.VARIMU->state.analog!!.process(s,left,right,n,detectorL,detectorR,state.detectorAlign!!,prefixLatency)
     Kind.COMP->{val threshold=db(s.a.coerceIn(-48f,0f))*32768f;val ratio=s.b.coerceIn(1f,20f);val makeup=db(s.c.coerceIn(-6f,12f));val attack=exp(-1f/(48f*s.attack.coerceIn(.1f,100f)));val release=exp(-1f/(48f*s.release.coerceIn(10f,1000f)));val wet=s.mix.coerceIn(0f,1f);val detectorPole=coefficient(80f);val rmsPole=exp(-1f/(48f*10f))
      // Bus detector is aligned at chain input by MixRack. Only its external
      // signal must follow latency accumulated inside this chain before COMP.
      val align=state.detectorAlign!!
      val delay=if(detectorL!=null||detectorR!=null)prefixLatency else 0
      align.configure(delay)
      for(i in 0 until n){
       if(delay>0)align.push(detectorL?.get(i)?:0f,detectorR?.get(i)?:0f)
       val dl=if(detectorL==null)left[i]else if(delay>0)align.left else detectorL[i]
       val dr=if(detectorR==null)right[i]else if(delay>0)align.right else detectorR[i]
       val peak=if(s.model=="glue"){state.detectorLow[0]=detectorPole*state.detectorLow[0]+(1-detectorPole)*dl;state.detectorLow[1]=detectorPole*state.detectorLow[1]+(1-detectorPole)*dr;val a=dl-state.detectorLow[0];val b=dr-state.detectorLow[1];state.detectorPower=rmsPole*state.detectorPower+(1-rmsPole)*max(a*a,b*b);sqrt(state.detectorPower)}else max(abs(dl),abs(dr));val target=if(s.model=="opto"||s.model=="glue"||s.extra>0f){val above=20f*log10((peak/threshold).coerceAtLeast(.000001f));val knee=if(s.model=="glue")8f else if(s.model=="opto")6f else s.extra.coerceIn(.1f,24f);val gr=when{above<=-knee/2->0f;above>=knee/2->above*(1-1/ratio);else->(1-1/ratio)*(above+knee/2).pow(2)/(2*knee)};db(-gr)}else if(peak>threshold)(threshold/peak).pow(1-1/ratio)else 1f
       val coeff=if(target<state.gain)attack else release;state.gain=coeff*state.gain+(1-coeff)*target
       val g=1f-wet+wet*state.gain*makeup;left[i]*=g;right[i]*=g}
     }
     Kind.DYNAMIC_EQ,Kind.DEESSER,Kind.GATE,Kind.LIMITER,Kind.MULTIBAND,Kind.DELAY,Kind.REVERB,Kind.CHORUS,Kind.SATURATOR,Kind.WIDTH->state.suite!!.process(s,left,right,n)
     Kind.DRIVE->{val drive=s.a.coerceIn(0f,1f);if(drive>0f){val amount=1f+drive*4f;val divisor=tanh(amount.toDouble())
      for(i in 0 until n){left[i]=(tanh(left[i]/32768.0*amount)/divisor*32767).toFloat();right[i]=(tanh(right[i]/32768.0*amount)/divisor*32767).toFloat()}
     }}
    }
    if(needsBlend)for(i in 0 until n){val b=state.blendRamp.next();left[i]=dryL[i]+(left[i]-dryL[i])*b;right[i]=dryR[i]+(right[i]-dryR[i])*b}
    if(capture!=null){left.copyInto(capture.postL,0,0,n);right.copyInto(capture.postR,0,0,n);capture.found=true}
    if(profiler!=null)profiler.add(s.id,s.kind.name,System.nanoTime()-profileStart)
   }
  }
 }
}
