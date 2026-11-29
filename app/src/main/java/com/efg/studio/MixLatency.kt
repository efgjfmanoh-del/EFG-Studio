package com.efg.studio
/** Nominal causal insert latency. Delay/reverb are intentional effects, not PDC. */
object MixLatency {
 fun frames(slots:List<Inserts.Slot>?):Int=slots.orEmpty().count{it.enabled&&it.kind==Inserts.Kind.TUNE}*LiveTuneShift.DELAY
 class Plan internal constructor(val input:IntArray,val output:IntArray,val direct:IntArray,val side:IntArray,val edges:Array<IntArray>){
  val master:Int get()=output[0].coerceAtLeast(0)
 }
 /** All direct inputs have already been aligned at the track stage.
  * Follow audio sends in topological order, also align external detector at bus input.
  * Inactive nodes do not add latency to a path. */
 fun plan(state:MixRack.State,directInputs:BooleanArray):Plan {
  require(directInputs.size==MixRack.COUNT)
  val n=MixRack.COUNT;val input=IntArray(n){-1};val output=IntArray(n){-1}
  val direct=IntArray(n);val side=IntArray(n);val edges=Array(n){IntArray(n)}
  for(i in state.order()){
   var time=if(directInputs[i])0 else -1
   for(j in 1 until n)if((state.channels[j].sends[i]?:0f)>0f&&output[j]>=0)time=maxOf(time,output[j])
   if(time<0)continue
   val c=state.channel(i)
   c.sidechain?.let{if(output[it]>=0)time=maxOf(time,output[it])}
   input[i]=time;output[i]=time+if(c.fxBypass)0 else frames(c.inserts)
   if(directInputs[i])direct[i]=time
   c.sidechain?.let{if(output[it]>=0)side[i]=time-output[it]}
   for(j in 1 until n)if((state.channels[j].sends[i]?:0f)>0f&&output[j]>=0)edges[j][i]=time-output[j]
  }
  return Plan(input,output,direct,side,edges)
 }
}
/** Fixed-length stereo sample delay; allocate only when nonzero configuration changes. */
internal class AlignmentDelay {
 private var l=FloatArray(0);private var r=FloatArray(0);private var at=0
 var left=0f;private set
 var right=0f;private set
 fun configure(frames:Int){
  require(frames>=0)
  if(l.size==frames)return
  l=FloatArray(frames);r=FloatArray(frames);at=0;left=0f;right=0f
 }
 fun push(a:Float,b:Float){
  if(l.isEmpty()){left=a;right=b;return}
  left=l[at];right=r[at];l[at]=a;r[at]=b;if(++at==l.size)at=0
 }
 fun process(a:FloatArray,b:FloatArray,n:Int){
  if(l.isEmpty())return
  for(j in 0 until n){push(a[j],b[j]);a[j]=left;b[j]=right}
 }
}
