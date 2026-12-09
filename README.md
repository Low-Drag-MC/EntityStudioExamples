# EntityStudio Examples

Examples of building on [EntityStudio](https://github.com/Low-Drag-MC/EntityStudio): a NeoForge mod to read, run and
copy from.

> Work in progress: the project is set up, the examples are not written yet.

## Requirements

| | |
| --- | --- |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.219 or newer |
| JDK | 21 |

## Running

```
./gradlew runClient
```

EntityStudio and what it needs (LDLib2, Photon, KilaGraph, MineBox3D) are downloaded from Maven; nothing has to be
installed by hand.

## Depending on EntityStudio in your own mod

`build.gradle`:

```gradle
repositories {
    maven { url = "https://maven.firstdark.dev/snapshots" }   // EntityStudio, LDLib2, KilaGraph, Photon, MineBox3D
    mavenCentral()                                              // jglTF, Jackson
}

dependencies {
    implementation "com.lowdragmc.entitystudio:entitystudio-1.21.1:${es_version}"
}
```

`neoforge.mods.toml`:

```toml
[[dependencies.${mod_id}]]
modId = "es"
type = "required"
versionRange = "[21.0.0.3.alpha,)"
ordering = "AFTER"
side = "BOTH"
```

Players of your mod install EntityStudio, LDLib2 and Photon.

## Shipping files made in the editor

Prefabs, scenes, montages, imported models and every other file the editor makes go in your mod's
`src/main/resources/assets/<modid>/`, next to its textures and lang files, and ship in the jar. Nothing has to be
declared: whatever a jar holds under `assets/` is read by the same names as the files in the game directory.

One line in `build.gradle` points the dev run at the source folder, so the editor reads and saves there and what you
make is what you commit:

```gradle
neoForge {
    runs {
        configureEach {
            systemProperty "ldlib2.assets.${mod_id}", file("src/main/resources/assets/${mod_id}").absolutePath
        }
    }
}
```

In the dev run the folder shows in the editor's asset browser under your mod id, and saving a prefab or a scene offers
it beside the game's own folder. A model imported into it keeps its copy and its import in
`assets/<modid>/es/`, so it ships too.

When the mod is installed, its files are read straight from the jar, on the client and on a dedicated server alike.
A file is looked for top down, and the first one found is used:

1. the game directory's `ldlib2/assets/<modid>/`;
2. resource packs;
3. the mods' jars.

So a resource pack, or a file of the same path in the game directory, replaces one your mod ships, as a resource pack
replaces a texture. In the editor your mod's files show under `assets/<modid>/` with a lock: they can be opened,
referenced and copied, and "Override With an Editable Copy" saves one into the game directory in its place.

Any file name the editor takes works in the jar too, so an imported model keeps the names its meshes, materials and
animations have in the model. Two things differ from the game directory:

- names in a jar are case-sensitive, and on Windows the dev run's folder is not: refer to a file by its name as it is;
- a resource pack can only replace a file whose name is a valid resource path (lower case, no spaces); a file in the
  game directory replaces any.

Prefab and scene names are ids (`<modid>:<path>`), so they are always lower case.
