@echo off
rem Start the Open-Voxel dedicated server (online mode via https://open-voxel.net).
rem For local auth dev, add: --auth-server http://localhost:8370
cd /d %~dp0
java -jar target\openvoxel-server-0.0.7-Debug.jar --port 25565