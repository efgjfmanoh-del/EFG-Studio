package com.efg.studio
object SongArrangement {
 const val MAX=200
 data class Marker(val id:String,val name:String,val ms:Int)
 fun ordered(markers:List<Marker>)=markers.sortedWith(compareBy<Marker>{it.ms}.thenBy{it.name})
 fun add(markers:List<Marker>,id:String,name:String,ms:Int):List<Marker>{
  require(markers.size<MAX&&id.isNotBlank()&&markers.none{it.id==id}&&name.isNotBlank())
  return ordered(markers+Marker(id,name.trim().take(48),ms.coerceIn(0,(Wav.MAX_MS-1))))
 }
 fun rename(markers:List<Marker>,id:String,name:String):List<Marker>{
  require(name.isNotBlank())
  return ordered(markers.map{if(it.id==id)it.copy(name=name.trim().take(48))else it})
 }
}
