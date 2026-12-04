# Motion strips on sheets, each under its name, so a whole power can be looked at in a few pictures (the animation
# skill's fast path, step 9). Uses Windows' own drawing library: nothing to install.
#
#   powershell.exe -NoProfile -ExecutionPolicy Bypass -File tools\motion-sheets.ps1 -Label regen-after
#   ... -Label regen-after -Scale 1 -Only regen_awaken,arms_wide      just these strips, at full size
#
# Reads build\motion-preview\screenshots\<Label>\*.png and writes build\motion-preview\sheets\<Label>\01.png, 02.png...
# At the default half size four strips go to a sheet (two at full size): a quarter of the pixels to read, still enough
# to judge a silhouette. Read at full size only the strips the lint (tools/motion-lint.sh) or your eye flagged.
# It prints which strips are on each sheet. Look at every sheet; read a few frames closer with tools\strip-frames.java.
param([Parameter(Mandatory = $true)][string]$Label, [double]$Scale = 0.5, [string[]]$Only = @())
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$root = Split-Path -Parent $PSScriptRoot
$dir = Join-Path $root "build\motion-preview\screenshots\$Label"
$out = Join-Path $root "build\motion-preview\sheets\$Label"
if (-not (Test-Path $dir)) { throw "No strips in ${dir}: shoot them first with tools/motion-strips.sh" }
[void](New-Item -ItemType Directory -Force -Path $out)
Get-ChildItem -Path $out -Filter *.png | Remove-Item
$files = @(Get-ChildItem -Path $dir -Filter *.png | Sort-Object Name)
if ($Only.Count -gt 0) {
    $wanted = @($Only | ForEach-Object { $_ -split ',' } | ForEach-Object { $_.Trim().ToLower() })
    $files = @($files | Where-Object { $wanted -contains $_.BaseName.ToLower() })
}
if ($files.Count -eq 0) { throw "No strips match in $dir" }
$per = [Math]::Max(1, [int][Math]::Round(2 / $Scale))
$band = [int](44 * [Math]::Max($Scale, 0.5))
$font = New-Object System.Drawing.Font 'Segoe UI', ([float](26 * [Math]::Max($Scale, 0.5)))
for ($i = 0; $i -lt $files.Count; $i += $per) {
    $pair = @($files[$i..([Math]::Min($i + $per - 1, $files.Count - 1))])
    $images = @($pair | ForEach-Object { [System.Drawing.Image]::FromFile($_.FullName) })
    $width = [int][Math]::Ceiling(($images | Measure-Object -Property Width -Maximum).Maximum * $Scale)
    $height = ($images | ForEach-Object { [int][Math]::Ceiling($_.Height * $Scale) + $band } | Measure-Object -Sum).Sum
    $sheet = New-Object System.Drawing.Bitmap ([int]$width), ([int]$height)
    $g = [System.Drawing.Graphics]::FromImage($sheet)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.Clear([System.Drawing.Color]::FromArgb(24, 26, 32))
    $y = 0
    for ($k = 0; $k -lt $images.Count; $k++) {
        $g.DrawString($pair[$k].BaseName, $font, [System.Drawing.Brushes]::Gold, 6, $y + 1)
        $h = [int][Math]::Ceiling($images[$k].Height * $Scale)
        $g.DrawImage($images[$k], 0, $y + $band, [int][Math]::Ceiling($images[$k].Width * $Scale), $h)
        $y += $h + $band
    }
    $name = Join-Path $out ('{0:D2}.png' -f ($i / $per + 1))
    $sheet.Save($name, [System.Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $sheet.Dispose(); $images | ForEach-Object { $_.Dispose() }
    "$name : $(($pair | ForEach-Object { $_.BaseName }) -join ', ')"
}
