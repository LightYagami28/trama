# Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
# Uso: ./build.ps1 [build|test|clean]   (solo JDK: javac e jar, nessuna dipendenza)
param([ValidateSet('build','test','clean')][string]$Cmd = 'build')
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (Test-Path -LiteralPath 'out' -PathType Container) {
    Remove-Item -LiteralPath 'out' -Recurse -Force -ErrorAction Stop
    if (Test-Path -LiteralPath 'out') { throw 'impossibile rimuovere out' }
}
if ($Cmd -eq 'clean') { return }
New-Item -ItemType Directory out/classes | Out-Null
(Get-ChildItem src/main/java -Recurse -Filter *.java).FullName | Set-Content out/main.txt
javac '-Xlint:all' '-Werror' -encoding UTF-8 -d out/classes '@out/main.txt'
if ($LASTEXITCODE -ne 0) { throw 'javac fallito' }
jar --create --file out/trama.jar --main-class trama.Cli -C out/classes .
if ($LASTEXITCODE -ne 0) { throw 'jar fallito' }
if ($Cmd -eq 'test') {
  (Get-ChildItem src/test/java -Recurse -Filter *.java).FullName | Set-Content out/test.txt
  javac '-Xlint:all' '-Werror' -encoding UTF-8 -cp out/classes -d out/classes '@out/test.txt'
  if ($LASTEXITCODE -ne 0) { throw 'javac test fallito' }
  java -cp out/classes trama.Prova
  if ($LASTEXITCODE -ne 0) { throw 'test falliti' }
}
