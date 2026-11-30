package com.efg.studio

import java.io.*
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.json.JSONObject
import org.json.JSONArray

/** Local-only A/B package. The original dry WAV is copied byte for byte; never rewritten. */
internal object DiagnosticAudioComparison {
 data class Source(val file:File,val provenance:String,val clipIds:List<String> = emptyList(),val trackIds:List<String> = emptyList(),val activeClipIds:List<String> = emptyList())
 fun resolveSource(root:File,current:String,tuneSource:String=""):Source? {
  fun local(name:String):File? {
   if(name.isBlank()||File(name).name!=name||!name.endsWith(".wav",true))return null
   val f=File(root,name)
   return f.takeIf{it.isFile&&it.canonicalFile.parentFile==root.canonicalFile}
  }
  val original=if(current.startsWith("tune-"))local(tuneSource)else null
  val f=original?:local(current)?:return null
  val provenance=when{
   f.name.matches(Regex("take-[0-9a-fA-F-]+[.]wav"))->"recorded_take"
   f.name.startsWith("audio-")||f.name.startsWith("connect-")->"imported_source_raw_unverified"
   else->"current_source_original_unverified"
  }
  return Source(f,provenance)
 }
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
  render(listOf(Source(raw,"recorded_take",tracks.filter{it.file.canonicalFile==raw.canonicalFile}.map{it.id},activeClipIds=tracks.filter{it.file.canonicalFile==raw.canonicalFile}.map{it.id})),tracks,master,rack,metadata,out,cache)
 }
 fun render(sources:List<Source>,tracks:List<Wav.Track>,master:Wav.Master,rack:MixRack.State,metadata:JSONObject,out:File,cache:File){
  require(sources.isNotEmpty()&&sources.size<=32&&tracks.isNotEmpty())
  require(sources.map{it.file.canonicalPath}.distinct().size==sources.size)
  require(sources.any{src->src.activeClipIds.any{id->tracks.any{it.id==id}}})
  require(sources.none{it.file.canonicalFile==out.canonicalFile})
  val infos=sources.map{Wav.info(it.file)}
  require(out.parentFile!!.isDirectory||out.parentFile!!.mkdirs())
  val work=Files.createTempDirectory(cache.toPath(),"efg-comparison-").toFile()
  val temp=File.createTempFile("comparison-",".partial",out.parentFile)
  try{
   val stems=File(work,"processed.zip")
   val masterAnalysis=File(work,"master-forensics.json")
   ProcessedStemExport.render(tracks,stems,cache,master,rack,masterAnalysis)
   val entries=linkedMapOf<String,File>()
   entries["forensics/master-final.json"]=masterAnalysis
   val descriptors=JSONArray()
   sources.forEachIndexed{i,src->
    val info=infos[i]
    val prefix=if(src.provenance=="recorded_take")"raw-vocal" else "source-unverified"
    val name=if(sources.size==1)"$prefix.wav" else "originals/"+prefix+"-"+(i+1).toString().padStart(2,'0')+".wav"
    entries[name]=src.file
    val forensicName="forensics/source-"+(i+1).toString().padStart(2,'0')+".json"
    val forensicFile=File(work,"forensic-"+i+".json").apply{writeText(AudioForensics.analyze(src.file).toString(2))}
    entries[forensicName]=forensicFile
    descriptors.put(JSONObject().put("forensics",forensicName).put("entry",name).put("provenance",src.provenance).put("bits",info.bits).put("channels",info.channels).put("frames",info.frames).put("clip_ids",JSONArray(src.clipIds)).put("track_ids",JSONArray(src.trackIds)).put("active_clip_ids",JSONArray(src.activeClipIds)))
   }
   metadata.put("schema",4).put("master_forensics","forensics/master-final.json").put("sources",descriptors).put("sample_rate",Wav.RATE).put("processed_format","IEEE Float32").put("comparison_scope","selected or all vocal sources versus current full graph; processed stems are routed bus contributions, not isolated vocal unless its bus is exclusive; muted sources are not audible in render")
   val manifest=File(work,"comparison.json").apply{writeText(metadata.toString(2))}
   entries["processed.zip"]=stems;entries["comparison.json"]=manifest
   require(out.parentFile!!.usableSpace>=entries.values.sumOf{it.length()}+1048576L){"Espaço insuficiente"}
   ZipOutputStream(temp.outputStream().buffered()).use{zip->zip.setLevel(1);entries.forEach{(name,file)->add(zip,name,file)}}
   verify(temp,entries.mapValues{it.value.length()})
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
