# AKM Mod (Minecraft 1.20.1, Forge)

Adds a Kalashnikov AKM assault rifle.

- Find it in the Creative tab **Combat**, or craft it:
  ```
  I I I        I = iron ingot
  P B P        P = any planks, B = iron block
      P
  ```
- Ammo: **7.62x39mm Cartridge**. Craft 8 of them from 1 copper ingot + 1 gunpowder + 1 iron nugget.
- **Hold left mouse button**: aim down the sights (zoom, slower walking, steadier shots).
- **Hold right mouse button**: full-auto fire (600 rounds per minute).
- **R**: reload (2 seconds, needs cartridges in the inventory, key can be changed in Controls).
- The magazine holds 30 rounds. The bar under the item and the counter in the bottom right show the ammo.
- Bullets are instant and deal 4 hearts of damage, a headshot deals double. Recoil pulls the aim up while firing.
- A new rifle comes with a full magazine.
- Both hands hold the rifle in first and third person. First person has its own animation: hip, aiming, recoil, sprint, sway, reload.
- The rifle never breaks blocks or attacks in melee.

## Build

Push to GitHub. The workflow in `.github/workflows/build.yml` builds the mod.
Download the finished `.jar` from **Actions -> latest run -> Artifacts -> akmmod**.
Put the jar into the `mods` folder of Minecraft 1.20.1 with Forge 47.x.
