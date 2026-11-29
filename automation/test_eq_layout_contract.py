"""Structural regression guard; does not replace Android screenshot verification."""
from pathlib import Path
s = Path("app/src/main/java/com/efg/studio/MultiEqPanel.kt").read_text()
overlay = s.index("if(inspectorOpen&&active!=null)")
axis = s.index('Column(Modifier.width(24.dp).height(graphHeight)')
assert s.index("Box(Modifier.weight(1f).height(graphHeight))") < overlay < axis
assert s.index("Modifier.align(Alignment.BottomCenter)", overlay) < axis
assert s.index('FxKnob("Freq"', overlay) < axis
assert s.index('FxKnob("Gain"', overlay) < axis
assert s.index('FxKnob("Q"', overlay) < axis
assert "inspectorOpen=true" in s and "inspectorOpen=false" in s
assert 'bandReduction[slot.id+"/"+active.id]' in s
assert "if(showPre)trace(pre" in s and "if(showPost)trace(post" in s
assert "20 to" in s and "20000 to" in s
print("EQ layout structural contract OK; real screenshot still required")
