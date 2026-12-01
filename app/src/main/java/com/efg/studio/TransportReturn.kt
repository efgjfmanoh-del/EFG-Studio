package com.efg.studio
/** A return marker is independent of the moving playback cursor. -1 persists the unlocked state. */
object TransportReturn {
 fun decode(value:Int):Int?=value.takeIf{it in 0..(Wav.MAX_MS-1)}
 fun toggle(current:Int?,cursor:Int):Int?=if(current==null)cursor.coerceIn(0,(Wav.MAX_MS-1))else null
 fun target(marker:Int?)=marker?.coerceIn(0,(Wav.MAX_MS-1))?:0
 fun afterStop(marker:Int?,explicitStop:Boolean,finalCursor:Int)=if(explicitStop)target(marker)else finalCursor.coerceIn(0,(Wav.MAX_MS-1))
}
