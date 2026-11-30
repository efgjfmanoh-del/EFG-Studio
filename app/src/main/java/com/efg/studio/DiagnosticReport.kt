package com.efg.studio

import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.ByteArrayOutputStream
import org.json.JSONObject

/** Bounded, validated JSONL snapshot and exact post-close readback. */
internal object DiagnosticReport {
 const val MAX_BYTES=16*1024*1024
 data class Result(val bytes:Int=0,val records:Int=0,val error:String?=null){val ok get()=error==null&&bytes>0}
 data class Snapshot(val data:ByteArray,val records:Int)
 fun build(header:String,files:List<File>,memory:List<String> = emptyList()):Snapshot{
  val out=ByteArrayOutputStream()
  var records=0
  val seen=HashSet<String>()
  data class Entry(val utc:Long,val mono:Long,val bytes:ByteArray)
  val events=ArrayList<Entry>()
  var totalBytes=0
  fun add(raw:String){
   if(raw.isBlank())return
   val objectLine=runCatching{JSONObject(raw)}.getOrNull()?:return
   if(!objectLine.has("event"))return
   val normalized=objectLine.toString()
   if(objectLine.optString("event") in setOf("incident_context_begin","incident_context_end")||!seen.add(normalized))return
   val bytes=(normalized+"\n").toByteArray(Charsets.UTF_8)
   require(totalBytes+bytes.size<=MAX_BYTES){"report_too_large"}
   totalBytes+=bytes.size
   if(records==0)out.write(bytes)else events.add(Entry(objectLine.optLong("utc_ms",Long.MAX_VALUE),objectLine.optLong("elapsed_ms",Long.MAX_VALUE),bytes))
   records++
  }
  add(header)
  require(records==1){"report_header_invalid"}
  for(file in files)if(file.isFile)file.bufferedReader(Charsets.UTF_8).useLines{lines->lines.forEach{add(it)}}
  if(records==1)memory.forEach{add(it)}
  events.sortedWith(compareBy<Entry>{it.utc}.thenBy{it.mono}).forEach{out.write(it.bytes)}
  return Snapshot(out.toByteArray(),records-1)
 }
 fun writeVerified(snapshot:Snapshot,open:()->OutputStream?,read:()->InputStream?):Result{
  if(snapshot.data.isEmpty())return Result(error="empty_snapshot")
  try{val output=open()?:return Result(error="output_unavailable");output.use{it.write(snapshot.data);it.flush()}}catch(_:Exception){return Result(error="write_failed")}
  try{
   val input=read()?:return Result(error="readback_unavailable")
   input.use{source->
    val buffer=ByteArray(8192);var offset=0
    while(offset<snapshot.data.size){
     val n=source.read(buffer,0,minOf(buffer.size,snapshot.data.size-offset))
     if(n<=0)return Result(error="incomplete_file")
     for(i in 0 until n)if(buffer[i]!=snapshot.data[offset+i])return Result(error="content_mismatch")
     offset+=n
    }
    if(source.read()!=-1)return Result(error="unexpected_tail")
   }
  }catch(_:Exception){return Result(error="readback_failed")}
  return Result(snapshot.data.size,snapshot.records)
 }
 fun privateOutput(file:File):OutputStream {
  require(file.parentFile?.let{it.isDirectory||it.mkdirs()}==true)
  val stream=java.io.FileOutputStream(file)
  return object:java.io.FilterOutputStream(stream){
   override fun write(b:ByteArray,off:Int,len:Int){stream.write(b,off,len)}
   override fun close(){try{stream.flush();stream.fd.sync()}finally{stream.close()}}
  }
 }
 fun loadVerified(file:File,result:Result):Snapshot {
  require(result.ok&&file.length()==result.bytes.toLong()&&result.bytes in 1..MAX_BYTES)
  val bytes=file.readBytes();require(bytes.size==result.bytes)
  return Snapshot(bytes,result.records)
 }
 fun safeValue(value:Any?):Any=when(value){null->JSONObject.NULL;is Double->if(value.isFinite())value else JSONObject.NULL;is Float->if(value.isFinite())value else JSONObject.NULL;else->value}
}
