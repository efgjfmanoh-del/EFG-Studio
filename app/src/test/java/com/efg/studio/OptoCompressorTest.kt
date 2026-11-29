package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class OptoCompressorTest {
 @Test fun independentOpticalInsertControlsSignalAndBypasses(){
  val slot=Inserts.newSlot("op",Inserts.Kind.OPTO).copy(a=70f)
  fun run(s:Inserts.Slot):Pair<Float,Float>{val chain=Inserts.Chain();val l=FloatArray(48000){12000f};chain.process(listOf(s),l,l.copyOf(),l.size);val gr=chain.reductionDb(s.id);chain.close();return l.last() to gr}
  val on=run(slot);val off=run(slot.copy(enabled=false));val dry=run(slot.copy(mix=0f));val zero=run(slot.copy(a=0f));val limit=run(slot.copy(c=1f))
  assertTrue(on.first<off.first*.7f&&on.second>3f);assertEquals(12000f,off.first,.01f);assertEquals(12000f,dry.first,.01f);assertEquals(12000f,zero.first,.01f);assertTrue(limit.second>on.second)
 }
 @Test fun sustainedSignalHasSlowOpticalRecovery(){
  val p=OptoCompressor.Processor();val s=Inserts.newSlot("op",Inserts.Kind.OPTO).copy(a=70f)
  val l=FloatArray(48000){16000f};p.process(s,l,l.copyOf(),l.size);val before=p.reduction
  val silence=FloatArray(12000);p.process(s,silence,silence.copyOf(),silence.size);assertTrue(p.reduction>0f&&p.reduction<before)
 }
}
