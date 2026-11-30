package com.efg.studio

import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** One producer owns AudioRecord.read; one consumer owns DSP. Bounded, preallocated.
 * Overflow fails the take instead of inventing silence. Calibration uses the legacy direct path. */
internal class CaptureReadPump(
 private val block:Int,private val floating:Boolean,capacity:Int=32,
 private val readSource:(ShortArray,FloatArray,Int)->Int,
 private val beforeRead:()->Unit={},threadName:String="EFG-standard-capture"
){
 private class Packet(block:Int){val shorts=ShortArray(block);val floats=FloatArray(block);var count=0}
 private val free=ArrayBlockingQueue<Packet>(capacity)
 private val ready=ArrayBlockingQueue<Packet>(capacity)
 @Volatile private var running=true
 @Volatile private var failure:String?=null
 @Volatile var maximumQueued=0;private set
 @Volatile var sourceFrames=0L;private set
 private var current:Packet?=null;private var offset=0
 init{require(block>0&&capacity>=2);repeat(capacity){free.add(Packet(block))}}
 private val worker=thread(name=threadName,isDaemon=true){
  try{
   beforeRead()
   while(running){
    val p=free.poll()?:error("Fila da captura Android cheia; take parcial preservado")
    val n=readSource(p.shorts,p.floats,block)
    if(!running){free.offer(p);break}
    check(n in 0..block){"Leitura Android interrompida: "+n}
    if(n==0){free.offer(p);Thread.sleep(1);continue}
    p.count=n;sourceFrames+=n
    check(ready.offer(p)){"Fila da captura Android cheia"}
    maximumQueued=maxOf(maximumQueued,ready.size)
   }
  }catch(e:Exception){if(running)failure=e.message?:e.javaClass.simpleName}
  finally{running=false}
 }
 fun read(shorts:ShortArray,floats:FloatArray,n:Int):Int{
  require(n in 1..block&&shorts.size>=n&&floats.size>=n)
  failure?.let{error(it)}
  val p=current?:ready.poll(100,TimeUnit.MILLISECONDS)?.also{current=it;offset=0}?:run{failure?.let{error(it)};return 0}
  val count=minOf(n,p.count-offset)
  if(floating)p.floats.copyInto(floats,0,offset,offset+count)else p.shorts.copyInto(shorts,0,offset,offset+count)
  offset+=count
  if(offset==p.count){current=null;check(free.offer(p))}
  return count
 }
 /** Caller first requests stop, then stops AudioRecord to unblock native read. */
 fun failureReason():String?=failure
 fun requestStop(){running=false}
 fun awaitStop(){worker.join(2000);check(!worker.isAlive){"Thread de captura não encerrou"}}
 fun joinForCleanup(){worker.join()}
}
