# BONK CLIENT — Utility Edition (Fabric 1.21.11)

BONK CLIENT is a client-side utility and interface mod for Minecraft 1.21.11. It provides a large searchable in-game module browser, configurable information HUD, waypoint tools, inventory organisation and saved settings profiles.

## Open the client

- **J** — open the BONK CLIENT module browser.
- **H** — open the draggable HUD editor.
- Both bindings can be changed under **Options → Controls**.

## Module browser

The menu is split into seven searchable categories. Each category contains working modules/actions; there are no placeholder buttons presented as functional features.

### HUD
- Coordinates, FPS and ping.
- Armour condition and configurable low-durability warnings.
- Active effects with remaining time.
- Item counts for pearls, golden apples, cobwebs, totems and XP bottles.
- Inventory occupancy and dimension.
- Saved waypoint distance.

### Player
- Health and maximum-health display.
- Hunger level.
- Horizontal movement speed.

### World
- Current biome identifier.
- In-game day and time.
- Local block light level.

### Inventory
- Sort main storage slots **9–35** by item identifier, stack size or reverse identifier.
- Hotbar, armour and offhand are not included in the sort.
- Sorting uses normal inventory click transactions and is blocked while another container is open.

### Waypoints
- Save your current position and dimension.
- Display distance when in the same dimension.
- Clear the saved waypoint.

### Visuals
- Draggable HUD editor.
- Five accent palettes.

### Settings
- Toggle on-screen notifications.
- Three save/load profiles.
- Keybind help.

## Configuration

Settings are saved to `config/bonkclient.properties`. Profiles are stored alongside it as `bonkclient-profile-1.properties` through `bonkclient-profile-3.properties`.

## Build from source

Requires Java 21 and network access for Gradle and Fabric/Minecraft dependencies:

```bash
./gradlew build
```

The source in this archive has not been compile-verified in this environment because the Gradle distribution host could not be resolved. Run the build locally or through the included GitHub Actions workflow before installing the resulting JAR.
