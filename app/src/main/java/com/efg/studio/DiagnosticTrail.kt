package com.efg.studio

import org.json.JSONArray
import org.json.JSONObject

/** Only allowlisted technical state. No filenames, free text, audio or credentials. */
internal object DiagnosticTrail {
 private val keys=setOf("id","trackId","isBeat","gain","pan","muted","solo","start","hp","drive","trimIn","trimOut","sidechain","duck","inserts","clipGainDb","fadeInStart","fadeInFrames","fadeOutEnd","fadeOutFrames","mute","sends","fxBypass","sidechainLevel","gainAutomation","panAutomation","kind","enabled","a","b","c","attack","release","mix","bands","extra","extra2","model","blend","compressionBands","tuneExcluded","tuneHumanize","tuneExpression","type","hz","q","dynamic","threshold","range","ratio","makeup","frame","value","ms","position","masterOn","masterGain","masterCeiling","masterMode","bpm","meter","bufferFrames","latencyMs","captureMode","backend","capture24","automaticAudio","autoStableBuffer","metronome","snapMode","monitor","monitorDry","theme","hasAudio")
 private val technicalStrings=setOf("kind","type","model","masterMode","captureMode","backend","snapMode")
 private fun safe(value:Any?, key:String):Any = when(value){
  is JSONObject -> JSONObject().also{out->value.keys().asSequence().filter{it in keys||it.matches(Regex("[0-9]{1,2}"))}.sorted().forEach{k->out.put(k,safe(value.opt(k),k))}}
  is JSONArray -> JSONArray().also{out->for(i in 0 until value.length())out.put(safe(value.opt(i),key))}
  is Number,is Boolean -> DiagnosticReport.safeValue(value)
  is String -> when {
   key in technicalStrings && value.matches(Regex("[A-Za-z0-9_ -]{0,48}")) -> value
   key in setOf("id","trackId","sidechain") -> if(value.isEmpty()) "" else identifier(value)
   else -> JSONObject.NULL
  }
  else -> JSONObject.NULL
 }
 fun identifier(value:String):String=if(value.matches(Regex("[0-9a-fA-F-]{36}|mix:[0-9]{1,2}")))value else "ref-"+value.hashCode().toUInt().toString(16)
 fun state(lanes:JSONArray,channels:JSONArray,assignments:JSONObject,master:JSONObject):Map<String,String>{
  val result=linkedMapOf<String,String>()
  for(i in 0 until lanes.length()){val l=lanes.getJSONObject(i);val clean=safe(l,"") as JSONObject;clean.put("hasAudio",l.optString("file").isNotBlank());result["lane:"+identifier(l.optString("id"))]=clean.toString()}
  for(i in 0 until channels.length())result["channel:"+i]=safe(channels.getJSONObject(i),"").toString()
  assignments.keys().asSequence().sorted().forEach{key->result["routing:"+identifier(key)]=assignments.optInt(key).toString()}
  result["master"]=safe(master,"").toString()
  return result
 }
 fun changes(before:Map<String,String>,after:Map<String,String>):List<Triple<String,String?,String?>> =
  (before.keys+after.keys).sorted().mapNotNull{k->val old=before[k];val next=after[k];if(old==next)null else Triple(k,old,next)}
}
