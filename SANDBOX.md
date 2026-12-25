# Sandbox

Powers for your own world: **Minecraft 1.21.11, Fabric**. Fabric was chosen because Glint Client already runs on it and it follows new Minecraft versions quickly.

The sandbox shows how these mechanics work. It is not for other people's servers and has no setting that makes it work there.

## Rules

- Cheating on public servers breaks their rules and usually ends in a ban. It also spoils the game for others.
- This project contains no anti-cheat bypass, no ban evasion and no faked packets. Requests for those are not accepted.
- Look up the Minecraft EULA and the rules of a server yourself before you use any mod there.

## The gate

There are two layers.

1. **By design.** Fly, Noclip, Speed, NoFall, FastMine and AutoFarm run on the server that is built into singleplayer (`Sandbox.serverTick`). They change real values there. On another server that code never runs.
2. **By check.** Xray, MobOutline and BaseFinder only look at data the game already has, so they need a check (`Access.sandbox`):

```java
public static boolean sandbox() {
    Minecraft mc = Minecraft.getInstance();
    if (mc.getSingleplayerServer() != null) return true;
    return mc.getConnection() != null
            && mc.getConnection().getConnection().getRemoteAddress() instanceof InetSocketAddress a
            && a.getAddress() != null && a.getAddress().isLoopbackAddress();
}
```

The check runs every tick and turns the module off elsewhere. There is no allowlist in a settings file on purpose: such a list could be filled with anybody's server.

## Features

| Feature | How it works in your world | On public servers |
|---|---|---|
| Fly | `Abilities.mayfly` on the server player | Not allowed |
| Noclip | `noPhysics` on both sides, plus flight | Not allowed |
| Speed | Modifiers on `MOVEMENT_SPEED` and `JUMP_STRENGTH` | Not allowed |
| NoFall | Modifier on `FALL_DAMAGE_MULTIPLIER` | Not allowed |
| FastMine | Modifier on `BLOCK_BREAK_SPEED` | Not allowed |
| AutoFarm | Real drops, one seed is planted again | Often not allowed |
| Xray | Other blocks get `RenderShape.INVISIBLE` | Not allowed |
| MobOutline | The glowing outline of the game itself | Usually not allowed |
| BaseFinder | Counts storage blocks per loaded chunk | Not allowed |

### Why servers block them

- **Fly, Noclip, Speed:** the server decides where you are. It puts players back who move too fast or through blocks, and kicks players who float too long. Anti-cheat plugins compare every step with what is possible.
- **NoFall:** the server works out the fall by itself. A client that claims to stand on the ground in mid-air stands out.
- **FastMine:** the server knows how long a block takes and refuses blocks that break too early.
- **AutoFarm:** rules differ. Servers notice perfectly regular actions and actions without looking at the block.
- **Xray, BaseFinder:** unfair to people who hide their base or dig honestly. Servers can hide ores until they are visible, and staff can see odd digging patterns.
- **MobOutline:** gives information others do not have. Servers can stop sending mobs you cannot see.

## Build and test

```
./gradlew runClient      # play in a development copy
./gradlew build          # the jar appears in build/libs
./gradlew testRealJar    # starts Minecraft with that jar and tries every feature
```

Create a singleplayer world, press Right Shift and use the **Sandbox** window.

## Choices

- Server-side values instead of tricks, so the game stays consistent and saves normally.
- Everything is put back when you turn it off. After Fly you land softly, after Noclip you end up above the ground.
- MobOutline never outlines players.
- Xray is tested with the normal renderer of Minecraft, not with Sodium.

## Next steps

- Presets per world, a list of found bases, crops in a choosable area.
