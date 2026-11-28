package com.efg.studio

/** Reserve vertical space for name, track menu and complete M/S controls. */
object StudioLayoutPolicy {
 const val METER_WIDTH=36f
 fun trackPanelWidth(mixExpanded:Boolean):Float=if(mixExpanded)144f else 104f
 fun trackHeight(fontScale:Float):Float = 96f + 42f * ((if(fontScale.isFinite())fontScale else 1f).coerceIn(1f,3f)-1f)
 fun restoreLegacyAudio(isLegacy:Boolean,hasSavedTracks:Boolean,hasAudio:Boolean):Boolean = isLegacy && !hasSavedTracks && hasAudio
}
