# AutoCombat (Fabric 1.21.11)

Client-side Minecraft mod. Press **J** to open the configuration screen.

## Menu
- **Combat** page: Auto Attack, Auto Fight, Shield Breaker, target lock range, and preferred engagement spacing.
- **Utilities** page: live coordinates, armor durability, active-effect count, and target-lock status.
- Settings are saved to `config/autoattack.properties` and restored on the next launch.

## Controls
- **J**: open AutoCombat configuration.
- **Cobweb Combo key** (Backspace by default): starts one one-shot sequence. It acquires a nearby player, approaches, attempts one falling sword hit, attempts one cobweb placement, restores the previous hotbar slot, and stops. Rebind it in **Options > Controls > Auto Combat**.

## Combat features
- Auto Attack only attacks a valid target whose hitbox intersects the player's view ray and is within 3 blocks.
- Auto Fight tracks the nearest valid player, smoothly turns toward them, approaches, circle-strafes, and attempts attacks during the falling part of a jump for vanilla critical-hit conditions.
- Shield Breaker switches to a hotbar axe when the target is actively blocking, then returns to the sword.
- Emergency totem swap: below 3 hearts, if the player has neither Resistance nor absorption, a hotbar totem is moved to the offhand.
- Golden-apple use is attempted at 5 hearts or below when one is available.
- At 4 hearts or below, Auto Fight attempts to disengage with an ender pearl when one is available.

## Notes
- The Utilities page is an in-menu live status panel; it does not draw a permanent HUD overlay.
- This is a standalone Fabric mod. It does not patch, inject into, or bypass another client such as Bonk Client.
- Combat automation may be prohibited on multiplayer servers. Use only where permitted by the server rules.
- Potion automation, XP-bottle mending, water/wind-charge escapes, and advanced shield use are not implemented in this source.

## Build
Run `./gradlew build` with Java 21 and network access so Gradle can download the wrapper distribution and Minecraft/Fabric dependencies.
