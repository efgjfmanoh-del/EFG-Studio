package com.efg.studio
import org.junit.Test
import org.junit.Assert.*
import kotlin.math.*
class MasterDynamicsTest {
 @Test fun linkedPeakLimitAndRelease(){
  val p=MasterDynamics.Processor();p.configure(Wav.Master(true,6f,-1f,MasterDynamics.Mode.CLEAN))
  p.process(30000f,15000f)
  assertTrue(abs(p.left)<=29205f);assertEquals(p.left*.5f,p.right,.01f)
  val initial=p.reduction;p.process(100f,50f);assertTrue(p.reduction>initial&&p.reduction<1f)
  repeat(48000){p.process(100f,50f)};assertTrue(p.reduction>.99f)
 }
 @Test fun compressorReducesSustainedLevelWithoutChangingChannelBalance(){
  val p=MasterDynamics.Processor();p.configure(Wav.Master(true,0f,-1f,MasterDynamics.Mode.GLUE))
  repeat(48000){p.process(18000f,9000f)}
  assertTrue(p.left in 5000f..17999f);assertEquals(p.left*.5f,p.right,.01f)
 }

 @Test fun smoothKneeLinkedAndNoDelay(){
  val p=MasterDynamics.Processor();p.configure(Wav.Master(true,0f,-1f,MasterDynamics.Mode.GLUE));p.process(100f,-200f);assertEquals(100f,p.left,.001f);assertEquals(-200f,p.right,.001f)
  repeat(48000){i->p.process(if(i%2==0)45000f else -45000f,10000f);assertTrue(abs(p.left)<=29205f);assertEquals(abs(p.left)/4.5f,p.right,.02f)}
 }
}
