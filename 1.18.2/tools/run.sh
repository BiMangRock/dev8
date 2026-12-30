#!/bin/bash
# 사용법: tools/run.sh <대본> <로그> [최대 초]   게임을 가상 화면에 띄워 대본대로 움직이고 끕니다.
cd "$(dirname "$0")/.."; export JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64} LIBGL_ALWAYS_SOFTWARE=1
mkdir -p run ~/.gradle/caches/forge_gradle/assets/indexes; [ -f run/options.txt ] || printf 'tutorialStep:none\nsoundCategory_master:0.0\n' > run/options.txt
timeout ${3:-280} xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew --no-daemon runClient -x downloadAssets -Pauto=$(realpath $1) > $2 2>&1
grep -E "^SHOT|CMD|java:[0-9]+: error|FAILED|Exception in|Reported|ERROR|\sat changmin" $2 | grep -viE "sound|narrator|realms|authlib|openal|AssetIndex|icon" | cut -c1-260 | head -60
