#!/usr/bin/env bash
# Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
# Uso: ./build.sh [build|test|clean]   (solo JDK: javac e jar, nessuna dipendenza)
set -Eeuo pipefail
cd "$(dirname "$0")"
cmd="${1:-build}"
case "$cmd" in
  clean) rm -rf out ;;
  build|test)
    rm -rf out; mkdir -p out/classes
    find src/main/java -name '*.java' > out/main.txt
    javac -Xlint:all -Werror -encoding UTF-8 -d out/classes @out/main.txt
    jar --create --file out/trama.jar --main-class trama.Cli -C out/classes .
    if [ "$cmd" = test ]; then
      find src/test/java -name '*.java' > out/test.txt
      javac -Xlint:all -Werror -encoding UTF-8 -cp out/classes -d out/classes @out/test.txt
      java -cp out/classes trama.Prova
    fi ;;
  *) echo "uso: $0 [build|test|clean]" >&2; exit 2 ;;
esac
