from pathlib import Path
p=Path("app/src/main/java/com/efg/studio")
u=(p/"TimelineUi.kt").read_text()
a=u.index("fun TimelineScrubArea(");b=u.index("fun TimelineRuler(",a)
g=u[a:b];d=g[g.index("detectHorizontalDragGestures"):]
assert "pan(TimelineMath.browseWindow(" in d and "seek(" not in d
m=(p/"MainActivity.kt").read_text()
assert "onPan={browse(it)},onSeek={seekTimeline(it)}" in m
assert "viewportForCursor(viewport,cursor,visible,navigationDuration,followPlayhead)" in m
assert "TrackIdentity.studioGroups.keys" in m
print("playlist pan/seek and studio menu contracts OK")
