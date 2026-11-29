from pathlib import Path
p=Path("app/src/main/java/com/efg/studio")
s=(p/"MainActivity.kt").read_text()
a=s.index("floatingSlot?.let{(owner,sid)->"); b=s.index("graphDraft?.let",a); v=s[a:b]
assert "PluginViewport(Modifier.weight(1f)" in v
assert "verticalScroll(" not in v
assert "positionLocked" in v and "enabled=!positionLocked" in v
assert "Mix slot " in v
q=(p/"MultiEqPanel.kt").read_text()
assert "widthIn(max=252.dp)" in q and "EqInspectorButton" in q
i=(p/"Inserts.kt").read_text()
assert "fun intensity(s:Slot)=s.blend" in i and "dryAlign.process(dryL,dryR,n)" in i
l=(p/"ThemedStudioPanels.kt").read_text()
assert "EQ analógico" in l and "kinds.size+PluginVariants.choices(category).size" in l
print("Plugin viewport and independent mix structural contract OK; device verification still required")
