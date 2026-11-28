package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class BeatIntelligenceTest{
 @Test fun importedBeatSetsOnlyConclusiveValues(){
  val detected=BeatIntelligence.Result(96,.8f,"A menor",.2f)
  val a=BeatImportPolicy.resolve(120,120.0,"Não definida",detected)
  assertEquals(96,a.bpm);assertEquals(96.0,a.exactBpm,.0001);assertEquals("A menor",a.key)
  val uncertain=BeatImportPolicy.resolve(123,123.45,"G maior",BeatIntelligence.Result(null,0f,"C maior",.2f))
  assertEquals(123,uncertain.bpm);assertEquals(123.45,uncertain.exactBpm,.0001);assertEquals("C maior",uncertain.key)
  assertTrue(uncertain.note.contains("BPM inconclusivo"))
  val silent=BeatImportPolicy.resolve(120,120.0,"Não definida",null)
  assertEquals(120,silent.bpm);assertEquals("Não definida",silent.key);assertTrue(silent.note.contains("Tom inconclusivo"))
  assertTrue(BeatImportPolicy.isBeatPreset("Instrumental"));assertTrue(BeatImportPolicy.isBeatPreset("Beat"))
  assertFalse(BeatImportPolicy.isBeatPreset("Vocal principal"));assertFalse(BeatImportPolicy.isBeatPreset("Sample"))
 }
 @Test fun realPcmBeatRunsThroughAudioAnalysis(){
  val f=java.io.File.createTempFile("beat-auto",".wav")
  try{
   java.io.RandomAccessFile(f,"rw").use{w->
    val count=48000*12;Wav.header(w,1,count)
    val bytes=ByteArray(count*2)
    for(i in 0 until count){
     val phase=i%24000
     val tone=if(phase<960)(kotlin.math.sin(2*kotlin.math.PI*2000*phase/48000)*16000).toInt() else 0
     bytes[i*2]=tone.toByte();bytes[i*2+1]=(tone shr 8).toByte()
    }
    w.write(bytes)
   }
   val a=BeatIntelligence.analyze(f);assertEquals(120,a.bpm)
   assertEquals(120,BeatImportPolicy.resolve(100,100.0,"Não definida",a).bpm)
  }finally{f.delete()}
 }
 @Test fun pulseTrainAndSilence(){
  val x=FloatArray(2000){if(it%50==0)1f else 0f}
  assertEquals(120,BeatIntelligence.tempo(x).first)
  assertNull(BeatIntelligence.tempo(FloatArray(2000)).first)
 }
 @Test fun tonalProfileAndAmbiguity(){
  assertEquals("C maior",BeatIntelligence.key(doubleArrayOf(6.35,2.23,3.48,2.33,4.38,4.09,2.52,5.19,2.39,3.66,2.29,2.88)).first)
  assertNull(BeatIntelligence.key(DoubleArray(12){1.0}).first)
 }
}
