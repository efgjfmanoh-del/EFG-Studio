package com.efg.studio

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile
import org.junit.Assert.*
import org.junit.Test

class ProcessedStemExportTest {
 @Test fun actualBusContributionsRecombineWithLatencyAndSendGain(){
  val dir=kotlin.io.path.createTempDirectory().toFile()
  try{
   val a=File(dir,"a.wav");val b=File(dir,"b.wav")
   for((file,amp) in listOf(a to 1000f,b to 2000f))RandomAccessFile(file,"rw").use{f->
    Wav.header(f,1,2048);val raw=ByteArray(4096);PcmSamples.write(raw,0,amp,16);f.write(raw)
   }
   val tracks=listOf(Wav.Track(a,1f,0f,id="a"),Wav.Track(b,1f,0f,id="b"))
   val tune=Inserts.newSlot("t",Inserts.Kind.TUNE).copy(mix=0f)
   val rack=MixRack.State().assign("a",1).edit(1){it.copy(name="Vocal",inserts=listOf(tune),sends=mapOf(2 to 1f))}.edit(2){it.copy(name="Grupo",sends=mapOf(0 to .5f))}
   assertEquals(listOf(0,2),ProcessedStemExport.channels(tracks,rack))
   val zip=File(dir,"out.zip");ProcessedStemExport.render(tracks,zip,dir,Wav.Master(),rack)
   ZipFile(zip).use{z->
    fun read(name:String)=z.getInputStream(z.getEntry(name)).use{it.readBytes()}
    val direct=read("00-direto-master.wav");val bus=read("02-Grupo.wav");val master=read("master-final.wav")
    assertEquals(direct.size,master.size);assertEquals(bus.size,master.size)
    fun f(b:ByteArray,p:Int)=ByteBuffer.wrap(b,p,4).order(ByteOrder.LITTLE_ENDIAN).float
    assertEquals(2000f/32768f,f(direct,58),.000001f)
    assertEquals(500f/32768f,f(bus,58),.000001f)
    for(p in 58 until master.size step 4)assertEquals(f(master,p),f(direct,p)+f(bus,p),.000001f)
    assertNull(z.getEntry("01-Vocal.wav"))
   }
  }finally{dir.deleteRecursively()}
 }
}
