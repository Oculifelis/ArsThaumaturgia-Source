# Ars Thaumaturgia

Source code of Ars Thaumaturgia, a Minecraft 1.21.1 NeoForge mod by Oculifelis that joins Ars Nouveau and Thaumaturge.

Issues and bug reports go on the Issues tab of this repository.

## Building 0.4.2

Use JDK 21. The Gradle wrapper resolves NeoForge 21.1.263. Obtain the Minecraft 1.21.1 NeoForge builds of the mods below from their publishers. The compiler needs the optional integrations as well.

Create `libs/` alongside `build.gradle` and put these files in it.

- `ars_nouveau-1.21.1-5.13.2.jar`
- `curios-neoforge-9.5.1+1.21.1.jar`
- `fundamentum-neoforge-2.1.0+1.21.1.jar`
- `geckolib-neoforge-1.21.1-4.9.3.jar`
- `Jade-1.21.1-NeoForge-15.10.6.jar`
- `jei-1.21.1-neoforge-19.27.0.343.jar`
- `lithostitched-1.8.0-neoforge-21.1.jar`
- `thaumaturge-1.21.1-NeoForge-1.1.0.jar`

Put these four files in `libs/optional/`. Use the released builds. The SHA-256 values distinguish files with the same name.

| File | SHA-256 |
|---|---|
| `taintedmagic-1.21.1-0.9.5.jar` | `507a32f362eff2d9c525bcd3aa9fda29c6126deb475c30a70ca93bcd69dbf86b` |
| `thaumaturgicbases-1.21.1-0.9.0.jar` | `d44324da2e155eaf3b6442bf8cd3c27055520244e33c16c8b39db48c7e2d061c` |
| `thaumaturgicexploration-1.21.1-0.9.9.1.jar` | `c546cb2edf0d94bb9cfeb019cff86d4d593e7b91892e3b6239a8cbace7b9dcc2` |
| `thaumaturgictinkerer-1.21.1-1.7.0.jar` | `e335a7fcba12ef607bf2b9f32035e0206db96bfa2dc5450f6e18cecc5da2f3ff` |

Run `./gradlew build` from the repository root or `.\gradlew.bat build` in PowerShell. The mod JAR appears in `build/libs/`.

## Credits

Ars Thaumaturgia is made by Oculifelis. These textures and models are based on the work of others.

- Ars Nouveau by baileyholl and contributors is the source of the ten glyph icons, the Thauminite Source Jar, Relay and Spell Turret, and the Umbral Sourcelink.
- Thaumaturge by Leclowndu93150 and contributors is the source of the Pech familiar.
- Thaumaturgic Bases, with original art by Modbder (CC0), is the source of the Sourcebloom Node Focus, the three revolver frames and the primal shards on the Hex Prismatic Vis Condenser and Thaumic Spell Prism. The port is LGPL-3.0-or-later.
- Tainted Thaumaturgy (LGPL-3.0-or-later) is the source of the Shadowmetal Spell Katana. Pelz designed the original Tainted Magic.
- Minecraft by Mojang is the source of the Budding Vis Crystals, the Praecantatio crystal clusters, the brass grain, Ancient Dust, Amber Bearing Sand and Eldritch Gravel.

## License

The code and original art are LGPL-3.0-or-later. `LICENSE` holds the LGPL text and `COPYING` holds the GPL text it builds on. Art based on Ars Nouveau, Thaumaturge or Minecraft stays under the terms of its owners.
