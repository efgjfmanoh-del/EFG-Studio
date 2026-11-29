package com.efg.studio
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import org.json.JSONObject
/** Explicit saves are immutable metadata snapshots; source audio remains in filesDir. */
object ProjectRevisions {
 // Legacy pattern keys remain opaque metadata for historical revisions; no generator reads them.
 val keys=setOf("markers","lyrics","bpm","exactBpm","meter","firstBarOffset","musicalRuler","snapMode","metronome","songKey","beatImportNote","inputChoice","outputChoice","latencyMs","autoTakeTiming","bufferFrames","captureMode","audioBackend","capture24","autoStableBuffer","cursor","connectWorking","connectOriginal","rack","lanes","selected","masterOn","masterGain","masterCeiling","masterMode","connectManifest","drumPattern","notePattern")
 data class Entry(val file:File,val created:Long,val name:String)
 fun key(project:String,key:String)=if(project=="legacy")key else "project."+project+"."+key
 private fun folder(root:File,project:String):File {require(project.matches(Regex("[A-Za-z0-9_-]{1,100}")));return File(File(root,"project-revisions"),project)}
 fun write(root:File,project:String,name:String,all:Map<String,*>,now:Long=System.currentTimeMillis()):Entry{
  val dir=folder(root,project);check(dir.isDirectory||dir.mkdirs())
  val values=JSONObject()
  for(k in keys){val value=all[key(project,k)]?:continue;val type=when(value){is String->"string";is Boolean->"bool";is Int->"int";is Float->"float";is Long->"long";else->continue};values.put(k,JSONObject().put("type",type).put("value",value))}
  val snapshot=JSONObject().put("schema",1).put("project",project).put("name",name.take(64)).put("created",now).put("values",values)
  val dest=File(dir,now.toString()+"-"+UUID.randomUUID()+".json");val temp=File(dir,dest.name+".tmp")
  try{FileOutputStream(temp).use{it.write(snapshot.toString().toByteArray(Charsets.UTF_8));it.fd.sync()};check(temp.renameTo(dest))}finally{temp.delete()}
  return Entry(dest,now,name)
 }
 fun list(root:File,project:String):List<Entry> = folder(root,project).listFiles().orEmpty().filter{it.extension=="json"}.mapNotNull{f->runCatching{val j=JSONObject(f.readText());require(j.getInt("schema")==1&&j.getString("project")==project);Entry(f,j.getLong("created"),j.getString("name"))}.getOrNull()}.sortedByDescending{it.created}
 fun read(root:File,project:String,file:File):Map<String,Any>{
  require(file.canonicalFile.parentFile==folder(root,project).canonicalFile&&file.extension=="json")
  val j=JSONObject(file.readText());require(j.getInt("schema")==1&&j.getString("project")==project)
  val raw=j.getJSONObject("values");val values=linkedMapOf<String,Any>()
  for(k in raw.keys()){require(k in keys);val v=raw.getJSONObject(k);values[k]=when(v.getString("type")){"string"->v.getString("value");"bool"->v.getBoolean("value");"int"->v.getInt("value");"float"->v.getDouble("value").toFloat().also{require(it.isFinite())};"long"->v.getLong("value");else->error("Tipo de histórico inválido")}}
  val lanes=org.json.JSONArray(values["lanes"] as? String?:"[]")
  fun verify(o:JSONObject){val name=o.optString("file");if(name.isNotBlank()){require(File(name).name==name);Wav.info(File(root,name))};val tune=o.optString("tuneSource");if(name.startsWith("tune-")&&tune.isNotBlank()){require(File(tune).name==tune);Wav.info(File(root,tune))};o.optJSONObject("frozenSource")?.let{verify(it)}}
  for(i in 0 until lanes.length())verify(lanes.getJSONObject(i))
  return values
 }
}
