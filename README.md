# Kill FX (Fabric, Minecraft 1.21.11)

When you kill a player or mob, they blow up (or burst into fireworks, lightning, souls and more).

- 11 themes (Void, Ember, Frost, Ocean, Storm, Sakura, Forest, Neon, Royal, Sculk, Warden) plus My Theme, built from your custom effect, each with 25 effects plus Random
- Custom effects (up to 8): three particles, 13 shapes, amount, speed, up to 3 waves, sound and pitch
- Side preview (left, right or off), tabs on left, right or top, or the Classic layout
- Menu size 50-100%, effect speed 50-200%, performance mode
- Press **J** to open the menu. Change the key in the mod's own Settings tab.

How a kill counts: the killing damage must be your melee hit or your projectile. TNT, creepers, fall, fire and other players do not count.

## Build
Push this folder to GitHub: the `build` workflow runs and uploads `kill-fx.jar` as an artifact.
Or locally with Java 21 and Gradle 9: `gradle build` -> `build/libs/kill-fx.jar`.
Needs Fabric Loader 0.18+ and Fabric API for 1.21.11.

Settings are saved in `config/killfx.json`.
