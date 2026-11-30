package com.efg.studio
import kotlin.math.*

/** Post-fader routing graph, 16 inserts plus master. Master is sink 0. */
object MixRack {
 const val COUNT=17
 const val SLOTS=10
 fun id(i:Int)="mix:$i"
 fun index(id:String)=id.takeIf{it.startsWith("mix:")}?.substringAfter(":")?.toIntOrNull()?.takeIf{it in 0 until COUNT}
 data class Channel(val name:String,val color:Long=0L,val gain:Float=1f,val pan:Float=0f,val mute:Boolean=false,val solo:Boolean=false,
  val sends:Map<Int,Float> = mapOf(0 to 1f),val sidechain:Int?=null,val inserts:List<Inserts.Slot> = emptyList(),val fxBypass:Boolean=false,val sidechainLevel:Float=1f,val gainAutomation:List<MixAutomation.Point> = emptyList(),val panAutomation:List<MixAutomation.Point> = emptyList())
 data class State(val channels:List<Channel> = List(COUNT){i->Channel(if(i==0)"Master" else "Canal %02d".format(java.util.Locale.ROOT,i),sends=if(i==0)emptyMap()else mapOf(0 to 1f))},val assignments:Map<String,Int> = emptyMap()){
  fun channel(i:Int)=channels[i]
  fun edit(i:Int,f:(Channel)->Channel)=copy(channels=channels.mapIndexed{j,c->if(j==i)f(c)else c})
  fun assign(lane:String,channel:Int):State{require(lane.isNotBlank()&&channel in 0 until COUNT);return copy(assignments=if(channel==0)assignments-lane else assignments+(lane to channel))}
  fun assignIdentity(lane:String,dest:Int,name:String,color:Long):State{
   val next=assign(lane,dest);if(dest==0)return next
   val c=channel(dest);val pristine=State().channel(dest)
   return if(c==pristine&&assignments.none{it.key!=lane&&it.value==dest})next.edit(dest){it.copy(name=name.take(40),color=color)}else next
  }
  fun connect(from:Int,to:Int,sidechain:Boolean):State{
   require(from in 1 until COUNT&&to in 0 until COUNT&&from!=to){"Selecione origem e destino distintos"}
   val next=if(sidechain)edit(to){it.copy(sidechain=from)}else edit(from){it.copy(sends=it.sends+(to to (it.sends[to]?:1f)))}
   next.order();return next
  }
  fun assigned(lane:String)=assignments[lane]?.takeIf{it in 0 until COUNT}?:0
  fun order():List<Int>{
   require(channels.size==COUNT)
   val edges=Array(COUNT){linkedSetOf<Int>()};val degree=IntArray(COUNT)
   fun edge(a:Int,b:Int){require(a in 1 until COUNT&&b in 0 until COUNT&&a!=b){"Rota inválida"};if(edges[a].add(b))degree[b]++}
   channels.forEachIndexed{i,c->
    require(c.inserts.size<=SLOTS&&c.gain.isFinite()&&c.pan.isFinite()&&c.sidechainLevel.isFinite()&&c.sidechainLevel in 0f..1f)
    require(MixAutomation.valid(c.gainAutomation,0f,2f)&&MixAutomation.valid(c.panAutomation,-1f,1f))
    c.sends.forEach{(dest,level)->require(level.isFinite()&&level in 0f..1f);edge(i,dest)}
    c.sidechain?.let{edge(it,i)}
   }
   val queue=java.util.PriorityQueue<Int>(compareBy<Int>{if(it==0)COUNT else it})
   for(i in 0 until COUNT)if(degree[i]==0)queue.add(i)
   val order=mutableListOf<Int>();while(queue.isNotEmpty()){val i=queue.remove();order.add(i);for(j in edges[i])if(--degree[j]==0)queue.add(j)}
   require(order.size==COUNT){"Conexão recusada: ciclo de áudio/sidechain"};return order
  }
  fun tailFrames()=channels.maxOf{FxSuite.tailFrames(it.inserts)}
 }
 data class Meter(val peakL:Float=0f,val peakR:Float=0f,val gr:Float=0f)
 class Engine(private val block:Int):AutoCloseable{
  private val l=Array(COUNT){FloatArray(block)};private val r=Array(COUNT){FloatArray(block)}
  private val chains=Array(COUNT){Inserts.Chain()};private val peakL=FloatArray(COUNT);private val peakR=FloatArray(COUNT);private val gr=FloatArray(COUNT)
  override fun close(){chains.forEach{it.close()}}
  // Block maxima already measured post-insert, post-fader and post-pan. No extra sample loop.
  private val peakWindows=Array(COUNT){PeakMeter.Accumulator(floatStage=true)}
  private val prevL=FloatArray(COUNT);private val prevR=FloatArray(COUNT);private var initialized=false
  private var prior:State?=null;private var order=IntArray(COUNT);private val allowed=BooleanArray(COUNT);private val direct=BooleanArray(COUNT);private var soloActive=false
  private var tapIndex:Int?=null;private var tapSlot="";private var tap:Inserts.Chain.Tap?=null;private var captured=false
  private val detectorL=FloatArray(block);private val detectorR=FloatArray(block)
  private var priorPlan:MixLatency.Plan?=null
  private val directAlign=Array(COUNT){AlignmentDelay()};private val sideAlign=Array(COUNT){AlignmentDelay()}
  private val sendAlign=Array(COUNT){Array(COUNT){AlignmentDelay()}}
  private val preL=FloatArray(block);private val preR=FloatArray(block);private val postL=FloatArray(block);private val postR=FloatArray(block)
  fun prewarm(state:State){for(i in 0 until COUNT){val c=state.channels[i];if(!c.fxBypass)chains[i].prewarm(c.inserts)}}
  fun begin(state:State,n:Int,requested:String,slot:String,plan:MixLatency.Plan?=null){
   if(priorPlan!==plan){for(i in 0 until COUNT){directAlign[i].configure(plan?.direct?.get(i)?:0);sideAlign[i].configure(plan?.side?.get(i)?:0);for(j in 0 until COUNT)sendAlign[i][j].configure(plan?.edges?.get(i)?.get(j)?:0)};priorPlan=plan}
   if(prior!==state){
    order=state.order().toIntArray();prior=state
    val solos=state.channels.indices.filter{it!=0&&state.channels[it].solo&&!state.channels[it].mute}
    soloActive=solos.isNotEmpty();allowed.fill(!soloActive);direct.fill(!soloActive)
    if(solos.isNotEmpty()){
     // Include ancestors feeding a solo channel, and downstream effects/groups.
     fun downstream(i:Int){if(direct[i])return;direct[i]=true;allowed[i]=true;state.channels[i].sends.keys.forEach{downstream(it)}}
     fun upstream(i:Int){if(allowed[i])return;allowed[i]=true;for(j in 1 until COUNT)if(i in state.channels[j].sends)upstream(j)}
     for(i in solos){for(j in 1 until COUNT)if(i in state.channels[j].sends)upstream(j);downstream(i)}
     // External detector sources must be processed, but are not heard unless routed to solo path.
     for(i in order.reversed())if(allowed[i])state.channels[i].sidechain?.let{allowed[it]=true}
     allowed[0]=true
    }
   }
   for(i in 0 until COUNT){l[i].fill(0f,0,n);r[i].fill(0f,0,n)}
   val next=index(requested)
   if(next!=tapIndex||slot!=tapSlot){tapIndex=next;tapSlot=slot;tap=if(next!=null&&slot.isNotEmpty())Inserts.Chain.Tap(slot,preL,preR,postL,postR)else null}
   captured=false
  }
  fun add(index:Int,j:Int,a:Float,b:Float){if(allowed[index]&&(index!=0||!soloActive)){l[index][j]+=a;r[index][j]+=b}}
  fun process(state:State,n:Int,masterInputs:Array<FloatArray>?=null,timelineFrame:Int=-1,trackLatencyFrames:Int=0){
   for(i in 0 until COUNT)directAlign[i].process(l[i],r[i],n)
   if(masterInputs!=null){require(masterInputs.size==COUNT&&masterInputs.all{it.size>=n*2});masterInputs.forEach{it.fill(0f,0,n*2)};for(j in 0 until n){masterInputs[0][j*2]=l[0][j];masterInputs[0][j*2+1]=r[0][j]}}
   for(i in order){
    val c=state.channels[i];val tapHere=tapIndex==i
    if(tapHere&&tapSlot.isEmpty()){l[i].copyInto(preL,0,0,n);r[i].copyInto(preR,0,0,n)}
    val sc=c.sidechain
    if(sc!=null){for(j in 0 until n){detectorL[j]=l[sc][j]*c.sidechainLevel;detectorR[j]=r[sc][j]*c.sidechainLevel};sideAlign[i].process(detectorL,detectorR,n)}
    chains[i].process(if(c.fxBypass)emptyList()else c.inserts,l[i],r[i],n,if(tapHere)tap else null,if(sc!=null)detectorL else null,if(sc!=null)detectorR else null)
    if(tapHere){if(tapSlot.isEmpty()){l[i].copyInto(postL,0,0,n);r[i].copyInto(postR,0,0,n);captured=true}else captured=tap?.found==true}
    val pan=c.pan.coerceIn(-1f,1f);val g=if(c.mute||!allowed[i])0f else c.gain.coerceIn(0f,2f)
    val gl=g*min(1f,1-pan);val rr=g*min(1f,1+pan);val fromL=if(initialized)prevL[i]else gl;val fromR=if(initialized)prevR[i]else rr
    var pl=0f;var pr=0f
    val automated=timelineFrame>=0&&(c.gainAutomation.isNotEmpty()||c.panAutomation.isNotEmpty())
    val automationDelay=trackLatencyFrames+(priorPlan?.output?.get(i)?.coerceAtLeast(0)?:0)
    var finalL=gl;var finalR=rr
    for(j in 0 until n){val t=(j+1f)/n
     if(automated){val frame=timelineFrame+j-automationDelay;val ag=if(c.mute||!allowed[i])0f else MixAutomation.value(c.gainAutomation,frame,g);val ap=MixAutomation.value(c.panAutomation,frame,pan);finalL=ag*min(1f,1-ap);finalR=ag*min(1f,1+ap);l[i][j]*=finalL;r[i][j]*=finalR}
     else if(fromL==gl&&fromR==rr){l[i][j]*=gl;r[i][j]*=rr}
     else{l[i][j]*=fromL+(gl-fromL)*t;r[i][j]*=fromR+(rr-fromR)*t}
     pl=max(pl,abs(l[i][j])/32768f);pr=max(pr,abs(r[i][j])/32768f)}
    if(i!=0)peakWindows[i].add(pl*32768f,pr*32768f)
    prevL[i]=finalL;prevR[i]=finalR;peakL[i]=pl;peakR[i]=pr;gr[i]=c.inserts.maxOfOrNull{chains[i].reductionDb(it.id)}?:0f
    if(allowed[i])for((to,level) in c.sends){if(!allowed[to]||(to==0&&!direct[i]))continue
     val align=sendAlign[i][to];for(j in 0 until n){align.push(l[i][j]*level,r[i][j]*level);l[to][j]+=align.left;r[to][j]+=align.right;if(to==0&&masterInputs!=null){masterInputs[i][j*2]+=align.left;masterInputs[i][j*2+1]+=align.right}}}
   }
   initialized=true
  }
  fun left(j:Int)=l[0][j];fun right(j:Int)=r[0][j]
  fun finalMasterMeter(a:Float,b:Float,legacyReduction:Float){peakL[0]=a;peakR[0]=b;gr[0]=max(gr[0],legacyReduction)}
  fun meters()=List(COUNT){Meter(peakL[it],peakR[it],gr[it])}
  /** Read and reset publication-window peaks; retained maximum and OVER remain until mixer reset. */
  fun readPeakWindow(master:PeakMeter.Reading)=List(COUNT){i->if(i==0)master else peakWindows[i].read()}
  fun reduction(i:Int,slot:String)=chains[i].reductionDb(slot)
  fun tuneReading(i:Int,slot:String)=chains[i].tuneReading(slot)
  fun copyTap(id:String,a:FloatArray,b:FloatArray,c:FloatArray,d:FloatArray,offset:Int,n:Int):Boolean{
   if(index(id)!=tapIndex||!captured)return false
   preL.copyInto(a,offset,0,n);preR.copyInto(b,offset,0,n);postL.copyInto(c,offset,0,n);postR.copyInto(d,offset,0,n);return true
  }
 }
}
