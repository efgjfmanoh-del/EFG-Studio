from pathlib import Path
p=Path("app/src/main")
m=(p/"AndroidManifest.xml").read_text()
a=(p/"java/com/efg/studio/MainActivity.kt").read_text()
s=(p/"java/com/efg/studio/BackgroundPlaybackService.kt").read_text()
t=(p/"java/com/efg/studio/TuneInsertPanel.kt").read_text()
assert 'android:foregroundServiceType="mediaPlayback"' in m and "FOREGROUND_SERVICE_MEDIA_PLAYBACK" in m
assert "if(micId==null)" in a and "BackgroundPlaybackService.begin(this,logId,title,session)" in a
assert "playing&&!recording&&!monitorOnly&&monitorLane.isEmpty()" in a
assert "BackgroundPlaybackService.owns(token)" in a and "else stopPlayer()" in a[a.index("override fun onStop()"):]
assert "PARTIAL_WAKE_LOCK" in s and "it.release()" in s and "ACTION_AUDIO_BECOMING_NOISY" in s
assert "startForeground(ID,notification" in s and "abandonAudioFocusRequest" in s
assert "START_NOT_STICKY" in s and "setMediaSession" in s
assert 'PitchCell("ENTRADA"' in t and 'PitchCell("ALVO"' in t and 'PitchCell("SAÍDA · YIN"' in t
assert "TuneInsert.toggleNote" in t and "TuneDial" in t
print("Background playback and compact Tune structural contracts OK; physical verification pending")
