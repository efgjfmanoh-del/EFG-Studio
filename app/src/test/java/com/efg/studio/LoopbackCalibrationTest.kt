package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class LoopbackCalibrationTest{
 private fun shifted(offset:Int):ShortArray{
  val src=LoopbackCalibration.reference();val out=ShortArray(src.size)
  for(i in src.indices){val j=i+offset;if(j in out.indices)out[j]=(src[i].toInt()/2).toShort()}
  return out
 }
 @Test fun positiveAndNegativePlacement(){
  val a=LoopbackCalibration.measure(shifted(1733));assertEquals(1733/48.0,a.medianMs,.001);assertEquals(0.0,a.spreadMs,.001);assertTrue(a.minCorrelation>.99)
  val b=LoopbackCalibration.measure(shifted(-431));assertEquals(-431/48.0,b.medianMs,.001)
 }
 @Test fun rejectsSilenceClippingAndDrift(){
  fun rejected(p:ShortArray){try{LoopbackCalibration.measure(p);fail("invalid accepted")}catch(_:IllegalArgumentException){}}
  rejected(ShortArray(LoopbackCalibration.FRAMES));rejected(shifted(200).also{it[5]=32767})
  val src=LoopbackCalibration.reference();val out=ShortArray(src.size)
  for(i in src.indices){val j=i+if(i<120000)480 else 960;if(j in out.indices)out[j]=src[i]}
  rejected(out)
 }
}
