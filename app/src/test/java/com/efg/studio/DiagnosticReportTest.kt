package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import java.io.OutputStream
import java.io.File
import org.json.JSONObject
class DiagnosticReportTest {
 private val header="""{"event":"report","schema":2}"""
 @Test fun reportIncludesEventsAndVerifiesWrittenBytes(){
  val file=File.createTempFile("efg-events",".jsonl")
  try{file.writeText("""{"event":"app_open"}"""+"\n"+"""{"event":"audible_artifact_marker","xruns":2}"""+"\n"+"broken trailing line")
   val snap=DiagnosticReport.build(header,listOf(file));assertEquals(2,snap.records)
   val out=ByteArrayOutputStream()
   val result=DiagnosticReport.writeVerified(snap,{out},{ByteArrayInputStream(out.toByteArray())})
   assertTrue(result.ok);assertTrue(result.bytes>0);assertEquals(2,result.records);assertArrayEquals(snap.data,out.toByteArray())
  }finally{file.delete()}
 }
 @Test fun repeatedIncidentContextIsExportedOnlyOnce(){
  val file=File.createTempFile("efg-duplicate",".jsonl")
  try{val entry="""{"event":"audio_incident","utc_ms":10}""";file.writeText("""{"event":"incident_context_begin"}"""+"\n"+entry+"\n"+entry+"\n"+"""{"event":"incident_context_end"}""");val snap=DiagnosticReport.build(header,listOf(file));assertEquals(1,snap.records)}finally{file.delete()}
 }
 @Test fun silentDiscardAndTruncationNeverReportSuccess(){
  val snap=DiagnosticReport.build(header,emptyList())
  val discard=object:OutputStream(){override fun write(b:Int){}}
  assertEquals("incomplete_file",DiagnosticReport.writeVerified(snap,{discard},{ByteArrayInputStream(ByteArray(0))}).error)
  assertEquals("incomplete_file",DiagnosticReport.writeVerified(snap,{discard},{ByteArrayInputStream(snap.data.copyOf(snap.data.size-1))}).error)
  assertEquals("content_mismatch",DiagnosticReport.writeVerified(snap,{discard},{ByteArrayInputStream(ByteArray(snap.data.size))}).error)
  assertEquals("unexpected_tail",DiagnosticReport.writeVerified(snap,{discard},{ByteArrayInputStream(snap.data+byteArrayOf(1))}).error)
  assertEquals("readback_unavailable",DiagnosticReport.writeVerified(snap,{discard},{null}).error)
  assertEquals("output_unavailable",DiagnosticReport.writeVerified(snap,{null},{null}).error)
 }
 @Test fun privateReportCanBeSharedWithoutDocumentProvider(){
  val dir=java.nio.file.Files.createTempDirectory("efg-private-report").toFile()
  try{
   val file=File(dir,"share/report.txt")
   val snap=DiagnosticReport.build(header,emptyList(),listOf("""{"event":"audio_incident","xruns":2}"""))
   val result=DiagnosticReport.writeVerified(snap,{DiagnosticReport.privateOutput(file)},{file.inputStream()})
   assertTrue(result.ok);assertTrue(file.length()>0);assertEquals(1,result.records)
   assertArrayEquals(snap.data,DiagnosticReport.loadVerified(file,result).data)
   file.writeBytes(ByteArray(0))
   assertTrue(runCatching{DiagnosticReport.loadVerified(file,result)}.isFailure)
  }finally{dir.deleteRecursively()}
 }
 @Test fun incidentCopiesAreDeduplicatedAndChronologicallySorted(){
  val a=File.createTempFile("efg-incidents",".jsonl");val b=File.createTempFile("efg-history",".jsonl")
  try{val late="""{"event":"audio_incident","utc_ms":30,"elapsed_ms":30}""";val early="""{"event":"session_start","utc_ms":10,"elapsed_ms":10}""";a.writeText(late+"\n"+early);b.writeText(early+"\n"+"""{"event":"audio_snapshot","utc_ms":20,"elapsed_ms":20}""");val snap=DiagnosticReport.build(header,listOf(a,b));val rows=snap.data.toString(Charsets.UTF_8).trim().lines().map{JSONObject(it)};assertEquals("report",rows.first().getString("event"));assertEquals(listOf(10L,20L,30L),rows.drop(1).map{it.getLong("utc_ms")});assertEquals(3,snap.records)}finally{a.delete();b.delete()}
 }
 @Test fun headerOnlyIsExplicitAndMemoryFallbackWorks(){
  val headerOnly=DiagnosticReport.build(header,emptyList());assertEquals(0,headerOnly.records);assertTrue(headerOnly.data.isNotEmpty())
  val snap=DiagnosticReport.build(header,emptyList(),listOf("""{"event":"session_start"}"""));assertEquals(1,snap.records)
  assertSame(JSONObject.NULL,DiagnosticReport.safeValue(Double.NaN));assertSame(JSONObject.NULL,DiagnosticReport.safeValue(Float.POSITIVE_INFINITY))
 }
}
