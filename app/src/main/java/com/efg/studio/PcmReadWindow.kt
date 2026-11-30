package com.efg.studio

import java.io.RandomAccessFile
import kotlin.math.min

/** Bounded read-ahead for immutable PCM data. Absolute byte offsets; seeks are supported.
 * Owned by one audio worker; does not own or close the file. */
class PcmReadWindow(private val file:RandomAccessFile,private val start:Long,private val end:Long,capacity:Int=16384){
 private val bytes=ByteArray(capacity)
 private var base=-1L
 private var available=0
 var fills=0L;private set
 var diskBytes=0L;private set
 var requestedBytes=0L;private set
 var readNs=0L;private set
 var maxReadNs=0L;private set
 companion object {
  /** Keep aggregate windows bounded while allowing longer read-ahead for small sessions. */
  fun capacityFor(clips:Int):Int=(1048576/clips.coerceAtLeast(1)).coerceIn(16384,65536)
 }
 init{require(capacity>0&&start>=0&&end>=start&&end<=file.length())}
 fun read(offset:Long,destination:ByteArray,count:Int){
  require(count in 0..destination.size&&offset>=start&&offset<=end&&count.toLong()<=end-offset)
  requestedBytes+=count
  var at=offset;var written=0
  while(written<count){
   if(at<base||at-base>=available){
    base=at;available=min(bytes.size.toLong(),end-at).toInt()
    val started=System.nanoTime();file.seek(base);file.readFully(bytes,0,available);val ns=System.nanoTime()-started
    fills++;diskBytes+=available;readNs+=ns;maxReadNs=maxOf(maxReadNs,ns)
   }
   val index=(at-base).toInt();val n=min(count-written,available-index)
   bytes.copyInto(destination,written,index,index+n)
   at+=n;written+=n
  }
 }
}
