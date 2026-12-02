# The 3D car model

`build.py` makes `app/src/main/assets/car3d/car.glb` and `body.jpg` from `body-source.glb`: it scales the
body to the real car, cuts out the fused wheels and builds ones that turn, and models the hybrid parts,
grille and badges. Run it with Blender:

```
/Applications/Blender.app/Contents/MacOS/Blender -b --python tools/car3d/build.py -- tools/car3d/body-source.glb /path/to/an/empty/folder
```

Then copy `car.glb` and `body.jpg` from that folder into `app/src/main/assets/car3d/`.

The shaders in `app/src/main/materials/` are compiled with Filament's `matc` (same version as the
library in `gradle/libs.versions.toml`): `matc -p mobile -a opengl -o floor.filamat floor.mat`.
