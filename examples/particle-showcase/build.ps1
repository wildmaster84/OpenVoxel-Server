# Builds particle-showcase.jar (run from this directory).
$ErrorActionPreference = "Stop"
$cp = "..\..\target\classes;..\\..\..\Open-Voxel\engine\target\classes"
if (Test-Path classes) { Remove-Item classes -Recurse -Force }
New-Item -ItemType Directory -Force classes | Out-Null
javac -encoding UTF-8 -cp $cp -d classes src\particles\*.java
Copy-Item src\plugin.yml classes\
jar --create --file particle-showcase.jar -C classes .
Write-Host "built particle-showcase.jar -- drop it in the server's plugins/ folder"
