package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class MixRackTest{
 @Test fun assignmentSharedAndResetToMaster(){
  val original=MixRack.State();val linked=original.assign("vocal",3).assign("backing",3)
  assertEquals(0,original.assigned("vocal"));assertEquals(3,linked.assigned("vocal"));assertEquals(3,linked.assigned("backing"))
  val moved=linked.assign("vocal",16);assertEquals(16,moved.assigned("vocal"));assertEquals(3,moved.assigned("backing"))
  val reset=moved.assign("vocal",0);assertEquals(0,reset.assigned("vocal"));assertFalse(reset.assignments.containsKey("vocal"))
  try{reset.assign("vocal",17);fail("invalid route accepted")}catch(_:IllegalArgumentException){}
 }
 @Test fun linkedTracksReachSameChannelProcessor(){
  val s=MixRack.State().assign("vocal",3).assign("backing",3).edit(3){it.copy(gain=.5f)}
  val mixer=LiveDsp.Mixer(listOf("vocal","backing"),256);val input=arrayOf(FloatArray(256){1000f},FloatArray(256){2000f});val out=ShortArray(512)
  mixer.render(input,input,256,LiveDsp.Snapshot(mapOf("vocal" to LiveDsp.Control(gain=1f),"backing" to LiveDsp.Control(gain=1f)),rack=s),-1,false,out)
  assertEquals(1500,out.last().toInt())
 }

 @Test fun defaultDirectAndSendGain(){
  val state=MixRack.State();val e=MixRack.Engine(256);e.begin(state,256,"","");e.add(0,0,1000f,2000f);e.process(state,256);assertEquals(1000f,e.left(0),.01f)
  val s=state.edit(1){it.copy(sends=mapOf(2 to .5f))}.edit(2){it.copy(gain=.5f)}
  e.begin(s,256,"","");for(j in 0 until 256)e.add(1,j,1000f,1000f);e.process(s,256);assertEquals(250f,e.left(255),.01f)
 }
 @Test fun rejectsFeedbackAndSidechainCycles(){
  val s=MixRack.State().edit(1){it.copy(sends=mapOf(2 to 1f))}.edit(2){it.copy(sends=mapOf(1 to 1f))}
  try{s.order();fail("feedback accepted")}catch(_:IllegalArgumentException){}
  val t=MixRack.State().edit(1){it.copy(sidechain=2)}.edit(2){it.copy(sidechain=1)}
  try{t.order();fail("sidechain cycle accepted")}catch(_:IllegalArgumentException){}
 }
 @Test fun externalDetectorDoesNotMixAudio(){
  val comp=Inserts.newSlot("comp",Inserts.Kind.COMP).copy(a=-40f,b=10f,attack=.1f)
  val s=MixRack.State().edit(1){it.copy(sends=emptyMap())}.edit(2){it.copy(sidechain=1,inserts=listOf(comp))}
  val e=MixRack.Engine(256);repeat(4){e.begin(s,256,"","");for(j in 0 until 256){e.add(1,j,20000f,20000f);e.add(2,j,1000f,1000f)};e.process(s,256)}
  assertTrue(e.left(255) in 0f..500f);assertTrue(e.reduction(2,"comp")>6)
 }
 @Test fun soloExcludesDirectMasterAndKeepsGroupInputs(){
  val s=MixRack.State().edit(1){it.copy(sends=mapOf(2 to 1f))}.edit(2){it.copy(solo=true)}
  val e=MixRack.Engine(256);e.begin(s,256,"","");for(j in 0 until 256){e.add(0,j,9000f,9000f);e.add(1,j,1000f,1000f);e.add(3,j,5000f,5000f)};e.process(s,256)
  assertEquals(1000f,e.left(255),.01f)
 }
 @Test fun masterInsertAndAssignment(){
  val s=MixRack.State(assignments=mapOf("v" to 1)).edit(0){it.copy(inserts=listOf(Inserts.newSlot("lim",Inserts.Kind.LIMITER).copy(a=-6f)))}
  val e=LiveDsp.Mixer(listOf("v"),256);val inL=arrayOf(FloatArray(256){30000f});val out=ShortArray(512)
  e.render(inL,inL,256,LiveDsp.Snapshot(mapOf("v" to LiveDsp.Control(gain=1f)),rack=s),-1,false,out)
  assertTrue(out.all{it.toInt() in 0..16424})
 }
 @Test fun rackBypassPreservesIndividualEffectStates(){
  val eq=Inserts.newSlot("eq",Inserts.Kind.EQ).copy(a=-6f,b=-6f,c=-6f)
  val state=MixRack.State().edit(1){it.copy(inserts=listOf(eq))}
  val e=MixRack.Engine(4);e.begin(state,4,"","");e.add(1,0,10000f,10000f);e.process(state,4);assertEquals(5011.87f,e.left(0),.1f)
  val dry=state.edit(1){it.copy(fxBypass=true)};e.begin(dry,4,"","");e.add(1,0,10000f,10000f);e.process(dry,4);assertEquals(10000f,e.left(0),.01f);assertTrue(dry.channel(1).inserts.single().enabled)
 }
}
