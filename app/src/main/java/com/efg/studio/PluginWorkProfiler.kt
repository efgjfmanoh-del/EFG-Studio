package com.efg.studio

/** Live worker only. Bounded per-slot timing; no cross-thread shared map. */
internal class PluginWorkProfiler {
 private class Stat(val kind:String){var count=0L;var total=0L;var max=0L}
 private val stats=LinkedHashMap<String,Stat>()
 private var reportTime=0L
 private var cached=""
 fun add(id:String,kind:String,ns:Long){
  if(ns<0)return
  val key=kind+":"+id
  val s=stats[key]?:if(stats.size<256)Stat(kind).also{stats[key]=it}else return
  s.count++;s.total+=ns;s.max=maxOf(s.max,ns)
 }
 fun report():String{
  val now=System.nanoTime()
  if(now-reportTime<1_000_000_000L)return cached
  reportTime=now
  // IDs intentionally omitted in exported telemetry; same kind can occupy multiple slots.
  cached=stats.values.sortedByDescending{it.max}.take(12).joinToString(";"){it.kind+":"+it.count+":"+it.total/it.count.coerceAtLeast(1)+":"+it.max}
  return cached
 }
 companion object{val current=ThreadLocal<PluginWorkProfiler>()}
}
