# REDLINE VISUALS 2.3.1

Client-side Fabric project for **Minecraft Java 1.21.11**, **Fabric Loader 0.18.1**, **Fabric API 0.141.7+1.21.11**, and **Java 21**.

## Interface

The existing macOS-style ClickGUI has been retained. The left-side categories remain **Visuals**, **HUD**, **Cosmetics**, **Performance**, and **Music**. The Visuals category now has its own section selector:

- **Modules** — toggle visual modules and adjust hitbox fill/colour.
- **Viewmodel** — open the dedicated editor for both hands.
- **Clouds** — choose Off / Fast / Volumetric, preset and open detailed controls.
- **Sky** — toggle sun, moon, stars and black hole, and open advanced controls.
- **Theme** — macOS Dark, Light, Glass and Liquid Glass.
- **Performance** — Auto, High Quality and Low Latency profiles.
- **Profiles** — save/load named JSON configuration profiles.

No chat commands are registered. The old dot-command dispatcher has been removed, so messages beginning with a dot are no longer intercepted by this mod. All those controls are exposed through the GUI.

## Viewmodel

Open **ClickGUI → Visuals → Viewmodel → Open Editor**. The themed editor provides:

- Main-hand and off-hand independent X/Y/Z offsets, and RX/RY/RZ rotations.
- Separate hand scales from 0.3x to 2.0x.
- Leading hand selection (left/right).
- Per-item swing styles for sword, axe, pickaxe, bow and empty hand: Vanilla, Smooth, Slide, Spin, Old 1.7 and Punch.
- Swing speed and amplitude sliders, plus reset.
- The compact in-game editor is also available in HUD Edit mode; mouse-wheel scaling over its scale row remains supported.

All settings are saved to `config/redline-visuals.json`.

## Visual modules

- Custom hitbox outlines and transparent fill, with selectable outline colour.
- Local player trails.
- FullBright with restoration of the previous gamma value.
- Cosmetic China Hat.
- Custom Clouds modes and presets: Cream Day, Peach Sunset, Lavender Twilight, Mint Dawn, Night Indigo and Custom.
- Custom Sky controls for the sun, moon, starfield and black hole.
- Draggable FPS, coordinate and ping HUD cards using the selected ThemeBridge palette, including Liquid Glass.
- Local cosmetic accessories, particle/entity distance optimisation and automatic performance profiles.

**Rendering limitations:** the current volumetric cloud and sky shader assets are screen-space post-effect prototypes, not a complete world-space volumetric atmosphere. Several live shader values are stored in JSON but require a dynamic uniform bridge/low-resolution render target to fully affect the shader while the game is running. The GUI controls and shader prototypes should not be mistaken for a finished volumetric renderer.

## Music

- Local music catalogue stored under `config/redline-music/`.
- Java Sound providers are bundled for MP3/OGG/FLAC support.
- Local JSON sidecar metadata, playlists, volume, seek and crossfade.
- Asynchronous AI mood requests to the configured endpoint in `redline-visuals.json`.
- Dynamic Island overlay with transport controls and theme-aware styling.
- External system media-key support is best-effort; it does not guarantee per-service metadata or queue automation.

## Build the Fabric mod

Requirements: JDK 21 and Gradle 9.2.1 or later.

```bat
gradle --no-daemon clean build
```

The remapped mod JAR is produced in `build/libs/`.

## Build the standalone Windows launcher EXE

Run on Windows with JDK 21, Gradle 9.2.1+, and the WiX Toolset required by your JDK's `jpackage` EXE backend:

```bat
scripts\build-windows-exe.bat
```

Or:

```bat
gradle --no-daemon clean build :launcher:packageWindowsExe
```

The launcher is a separate project under `launcher/`. It embeds the built mod JAR, uses SHA-256 verification for that JAR and can create a self-contained Windows installer with a bundled Java runtime. A Windows EXE must be produced on Windows; this source archive does not include a prebuilt EXE.

## Chat behaviour

No chat-command parser or chat interception is registered. All module and profile controls are available in the ClickGUI sections listed above.
