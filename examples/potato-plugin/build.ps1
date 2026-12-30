# Builds potato-plugin.jar (run from this directory).
# Generates the four growth-stage textures, compiles the plugin, and jars it.
$ErrorActionPreference = "Stop"
$cp = "..\..\target\classes;..\..\..\Open-Voxel\engine\target\classes"
if (Test-Path classes) { Remove-Item classes -Recurse -Force }
New-Item -ItemType Directory -Force classes | Out-Null

# 16x16 stage textures: a green stalk that gets taller and bushier
Add-Type -AssemblyName System.Drawing
$texDir = Join-Path (Get-Location) "classes\textures\blocks"
New-Item -ItemType Directory -Force $texDir | Out-Null
for ($stage = 0; $stage -lt 4; $stage++) {
    $bmp = New-Object System.Drawing.Bitmap 16, 16
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.Clear([System.Drawing.Color]::FromArgb(0, 0, 0, 0))
    $h = 4 + $stage * 3
    $stalk = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 40, 140 + $stage * 15, 50))
    $g.FillRectangle($stalk, 7, 16 - $h, 2, $h)
    if ($stage -ge 1) { $g.FillRectangle($stalk, 4, 12, 3, 2) }
    if ($stage -ge 2) { $g.FillRectangle($stalk, 9, 9, 3, 2) }
    if ($stage -ge 3) {
        $spud = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 200, 160, 80))
        $g.FillEllipse($spud, 4, 5, 8, 6)
    }
    $g.Dispose()
    $bmp.Save((Join-Path $texDir "potato_$stage.png"),
            [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

javac -encoding UTF-8 -cp $cp -d classes src\potato\*.java
if ($LASTEXITCODE -ne 0) { throw "javac failed" }
Copy-Item src\plugin.yml classes\
Copy-Item src\models classes\ -Recurse -Force
jar --create --file potato-plugin.jar -C classes .
Write-Host "built potato-plugin.jar -- drop it in the server's plugins/ folder"
