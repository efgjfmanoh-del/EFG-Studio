package com.efg.studio
import kotlin.math.*
import org.junit.Test
import org.junit.Assert.*
class TuneGraphTest{
 @Test fun groupsReliableContiguousNotes(){
  val f=listOf(25,50,75,125,150,175).map{VocalPitch.Frame(it,220.0,.95)}+VocalPitch.Frame(200,220.0,.3)+listOf(225,250,275).map{VocalPitch.Frame(it,246.94,.95)}
  val notes=TuneGraph.notes(VocalPitch.Result(f,300,12))
  assertEquals(listOf(TuneGraph.Note(25,75,57),TuneGraph.Note(125,175,57),TuneGraph.Note(225,275,59)),notes)
  assertFalse(TuneGraph.valid(listOf(TuneGraph.Edit(notes[0],60))))
  assertFalse(TuneGraph.valid(listOf(TuneGraph.Edit(notes[1],58),TuneGraph.Edit(notes[0],58))))
 }
 @Test fun manualOnlyChangesSelectedRegion(){
  val x=FloatArray(96000){(10000*sin(2*PI*220*it/48000)).toFloat()}
  val edit=TuneGraph.Edit(TuneGraph.Note(250,750,57),58)
  val (y,result)=TuneCorrection.correct(x,TuneCorrection.Settings(amount=1f,speedMs=5f,preserveFormants=false),listOf(edit))
  assertEquals(x.size,y.size);assertTrue(result.changedRegions>0)
  assertArrayEquals(x.copyOfRange(0,12000),y.copyOfRange(0,12000),0f)
  assertArrayEquals(x.copyOfRange(36001,x.size),y.copyOfRange(36001,y.size),0f)
  val hz=VocalPitch.estimate(DoubleArray(400){i->y[24000+i*6]/32768.0})!!.first
  assertEquals(233.08,hz,6.0)
  assertArrayEquals(x,TuneCorrection.correct(x,TuneCorrection.Settings(),emptyList()).first,0f)
 }
}
