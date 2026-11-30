package com.efg.studio

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class CaptureIsolation121Test {
 @Test fun producerCanPersistBeforeConsumerReads(){
  val first=CountDownLatch(1)
  var next=0
  val p=CaptureReadPump(4,false,8,readSource={s,_,n->Thread.sleep(5);repeat(n){s[it]=(next++).toShort()};first.countDown();n},threadName="test-oboe-producer")
  try{assertTrue(first.await(2,TimeUnit.SECONDS));val shorts=ShortArray(4);assertEquals(4,p.read(shorts,FloatArray(4),4));assertArrayEquals(shortArrayOf(0,1,2,3),shorts)}
  finally{p.requestStop();p.awaitStop()}
 }
 @Test fun clockRateNeedsSufficientMonotonicEvidence(){
  val r=TakeTiming.RateDiagnostics();r.add(0,1_000_000_000L);r.add(48000,2_000_000_000L);assertNull(r.hz());r.add(480048,11_000_000_000L);assertEquals(48004.8,r.hz()!!,0.001)
  r.add(1,12_000_000_000L);assertEquals(48004.8,r.hz()!!,0.001)
 }
 @Test fun rejectsImpossibleClockRate(){
  val r=TakeTiming.RateDiagnostics();r.add(0,1_000_000_000L);r.add(441000,11_000_000_000L);assertNull(r.hz())
 }
}
