# Copyright (c) Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
# Uso: ./build.ps1 [build|test|all]   (solo JDK: javac e jar)
param([ValidateSet('build', 'test', 'all')][string]$Target = 'all')
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

function Invoke-Native([scriptblock]$Cmd) {
    & $Cmd
    if ($LASTEXITCODE -ne 0) { throw "comando fallito (codice $LASTEXITCODE)" }
}

function Remove-Dir {
    [CmdletBinding(SupportsShouldProcess)]
    param([string]$Path)
    if (Test-Path -LiteralPath $Path -PathType Container) {
        if ($PSCmdlet.ShouldProcess($Path, 'Rimuovi cartella')) {
            Remove-Item -LiteralPath $Path -Recurse -Force -ErrorAction Stop
            if (Test-Path -LiteralPath $Path) { throw "impossibile rimuovere $Path" }
        }
    }
}

function Build {
    Remove-Dir 'out/classes'
    New-Item -ItemType Directory -Force out/classes | Out-Null
    $src = (Get-ChildItem src/main/java -Recurse -Filter *.java).FullName
    Invoke-Native { javac --release 25 -Xlint:all -Werror -encoding UTF-8 -d out/classes $src }
    Invoke-Native { jar --create --file out/cantiere.jar --main-class cantiere.Main -C out/classes . }
    Write-Output 'creato out/cantiere.jar'
}

function Test {
    Remove-Dir 'out/test-classes'
    New-Item -ItemType Directory -Force out/test-classes | Out-Null
    $src = (Get-ChildItem src/test/java -Recurse -Filter *.java).FullName
    Invoke-Native { javac --release 25 -Xlint:all -Werror -encoding UTF-8 -cp out/classes -d out/test-classes $src }
    Invoke-Native { java -cp 'out/test-classes;out/classes' cantiere.Tests }
}

Build
if ($Target -ne 'build') { Test }
