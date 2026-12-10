# Builds Questwright-<version>.jar with the JDK only (no Gradle needed).
# Usage:  .\build.ps1            -> build/Questwright-<version>.jar
#         .\build.ps1 -Install   -> also copies the jar into Hytale's Mods folder
param(
    [string]$ServerJar = "$env:APPDATA\Hytale\install\release\package\game\latest\Server\HytaleServer.jar",
    [switch]$Install
)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$version = (Get-Content "$root\src\main\resources\manifest.json" -Raw | ConvertFrom-Json).Version
$out = Join-Path $root 'build'
$classes = Join-Path $out 'classes'

if (-not (Test-Path $ServerJar)) { throw "HytaleServer.jar not found: $ServerJar" }
if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force $classes | Out-Null

$sources = Get-ChildItem -Recurse -Filter *.java "$root\src\main\java" | ForEach-Object { $_.FullName }
$sources | Set-Content -Encoding ascii "$out\sources.txt"
# javac writes warnings to stderr; only the exit code decides
$ErrorActionPreference = 'Continue'
& javac --release 25 -encoding UTF-8 -Xlint:deprecation -Xlint:unchecked -cp $ServerJar -d $classes "@$out\sources.txt" 2>&1 | ForEach-Object { "$_" }
$javacExit = $LASTEXITCODE
$ErrorActionPreference = 'Stop'
if ($javacExit -ne 0) { throw 'javac failed' }

Copy-Item -Recurse "$root\src\main\resources\*" $classes
$jar = Join-Path $out "Questwright-$version.jar"
& jar --create --file $jar -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'jar failed' }
Write-Host "Built $jar"

if ($Install) {
    $mods = "$env:APPDATA\Hytale\UserData\Mods"
    # also removes jars from before the rename (QuestBook-*.jar), so the mod is never loaded twice
    Get-ChildItem $mods -Filter '*.jar' -ErrorAction SilentlyContinue | Where-Object { $_.Name -like 'QuestBook-*.jar' -or $_.Name -like 'Questwright-*.jar' } | Remove-Item
    Copy-Item $jar $mods
    Write-Host "Installed to $mods"
}
