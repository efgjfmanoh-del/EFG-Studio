package com.efg.studio

/** Reserve vertical space for name, track menu and complete M/S controls. */
object StudioLayoutPolicy {
 const val METER_WIDTH=36f
 fun wideChrome(widthDp:Int,landscape:Boolean)=landscape&&widthDp>=680
 fun inlineMixer(heightDp:Int,landscape:Boolean)=!landscape&&heightDp>=540
 fun denseMixer(heightDp:Float)=heightDp<330f
 fun mixerFaderHeight(heightDp:Float,compact:Boolean):Float = (heightDp-(if(denseMixer(heightDp))178f else 236f)).coerceIn(34f,if(compact)76f else 122f)
 fun monitorState(requested:Boolean,active:Boolean)=if(active)2 else if(requested)1 else 0
 fun trackPanelWidth(mixExpanded:Boolean):Float=if(mixExpanded)144f else 104f
 fun trackHeight(fontScale:Float):Float = 112f + 42f * ((if(fontScale.isFinite())fontScale else 1f).coerceIn(1f,3f)-1f)
 fun restoreLegacyAudio(isLegacy:Boolean,hasSavedTracks:Boolean,hasAudio:Boolean):Boolean = isLegacy && !hasSavedTracks && hasAudio
}
