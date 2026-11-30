package com.efg.studio

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicLong
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.ThreadFactory

/** Bounded local event history. Never stores PCM, lyrics, paths, tokens or project names.
 * Disk writes run off the audio worker and main thread. */
internal class AudioDiagnostics private constructor(private val directory:File,private val version:String){
 private val lock=Any()
 private val current=File(directory,"audio-events.jsonl")
 private val previous=File(directory,"audio-events.previous.jsonl")
 private val crash=File(directory,"last-java-crash.jsonl")
 private val incidents=File(directory,"audio-incidents.jsonl")
 private val oldIncidents=File(directory,"audio-incidents.previous.jsonl")
 private val recent=ArrayDeque<String>(64)
 private val dropped=AtomicLong()
 private val stateHistory=linkedMapOf<String,String>()
 private val executor=ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,ArrayBlockingQueue<Runnable>(512),ThreadFactory{r->Thread(r,"EFG-diagnostic-io").apply{isDaemon=true}},ThreadPoolExecutor.AbortPolicy())
 private fun line(kind:String,fields:Map<String,Any?>,utc:Long=System.currentTimeMillis(),mono:Long=SystemClock.elapsedRealtime()):String=JSONObject().put("utc_ms",utc).put("elapsed_ms",mono).put("version",version).put("event",kind).apply{fields.forEach{(k,v)->put(k,DiagnosticReport.safeValue(v))}}.toString()+"\n"
 private fun rotate(file:File,old:File,max:Long){if(file.length()>=max){old.delete();if(!file.renameTo(old))file.delete()}}
 fun event(kind:String,vararg fields:Pair<String,Any?>)=enqueue(kind,fields.toMap(),false)
 fun incident(kind:String,vararg fields:Pair<String,Any?>)=enqueue(kind,fields.toMap(),true)
 private fun enqueue(kind:String,data:Map<String,Any?>,incident:Boolean){
  val utc=System.currentTimeMillis();val mono=SystemClock.elapsedRealtime()
  try{executor.execute{runCatching{synchronized(lock){append(kind,data,incident,utc,mono)}}.onFailure{dropped.incrementAndGet()}}}catch(_:RejectedExecutionException){dropped.incrementAndGet()}
 }
 fun actionState(project:String,session:String,position:Int,lanes:String,channels:String,assignments:String,master:String){
  val utc=System.currentTimeMillis();val mono=SystemClock.elapsedRealtime()
  try{executor.execute{runCatching{synchronized(lock){
   val next=DiagnosticTrail.state(org.json.JSONArray(lanes),org.json.JSONArray(channels),JSONObject(assignments),JSONObject(master))
   val scope=DiagnosticTrail.identifier(project)
   if(stateHistory["scope"]!=scope){stateHistory.clear();stateHistory["scope"]=scope}
   val old=stateHistory.filterKeys{it!="scope"}
   DiagnosticTrail.changes(old,next).forEach{(target,before,after)->append("state_change",mapOf("project" to scope,"session" to session,"position_ms" to position,"target" to target,"before" to before,"after" to after),false,utc,mono)}
   stateHistory.clear();stateHistory.putAll(next);stateHistory["scope"]=scope
  }}.onFailure{dropped.incrementAndGet()}}}catch(_:RejectedExecutionException){dropped.incrementAndGet()}
 }
 private fun append(kind:String,data:Map<String,Any?>,incident:Boolean,utc:Long,mono:Long){
   directory.mkdirs();rotate(current,previous,4*1024*1024)
   val entry=line(kind,data,utc,mono)
   val context=if(incident)recent.takeLast(32)else emptyList()
   if(recent.size>=64)recent.removeFirst();recent.addLast(entry)
   if(incident){
    rotate(incidents,oldIncidents,1024*1024)
    incidents.appendText(line("incident_context_begin",mapOf("trigger" to kind,"count" to context.size),utc,mono)+context.joinToString("")+entry+line("incident_context_end",emptyMap(),utc,mono))
   }
   current.appendText(entry)
 }
 fun export(open:()->OutputStream?,read:()->java.io.InputStream?,finished:(DiagnosticReport.Result)->Unit){
  try{executor.execute{
   val result=runCatching{
    val snapshot=synchronized(lock){
     val header=line("report",mapOf("schema" to 4,"retention" to "rotating local history; old records may expire","android_sdk" to Build.VERSION.SDK_INT,"privacy" to "no audio content","diagnostic_dropped" to dropped.get()))
     DiagnosticReport.build(header,listOf(oldIncidents,incidents,previous,current,crash),recent.toList())
    }
    DiagnosticReport.writeVerified(snapshot,open,read)
   }.getOrElse{DiagnosticReport.Result(error="snapshot_failed")}
   finished(result)
  }}catch(_:RejectedExecutionException){finished(DiagnosticReport.Result(error="queue_busy"))}
 }
 private fun installCrashHandler(){
  val delegate=Thread.getDefaultUncaughtExceptionHandler()
  Thread.setDefaultUncaughtExceptionHandler{thread,error->
   runCatching{
    directory.mkdirs()
    // Fixed-size separate last crash file; no exception message or user filenames.
    val frames=error.stackTrace.filter{it.className.startsWith("com.efg.studio")}.take(20).map{it.className+"."+it.methodName+":"+it.lineNumber}
    crash.writeText(line("java_crash",mapOf("exception" to error.javaClass.name,"frames" to frames.joinToString("|"))))
   }
   if(delegate!=null)delegate.uncaughtException(thread,error) else {android.os.Process.killProcess(android.os.Process.myPid());kotlin.system.exitProcess(10)}
  }
 }
 private fun previousExit(context:Context){
  if(Build.VERSION.SDK_INT<30)return
  executor.execute{runCatching{
   val prefs=context.getSharedPreferences("efg-diagnostics",Context.MODE_PRIVATE)
   val last=prefs.getLong("exit_seen",0L)
   val am=context.getSystemService(ActivityManager::class.java)
   val exits=am.getHistoricalProcessExitReasons(context.packageName,0,8).filter{it.timestamp>last}.sortedBy{it.timestamp}
   for(e in exits)event("process_exit","exit_utc_ms" to e.timestamp,"reason_code" to e.reason,"status_code" to e.status,"importance" to e.importance,"pss_kb" to e.pss,"rss_kb" to e.rss)
   exits.lastOrNull()?.let{prefs.edit().putLong("exit_seen",it.timestamp).apply()}
  }}
 }
 companion object{
  @Volatile private var instance:AudioDiagnostics?=null
  @Synchronized fun get(context:Context):AudioDiagnostics{
   instance?.let{return it}
   val app=context.applicationContext
   val version=runCatching{app.packageManager.getPackageInfo(app.packageName,0).versionName.orEmpty()}.getOrDefault("unknown")
   return AudioDiagnostics(File(app.filesDir,"diagnostics"),version).also{instance=it;it.installCrashHandler();it.previousExit(app)}
  }
 }
}
