# Auto Combat (Fabric, Minecraft 1.21.11)

Client-side mod. Press **J** to open the menu (rebind it in Options > Controls > Key Binds).

**Auto Attack** - hits the closest hostile mob or player within 3 blocks whenever the held item's
cooldown is fully recharged, but only when your crosshair/view ray intersects the target. It does not move or aim for you. Ignores passive animals, pets,
villagers, teammates, creative-mode players and anything behind a wall.

**Auto Fight (sword only)** - instantly locks onto the nearest player (within 20 blocks), turns to
face them, walks up to them, circle-strafes and swings. It switches to the best sword in your
hotbar and does nothing if you have none. You can use Auto Fight and Auto Attack together or
separately.

Both pause while a menu is open and switch off when you leave a world. Requires Fabric Loader,
Fabric API, Minecraft 1.21.11, Java 21. Many servers forbid automatic combat - use it in singleplayer
or where it is allowed.


## Cobweb Combo keybind

The Cobweb Combo is registered as a normal Fabric key binding (default: Backspace). It can be rebound in Minecraft's Options > Controls > Key Binds screen under the Auto Combat category. The Auto Combat menu displays the currently assigned key and also includes an on/off toggle.

When enabled, the combo requires a sword and cobwebs in the hotbar. It only triggers against a valid player that is already within normal reach, visible, and directly under the crosshair. It attacks with the sword and then sends a cobweb placement interaction for the target's feet-level block. Actual placement is still subject to server-side block and interaction validation.
