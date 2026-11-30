from pathlib import Path
p=Path("app/src/main/java/com/efg/studio")
a=(p/"MainActivity.kt").read_text()
t=(p/"TimelineUi.kt").read_text()
m=(p/"MixRackPanel.kt").read_text()
v=(p/"PluginViewport.kt").read_text()
s=(p/"StudioSlotsStrip.kt").read_text()
assert "routeLabel=rack.assigned(l.id)" in a and "fxCount=slots(l).size" in a
assert "clickable(onClick=onMix)" in t and "clickable(onClick=onFx)" in t
assert "if(slotsDock&&wide)MixerSlotsDock" in a and "if(slotsDock&&!wide)" in a
assert "{rackSelected=it;showChannelWave=false}" in a
assert "scroll.animateScrollTo" in m and "state.assigned(it.first)==selected" in m
assert "Strip(0,dense,faderHeight)" in m
assert "TunePluginViewport(Modifier.weight(1f)" in a and "modifier.verticalScroll(rememberScrollState())" in v
assert "val width=92.dp" in s and "rotationZ=-90f" not in s
assert "BoxWithConstraints" not in s, "Fixed-width slot strip must not use an unused constraints scope"
assert "detectDragGesturesAfterLongPress" in s and "Inserts.intensity" in s
print("Studio workspace structural contract OK; device validation pending")
