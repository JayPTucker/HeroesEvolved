# Builds the 1.5 pack on the desktop from the 1.0 and 2.0 instances. It only reads those two, and stops if the folder exists.
$ErrorActionPreference = 'Stop'
$here = Split-Path -Parent $MyInvocation.MyCommand.Path
$instances = Join-Path $env:USERPROFILE 'curseforge\minecraft\Instances'
$old = Join-Path $instances 'HeroesEvolved_Pack1.0'
$new = Join-Path $instances 'HeroesEvolved_Pack2.0'
$out = Join-Path ([Environment]::GetFolderPath('Desktop')) 'HeroesEvolved_Pack1.5'
if (Test-Path -LiteralPath $out) { throw "$out is already there; nothing was changed" }
New-Item -ItemType Directory -Path (Join-Path $out 'mods') | Out-Null

$missing = @()
foreach ($line in Get-Content -LiteralPath (Join-Path $here 'mods.txt')) {
    if (-not $line) { continue }
    $from, $name = $line -split "`t", 2
    $to = Join-Path $out "mods\$name"
    if ($from -eq 'web') {
        Invoke-WebRequest -UseBasicParsing -Uri 'https://cdn.modrinth.com/data/JmybsfWs/versions/bqMxf6Ua/DnDesires-1.21.1-2.3a-BETA.jar' -OutFile $to
        if ((Get-FileHash -LiteralPath $to -Algorithm SHA256).Hash -ne 'd3f7f2384e8327c81671f2d48df15a0bba98ef04b727a430079cfc9145a7a379') { throw "$name is not the file that was tested" }
        continue
    }
    $source = Join-Path $(if ($from -eq '1.0') { $old } else { $new }) "mods\$name"
    if (Test-Path -LiteralPath $source) { Copy-Item -LiteralPath $source -Destination $to } else { $missing += "$from $name" }
}

# 1.0's settings first, then 2.0's over them, then the ones made for the new world.
foreach ($folder in 'config', 'defaultconfigs', 'resourcepacks', 'shaderpacks', 'tacz', 'packmenu', 'patchouli_books', 'moonlight-global-datapacks') {
    foreach ($pack in $old, $new) {
        $source = Join-Path $pack $folder
        if (Test-Path -LiteralPath $source) {
            robocopy $source (Join-Path $out $folder) /E /NFL /NDL /NJH /NJS /NP | Out-Null
            if ($LASTEXITCODE -ge 8) { throw "copying $source failed ($LASTEXITCODE)" }
        }
    }
}
Copy-Item -Path (Join-Path $here 'config') -Destination $out -Recurse -Force
Copy-Item -Path (Join-Path $here 'moonlight-global-datapacks') -Destination $out -Recurse -Force
Copy-Item -LiteralPath (Join-Path $here 'README.txt') -Destination $out
$rftools = Join-Path $out 'config\rftoolsbuilder-server.toml'
if (Test-Path -LiteralPath $rftools) {
    $text = [IO.File]::ReadAllText($rftools) -creplace '(?m)(?<=^\s*)quarryAllowed\s*=\s*true', 'quarryAllowed = false'
    [IO.File]::WriteAllText($rftools, $text)
}

"Folder: $out"
"Mods: " + (Get-ChildItem -LiteralPath (Join-Path $out 'mods') -Filter *.jar).Count
"Size: {0:N0} MB" -f ((Get-ChildItem -LiteralPath $out -Recurse -File | Measure-Object Length -Sum).Sum / 1MB)
"Exclude list has allthecompressed: " + [bool](Select-String -LiteralPath (Join-Path $out 'config\heroesevolved-new-world.toml') -SimpleMatch 'allthecompressed')
"RFTools quarry: " + $(if (Test-Path -LiteralPath $rftools) { (Select-String -LiteralPath $rftools -Pattern 'quarryAllowed\s*=').Line.Trim() } else { 'no settings file' })
"Missing: " + $(if ($missing) { $missing -join '; ' } else { 'none' })
