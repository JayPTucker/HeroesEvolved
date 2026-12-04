# Two motion strips to a sheet, each under its name, so a whole power can be looked at in a few pictures
# (the animation skill's fast path, step 9). Uses Windows' own drawing library: nothing to install.
#
#   powershell.exe -NoProfile -ExecutionPolicy Bypass -File tools\motion-sheets.ps1 -Label regen-after
#
# Reads build\motion-preview\screenshots\<Label>\*.png and writes build\motion-preview\sheets\<Label>\01.png, 02.png...
# It prints which strips are on each sheet. Look at every sheet; read a few frames closer with tools\strip-frames.java.
param([Parameter(Mandatory = $true)][string]$Label)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$root = Split-Path -Parent $PSScriptRoot
$dir = Join-Path $root "build\motion-preview\screenshots\$Label"
$out = Join-Path $root "build\motion-preview\sheets\$Label"
if (-not (Test-Path $dir)) { throw "No strips in ${dir}: shoot them first with tools/motion-strips.sh" }
[void](New-Item -ItemType Directory -Force -Path $out)
Get-ChildItem -Path $out -Filter *.png | Remove-Item
$files = @(Get-ChildItem -Path $dir -Filter *.png | Sort-Object Name)
$font = New-Object System.Drawing.Font 'Segoe UI', 26
for ($i = 0; $i -lt $files.Count; $i += 2) {
    $pair = @($files[$i..([Math]::Min($i + 1, $files.Count - 1))])
    $images = @($pair | ForEach-Object { [System.Drawing.Image]::FromFile($_.FullName) })
    $width = ($images | Measure-Object -Property Width -Maximum).Maximum
    $height = ($images | ForEach-Object { $_.Height + 44 } | Measure-Object -Sum).Sum
    $sheet = New-Object System.Drawing.Bitmap ([int]$width), ([int]$height)
    $g = [System.Drawing.Graphics]::FromImage($sheet)
    $g.Clear([System.Drawing.Color]::FromArgb(24, 26, 32))
    $y = 0
    for ($k = 0; $k -lt $images.Count; $k++) {
        $g.DrawString($pair[$k].BaseName, $font, [System.Drawing.Brushes]::Gold, 10, $y + 2)
        $g.DrawImage($images[$k], 0, $y + 44, $images[$k].Width, $images[$k].Height)
        $y += $images[$k].Height + 44
    }
    $name = Join-Path $out ('{0:D2}.png' -f ($i / 2 + 1))
    $sheet.Save($name, [System.Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $sheet.Dispose(); $images | ForEach-Object { $_.Dispose() }
    "$name : $(($pair | ForEach-Object { $_.BaseName }) -join ', ')"
}
