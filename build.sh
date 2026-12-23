#!/usr/bin/env bash
# Copyright (c) Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
# Uso: ./build.sh [build|test|all]   (solo JDK: javac e jar)
set -Eeuo pipefail
cd "$(dirname "$0")"
target="${1:-all}"

build() {
  rm -rf out/classes
  mkdir -p out/classes
  mapfile -t MAIN_SRC < <(find src/main/java -name '*.java')
  javac --release 25 -Xlint:all -Werror -encoding UTF-8 -d out/classes "${MAIN_SRC[@]}"
  jar --create --file out/cantiere.jar --main-class cantiere.Main -C out/classes .
  echo "creato out/cantiere.jar"
}

tests() {
  rm -rf out/test-classes
  mkdir -p out/test-classes
  mapfile -t TEST_SRC < <(find src/test/java -name '*.java')
  javac --release 25 -Xlint:all -Werror -encoding UTF-8 -cp out/classes -d out/test-classes "${TEST_SRC[@]}"
  case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) sep=';' ;; *) sep=':' ;; esac
  java -cp "out/test-classes${sep}out/classes" cantiere.Tests
}

case "$target" in
  build) build ;;
  test) build; tests ;;
  all) build; tests ;;
  *) echo "uso: $0 [build|test|all]" >&2; exit 2 ;;
esac
