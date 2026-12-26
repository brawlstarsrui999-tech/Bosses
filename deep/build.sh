#!/bin/bash
set -eu
libs=${1:-../../server/libraries}
mkdir -p build
javac -source 21 -target 21 -encoding UTF-8 -proc:none -cp "$(find "$libs" -name '*.jar' | paste -sd:)" -d build src/*.java
jar cf DeepHorror.jar -C build . -C resources .
