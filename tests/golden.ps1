<#
  Non-regression tests of the referee (src\cableclub\server\Room.java): replays the scenarios of tests\golden\*.json
  and compares what the room produces (journal, notices, directives, final state) with their references (.txt).

  Requirements: JDK 21+ (javac, java). The harness is compiled with the classes of src it needs (build\test-classes).

    .\tests\golden.ps1           compare with the references
    .\tests\golden.ps1 -Update   write the references again: only for a change of behaviour that was decided
#>
param([switch]$Update)

$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
$Classes = Join-Path $Root 'build\test-classes'

# Locate the JDK as build.ps1 does (JAVA_HOME, or the home of the "java" found on PATH)
$JavaHome = $env:JAVA_HOME
if (-not $JavaHome -or -not (Test-Path (Join-Path $JavaHome 'bin\javac.exe'))) {
    $props = (cmd /c "java -XshowSettings:properties -version 2>&1") | Out-String
    if ($props -match 'java\.home = ([^\r\n]+)') { $JavaHome = $Matches[1].Trim() }
}
if (-not $JavaHome -or -not (Test-Path (Join-Path $JavaHome 'bin\javac.exe'))) {
    throw 'JDK 21+ introuvable : installez-le et/ou definissez JAVA_HOME.'
}

if (Test-Path $Classes) { Remove-Item -Recurse -Force $Classes }
$sources = Get-ChildItem -Recurse -Filter *.java (Join-Path $PSScriptRoot 'java') | ForEach-Object { $_.FullName }
$javacArgs = @('-encoding', 'UTF-8', '--release', '21', '--enable-preview', '-Xlint:-preview', '-nowarn', '-d', $Classes,
    '-sourcepath', (Join-Path $Root 'src')) + $sources
& (Join-Path $JavaHome 'bin\javac.exe') @javacArgs
if ($LASTEXITCODE -ne 0) { throw 'Compilation du harnais impossible' }

$java = Join-Path $JavaHome 'bin\java.exe'
# the capabilities of the games are read from web\js\data (point 1d), whatever the current directory
$web = "-Dcableclub.web=$(Join-Path $Root 'web')"
# the event-schema, capabilities and mode-file checks first (points 1b, 1d, 2a), the verified runs (3e-1),
# the DS shiny rate in RAM (8b), the live screens on demand, the game adapters, then the scenarios
foreach ($check in @('cableclub.server.EventSchemaTest', 'cableclub.server.CapabilitiesTest', 'cableclub.server.ModeSpecTest',
        'cableclub.server.RecordsTest', 'cableclub.server.RunChecksTest', 'cableclub.player.DsShinyTest', 'cableclub.player.DsSaveTest', 'cableclub.player.ConversationsTest',
        'cableclub.player.track.NdsMapTest', 'cableclub.server.ShinyRamTest', 'cableclub.server.TitleRunTest',
        'cableclub.player.track.BadgeMaskTest', 'cableclub.server.TitlesTest', 'cableclub.server.ProfileTest', 'cableclub.server.MinVersionTest',
        'cableclub.InvitationTest', 'cableclub.server.LiveScreensTest', 'cableclub.client.LiveCastTest',
        'cableclub.server.LogTailTest', 'cableclub.server.RoomsDormantTest', 'cableclub.server.StoredFilesTest',
        'cableclub.player.track.GbReaderTest', 'cableclub.player.track.Gen3ReaderTest', 'cableclub.player.track.NdsReaderTest')) {
    # the repository on the class path too: the public pages of the server (web\legal) are read from it
    & $java '--enable-preview' '-Dstdout.encoding=UTF-8' $web '-cp' ($Classes + [IO.Path]::PathSeparator + $Root) $check
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
$javaArgs = @('--enable-preview', '-Dstdout.encoding=UTF-8', $web, '-cp', $Classes, 'cableclub.server.RoomReplay',
    (Join-Path $PSScriptRoot 'golden'))
if ($Update) { $javaArgs += '--update' }
& $java @javaArgs
exit $LASTEXITCODE
