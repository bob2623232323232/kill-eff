# Kill FX (Fabric, Minecraft 1.21.11)

When you kill a player or mob, an animated kill effect plays on them.

- 30 animated effects plus Random: Nuke, Thunder, Black Hole, Fireworks, Soul Ascend, Fire Tornado, Ice Shatter, Sonic Boom, Blood Burst, Angel, Sakura, Jackpot, Meteor, UFO, Skull, Heartbreak, Tombstone, Rainbow, Rocket, Disintegrate, Helix, Blade Storm, Portal, Supernova, Crown, Ghost, Matrix, Galaxy, Excalibur, Prison
- Menu with category filters, pixel icons, a detail panel and smooth scrolling
- Menu size 60-100%, effect speed 50-200%, performance mode
- Press **J** to open the menu. Change the key in the mod's own Settings tab.

How a kill counts: the killing damage must be your melee hit or your projectile. TNT, creepers, fall, fire and other players do not count.

## Build
Push this folder to GitHub: the `build` workflow runs and uploads `kill-fx.jar` as an artifact.
Or locally with Java 21 and Gradle 9: `gradle build` -> `build/libs/kill-fx.jar`.
Needs Fabric Loader 0.18+ and Fabric API for 1.21.11.

Settings are saved in `config/killfx.json`.
