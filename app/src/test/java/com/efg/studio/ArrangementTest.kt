package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class ArrangementTest{
 @Test fun markersSortAndDoNotMoveWhenRenamed(){
  val a=SongArrangement.add(emptyList(),"a","Refrão",2000)
  val b=SongArrangement.add(a,"b","Intro",0)
  assertEquals(listOf("b","a"),b.map{it.id})
  val c=SongArrangement.rename(b,"a","Verso");assertEquals(2000,c[1].ms);assertEquals("Verso",c[1].name)
 }
}
