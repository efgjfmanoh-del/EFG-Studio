package com.efg.studio

import android.app.ActivityManager
import android.content.Context
import android.os.Build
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
 private val executor=ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,ArrayBlockingQueue<Runnable>(128),ThreadFactory{r->Thread(r,"EFG-diagnostic-io").apply{isDaemon=true}},ThreadPoolExecutor.DiscardPolicy())
 private fun line(kind:String,fields:Map<String,Any?>):String=JSONObject().put("utc_ms",System.currentTimeMillis()).put("version",version).put("event",kind).apply{fields.forEach{(k,v)->put(k,v?:JSONObject.NULL)}}.toString()+"\n"
 fun event(kind:String,vararg fields:Pair<String,Any?>){
  val data=fields.toMap()
  executor.execute{runCatching{synchronized(lock){
   directory.mkdirs()
   if(current.length()>=512*1024){previous.delete();if(!current.renameTo(previous))current.delete()}
   current.appendText(line(kind,data))
  }}}
 }
 fun export(open:()->OutputStream?,finished:(Boolean)->Unit){
  executor.execute{
   val success=runCatching{synchronized(lock){
    val target=open()?:error("Output unavailable")
    target.use{out->
     out.write(line("report",mapOf("schema" to 1,"android_sdk" to Build.VERSION.SDK_INT,"privacy" to "no audio content")).toByteArray())
     for(file in listOf(previous,current,crash))if(file.isFile)file.inputStream().use{it.copyTo(out)}
    }
   }}.isSuccess
   finished(success)
  }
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
   for(e in exits)event("process_exit","exit_utc_ms" to e.timestamp,"reason_code" to e.reason,"status_code" to e.status,"importance" to e.importance)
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
