#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
src=app/src/main/cpp
out=build/native-host
mkdir -p "$out"
g++ -std=c++17 -O2 -Wall -Wextra -Werror -I"$src" "$src/dsp_pitch.cpp" automation/native_pitch_test.cpp -o "$out/pitch-test"
"$out/pitch-test"
g++ -std=c++17 -O2 -Wall -Wextra -Werror -I"$src" "$src/dsp_pitch.cpp" automation/pitch_intelligence_test.cpp -o "$out/pitch-intelligence-test"
"$out/pitch-intelligence-test"
g++ -std=c++17 -O2 -Wall -Wextra -Werror -I"$src" "$src/dsp_formant.cpp" automation/native_formant_test.cpp -o "$out/formant-test"
"$out/formant-test"
g++ -std=c++17 -O2 -Wall -Wextra -Werror -I"$src" "$src/dsp_live_shift.cpp" automation/native_live_shift_test.cpp -o "$out/live-shift-test"
"$out/live-shift-test"
g++ -std=c++17 -O2 -pthread -Wall -Wextra -Werror -I"$src" automation/native_queue_test.cpp -o "$out/queue-test"
"$out/queue-test"
if [[ "${1:-}" == "--jni" ]]; then
  : "${JAVA_HOME:?JAVA_HOME required}"
  g++ -std=c++17 -O2 -Wall -Wextra -Werror -shared -fPIC -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" "$src/dsp_pitch.cpp" "$src/dsp_formant.cpp" "$src/dsp_live_shift.cpp" "$src/dsp_jni.cpp" -o "$out/libefgdsp.so"
fi
