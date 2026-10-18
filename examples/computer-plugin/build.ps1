# Builds openos-computer.jar (run from this directory).
$ErrorActionPreference = "Stop"
$snake = "$env:USERPROFILE\.m2\repository\org\yaml\snakeyaml\2.2\snakeyaml-2.2.jar"
$cp = "..\..\target\classes;..\..\..\Open-Voxel\engine\target\classes;$snake"
if (Test-Path classes) { Remove-Item classes -Recurse -Force }
New-Item -ItemType Directory -Force classes | Out-Null
javac -encoding UTF-8 -cp $cp -d classes src\computer\ComputerPlugin.java
Copy-Item src\plugin.yml classes\
New-Item -ItemType Directory -Force classes\icons | Out-Null
Copy-Item icons\*.png classes\icons\
jar --create --file openos-computer.jar -C classes .
Write-Host "built openos-computer.jar -- drop it in the server's plugins/ folder"