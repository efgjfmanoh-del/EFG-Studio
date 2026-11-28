package com.efg.studio
import org.junit.Assert.*
import org.junit.Test
class ArrangementTest{
 @Test fun markersSortAndDoNotMoveWhenRenamed(){
  val a=Arrangement.add(emptyList(),"a","Refrão",2000)
  val b=Arrangement.add(a,"b","Intro",0)
  assertEquals(listOf("b","a"),b.map{it.id})
  val c=Arrangement.rename(b,"a","Verso");assertEquals(2000,c[1].ms);assertEquals("Verso",c[1].name)
 }
}
