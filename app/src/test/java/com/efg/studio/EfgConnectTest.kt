package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.*
import java.security.MessageDigest
import java.util.zip.*
import org.json.JSONObject
class EfgConnectTest{
 private val beat=byteArrayOf(1,2,3,4)
 private val hash=MessageDigest.getInstance("SHA-256").digest(beat).joinToString(""){String.format(java.util.Locale.ROOT,"%02x",it.toInt() and 255)}
 private fun manifest()=JSONObject("""{"schema":"efg.music-project.v1","protocolVersion":1,"direction":"toStudio","sourceApp":"com.lyriclab.efg.qa","title":"Verso","freeLyrics":"linha 1\nlinha 2","transferId":"11111111-1111-4111-8111-111111111111","projectId":"22222222-2222-4222-8222-222222222222","revisionId":"33333333-3333-4333-8333-333333333333","music":{"durationSeconds":10,"bpm":123.45,"meter":{"numerator":3,"denominator":4},"firstBarOffsetSeconds":0.25,"key":null},"bars":[{"bar":1,"startSeconds":0.25,"endSeconds":1.708,"text":"","section":""}],"markers":[{"id":"x","label":"Verso","startSeconds":0.25,"endSeconds":null}],"assets":{"beat":{"path":"beat/audio.wav","sizeBytes":4,"sha256":"HASH"}}}""".replace("HASH",hash))
 private fun archive(m:JSONObject,data:ByteArray=beat,extra:Boolean=false):ByteArray{
  val out=ByteArrayOutputStream();ZipOutputStream(out).use{zip->fun add(name:String,bytes:ByteArray){zip.putNextEntry(ZipEntry(name));zip.write(bytes);zip.closeEntry()};add("manifest.json",m.toString().toByteArray());add("beat/audio.wav",data);if(extra)add("../x",byteArrayOf(1))};return out.toByteArray()
 }
 @Test fun roundTripRetainsExactGridAndLyrics(){
  val dest=File.createTempFile("connect-test",".tmp")
  try{val m=EfgConnect.extract(ByteArrayInputStream(archive(manifest())),dest);assertArrayEquals(beat,dest.readBytes());assertEquals(123.45,m.bpm,.00001);assertEquals(3,m.meter);assertEquals(.25,m.offset,.001);assertEquals("linha 1\nlinha 2",m.lyrics);assertEquals(1,m.markers.size);assertEquals(.25,m.markers[0].seconds,.001)}finally{dest.delete()}
 }
 @Test fun rejectsBadHashAndExtraEntries(){
  for(bytes in listOf(archive(manifest(),byteArrayOf(0,2,3,4)),archive(manifest(),extra=true))){
   val dest=File.createTempFile("connect-test",".tmp")
   assertTrue(runCatching{EfgConnect.extract(ByteArrayInputStream(bytes),dest)}.isFailure);assertFalse(dest.exists())
  }
 }
 @Test fun returnPackagePreservesHashAndRevision(){
  val original=File.createTempFile("connect-original",".wav");val dest=File.createTempFile("connect-return",".zip")
  try{original.writeBytes(beat);val t="44444444-4444-4444-8444-444444444444";val rev="55555555-5555-4555-8555-555555555555"
   assertEquals("com.lyriclab.efg.qa",ConnectTransport.createReturn(manifest().toString(),"Novo",original,dest,t,rev))
   ZipInputStream(dest.inputStream()).use{z->assertEquals("manifest.json",z.nextEntry.name);val m=JSONObject(z.readBytes().toString(Charsets.UTF_8));assertEquals("toLyricLab",m.getString("direction"));assertEquals("33333333-3333-4333-8333-333333333333",m.getString("parentRevisionId"));assertEquals(rev,m.getString("revisionId"));assertEquals(hash,m.getJSONObject("assets").getJSONObject("beat").getString("sha256"));assertEquals("beat/audio.wav",z.nextEntry.name);assertArrayEquals(beat,z.readBytes());assertNull(z.nextEntry)}
   original.writeBytes(byteArrayOf(4,3,2,1));assertTrue(runCatching{ConnectTransport.createReturn(manifest().toString(),"Novo",original,dest,t,rev)}.isFailure);assertFalse(dest.exists())
  }finally{original.delete();dest.delete()}
 }
 @Test fun gridUsesOffsetAndDecimalTempo(){
  val ticks=MusicalGrid.ticks(0,3000,123,123.45,3,.25)
  assertEquals(250.0,ticks.first().ms,.001);assertTrue(ticks.first().bar);assertTrue(ticks[3].bar)
  assertEquals(12000,MusicalGrid.snapFrame(13000,123,MusicalGrid.Snap.BEAT,123.45,3,.25))
 }
}
