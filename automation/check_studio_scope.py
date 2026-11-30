"""Studio Lab scope: no instrument generators in production sources."""
from pathlib import Path
import re
root=Path(__file__).resolve().parents[1]
src=root/"app/src/main/java/com/efg/studio"
removed=("DrumPattern","DrumSettings","DrumPatternPanel","NotePattern","NotePatternPanel")
for name in removed:
    assert not (src/(name+".kt")).exists(), name
for path in src.rglob("*"):
    if path.suffix not in (".kt",".java"): continue
    content=path.read_text()
    assert not re.search(r"\b(?:DrumPattern|DrumSettings|DrumPatternPanel|NotePattern|NotePatternPanel|createDrums|createNotes)\b",content),str(path)
main=(src/"MainActivity.kt").read_text()
assert '"Bateria"->' not in main and '"Piano Roll"' not in main
for name in ("AudioImport","BeatIntelligence","MusicalGrid","LiveSession","LiveDsp","TuneCorrection","MasterDynamics","MasterMeter","StemExport"):
    assert (src/(name+".kt")).is_file(),name
assert "TuneInsertPanel" in main and "EFG Tune · Vocal Pitch" in (src/"Inserts.kt").read_text()
face=(src/"TuneInsertPanel.kt").read_text()
assert "PitchRail(cents,accent,muted)" in face and "TuneKeyboard(set,reading,on)" in face
assert "TuneInsert.toggleNote" in face and "tuneHumanize" in face and "tuneExpression" in face
assert "FxPresets.models(k)" not in (src/"ThemedStudioPanels.kt").read_text()
print("studio-scope: generators removed, import/grid/tune/mix/master retained")
