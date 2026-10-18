# Building OpenVoxel-Server

This project depends on `net.openvoxel:openvoxel-engine` from the Open-Voxel
repo, resolved from `~/.m2`. Full chain + Eclipse setup: see
`Open-Voxel/BUILDING.md`. The short version:

1. Build/install Open-Voxel first: `mvn install -DskipTests` in `D:\github\Open-Voxel`
   (this installs the parent pom + engine the server needs).
2. Then here: `mvn install -DskipTests`.

Version bumps: change `<version>` AND the `<openvoxel.version>` property in
`pom.xml` together — the property pins the engine dependency and must never
drift from the server's own version.

Eclipse: import this repo's root pom into the same workspace as Open-Voxel's
root pom; m2e workspace resolution then ignores versions entirely.
