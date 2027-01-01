# Viewmodel UI integration (Minecraft 1.21.11 / Fabric / Java 21)

The Viewmodel feature is controlled entirely through the existing REDLINE ClickGUI. No chat commands are registered or intercepted, and no Viewmodel-specific keybind is added.

## Where to find it

1. Open the existing ClickGUI with the normal REDLINE menu key.
2. Select **Visuals** in the left category rail.
3. Select the **Viewmodel** section in the Visuals section bar.
4. Toggle the module or open the detailed editor.
5. The editor uses the currently selected ThemeBridge palette, including Liquid Glass.

The detailed editor contains independent main/off-hand X/Y/Z offsets, X/Y/Z rotations, scales from 0.3x to 2.0x, leading-hand selection, per-item swing styles for sword/axe/pickaxe/bow/empty hand, swing speed, swing amplitude and reset.

The in-game quick editor remains available when the existing HUD Edit mode is enabled. Its mouse-wheel scale control is unchanged.

## Source connection points

- `ClickGui` adds the nested Visuals sections and opens `ViewmodelSettingsScreen`.
- `ViewmodelSettingsScreen` edits the existing `RedlineConfig.Data` fields and calls `RedlineConfig.save()`.
- `ViewmodelModule` continues to apply first-person-only transforms and the existing mixin remains responsible for applying them to the hand renderer.
- `ThemeBridge.palette()` supplies the active dark/light/glass/Liquid Glass palette.
- `RedlineClient` continues to tick `ViewmodelModule` and `ViewmodelEditOverlay`; chat command registration has been removed.

Settings are stored in `config/redline-visuals.json`.
