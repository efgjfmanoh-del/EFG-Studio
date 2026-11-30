package com.efg.studio

import java.io.*
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.json.JSONObject

/** Local-only A/B package. The original dry WAV is copied byte for byte; never rewritten. */
internal object DiagnosticAudioComparison {
 private fun add(zip:ZipOutputStream,name:String,file:File){
  require(file.isFile&&file.length()>0)
  zip.putNextEntry(ZipEntry(name));file.inputStream().buffered().use{it.copyTo(zip)};zip.closeEntry()
 }
 private fun verify(file:File,expected:Map<String,Long>){
  ZipFile(file).use{zip->
   require(zip.size()==expected.size)
   val buffer=ByteArray(65536)
   for((name,size) in expected){
    val entry=zip.getEntry(name)?:error("Missing "+name)
    require(entry.size==size)
    val crc=java.util.zip.CRC32();var bytes=0L
    zip.getInputStream(entry).use{input->while(true){val n=input.read(buffer);if(n<0)break;crc.update(buffer,0,n);bytes+=n}}
    require(bytes==size&&crc.value==entry.crc){"Invalid "+name}
   }
  }
 }
 private fun atomic(temp:File,destination:File){
  Files.move(temp.toPath(),destination.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
 }
 fun render(raw:File,tracks:List<Wav.Track>,master:Wav.Master,rack:MixRack.State,metadata:JSONObject,out:File,cache:File){
  val info=Wav.info(raw)
  require(tracks.any{it.file.canonicalFile==raw.canonicalFile})
  require(out.canonicalFile!=raw.canonicalFile)
  require(out.parentFile!!.isDirectory||out.parentFile!!.mkdirs())
  val work=Files.createTempDirectory(cache.toPath(),"efg-comparison-").toFile()
  val temp=File.createTempFile("comparison-",".partial",out.parentFile)
  try{
   val stems=File(work,"processed.zip")
   ProcessedStemExport.render(tracks,stems,cache,master,rack)
   metadata.put("raw_bits",info.bits).put("raw_channels",info.channels).put("raw_frames",info.frames).put("sample_rate",Wav.RATE).put("processed_format","IEEE Float32").put("comparison_scope","raw take versus current full graph; processed stems are routed bus contributions, not isolated vocal unless its bus is exclusive")
   val manifest=File(work,"comparison.json").apply{writeText(metadata.toString(2))}
   require(out.parentFile!!.usableSpace>=raw.length()+stems.length()+manifest.length()+1048576L){"Espaço insuficiente"}
   ZipOutputStream(temp.outputStream().buffered()).use{zip->zip.setLevel(1);add(zip,"raw-vocal.wav",raw);add(zip,"processed.zip",stems);add(zip,"comparison.json",manifest)}
   verify(temp,mapOf("raw-vocal.wav" to raw.length(),"processed.zip" to stems.length(),"comparison.json" to manifest.length()))
   atomic(temp,out)
  }finally{temp.delete();work.deleteRecursively()}
 }
 fun withReport(comparison:File,report:File,out:File){
  require(!out.exists())
  val temp=File.createTempFile("comparison-",".partial",out.parentFile)
  try{
   ZipOutputStream(temp.outputStream().buffered()).use{zip->zip.setLevel(1);add(zip,"audio-comparison.zip",comparison);add(zip,"diagnostics.jsonl",report)}
   verify(temp,mapOf("audio-comparison.zip" to comparison.length(),"diagnostics.jsonl" to report.length()))
   atomic(temp,out)
  }finally{temp.delete()}
 }
}
