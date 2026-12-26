# Glint Client

Visual client mod for Minecraft 1.21.11 (Fabric). Press **Right Shift** in game to open the menu.

- **Left click** a module: on or off
- **Right click** a module : settings and keybind
- **Right click again, Esc or the cross**: close the settings
- **Type** to search
- **Drag** a title bar to move a window, **right click** it to fold it

## Modules

- **Glint**: 51 animated enchantment glints with 9 effects, also on items without enchantment
- **Sky**: 9 built-in skies, plus the OptiFine-style skies in your resource packs
- **SlowSwing**: slower swing animation when hitting and mining
- **HitEffect**, **Trail** (25 styles), **Halo**, **Wings**
- **Waypoints**: labels, beams, arrows that guide you, and your last death location
- **Fly there**: type coordinates and fly to them. In survival this works in singleplayer; on a server you need permission to fly
- **Freecam** and **BlockESP**: in singleplayer, or in creative mode on a server
- **Spotify**: the song from the Spotify app or your browser at the top of the screen, with keys for next, previous and pause. The mod never sees your account or password (Windows and Mac)
- **Shorts**: YouTube Shorts or TikTok in a small window on top of the game, controlled with the arrow keys (Windows and Mac). On a Mac it can go to the next video by itself
- **Soundboard**: your own sounds on a key, also in [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat)
- **Sandbox**: Fly, Noclip, Speed, NoFall, FastMine, AutoFarm, Xray, MobOutline and BaseFinder for your own worlds. See [SANDBOX.md](SANDBOX.md)
- **Fullbright**
- **Halo** and **Aura**: a 3D halo and a glow around you, in many shapes and colors
- **JumpCircle**: 20 drawings of light that stay on the ground where you jump and slowly fade
- **Pictures in the menu**: right-click Wings, Cape, Halo, Aura, Sky, Haze, Lampposts or Waypoints to see how each style looks before you choose it
- **Knives**: your sword looks like one of 16 knives in 18 skins, with tricks when you take it out and a key (I) to show it off. Damage and reach stay the same
- **Backbling**: a jetpack, crystals, crossed blades, a shield, a slime, a boombox, a spell book or a lantern on your back, all moving. Only on your own screen
- **Skins**: 8 skins made for Glint Client, or your own from a folder. Only on your own screen
- **3D Skins**: hair, hats and jackets of skins stick out in 3D
- **SkyLyrics**: the words of the song you play, right in front of you or in the sky, in time with the music. Sends the title and artist to [lrclib.net](https://lrclib.net) to find them
- **ChatTranslator**: translates what others say, and your own message when you type `en:` before it. Sends the text to [mymemory.translated.net](https://mymemory.translated.net)
- **Notifications**: cards that slide in for modules, songs, warnings and messages
- **Lampposts**: lampposts around you that give real light, only on your own screen
- **Haze**: colored haze in the distance
- **Sky**: also plain sky colors and your own color mix
- **Hitboxes**: colored hitboxes like F3 + B, not through walls
- **Wings**: real 3D wings that open, flap and dive with your elytra
- **Cape**: any official cape or your own picture, only on your own screen
- **Theme > Update Glint Client**: installs the newest release
- **ClearView**: no haze, so you see as far as your render distance
- **NetherSearch**: remembers which parts of the Nether you have searched and points at the best next one: close, ahead of you, and without leaving holes. Shows how many parts are done and how many fortresses you found
- **FortressFinder**: the nearest Nether fortress in singleplayer; on servers it marks a fortress once you can see it. Also puts it on Xaero's Minimap, and the waypoint goes away when you arrive
- **ArrayList**, **FPS**, **Coords**, **Theme**

Only you can see the cosmetics. The TP button uses `/tp`, so it only works where you may use that command.

## Your own sky

Drop a `.png`, `.jpg` or sky pack `.zip` on the open menu, or put it in `config/glintclient/skies`.
A 3:2 image is read as an OptiFine sky; any other image is wrapped around you as a panorama.

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for 1.21.11.
2. Put the jar from [Releases](../../releases) and [Fabric API](https://modrinth.com/mod/fabric-api) in your `mods` folder.

Check the rules of a server before you use mods there.
