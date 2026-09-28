@echo off
rem Start the Open-Voxel dedicated server against the LOCAL auth server.
rem For production, drop --auth-server (defaults to https://open-voxel.net).
cd /d %~dp0
java -jar target\openvoxel-server-0.0.7-Debug.jar --port 25565 --auth-server http://localhost:8370