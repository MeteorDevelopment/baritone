# Baritone

<p align="center">
  <a href="https://github.com/dekrom/baritone/actions/workflows/gradle_build.yml"><img src="https://github.com/dekrom/baritone/actions/workflows/gradle_build.yml/badge.svg" alt="Build"/></a>
  <a href="https://github.com/dekrom/baritone/actions/workflows/run_tests.yml"><img src="https://github.com/dekrom/baritone/actions/workflows/run_tests.yml/badge.svg" alt="Tests"/></a>
  <a href="https://github.com/dekrom/baritone/releases/"><img src="https://img.shields.io/github/v/release/dekrom/baritone?sort=date" alt="Release"/></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-LGPL--3.0-green.svg" alt="License"/></a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/MC-1.21.4-brightgreen.svg" alt="1.21.4"/>
  <img src="https://img.shields.io/badge/MC-1.21.5-brightgreen.svg" alt="1.21.5"/>
  <img src="https://img.shields.io/badge/MC-1.21.8-brightgreen.svg" alt="1.21.8"/>
  <img src="https://img.shields.io/badge/MC-1.21.11-brightgreen.svg" alt="1.21.11"/>
  <img src="https://img.shields.io/badge/MC-26.1-brightgreen.svg" alt="26.1"/>
  <img src="https://img.shields.io/badge/MC-26.2-brightgreen.svg" alt="26.2"/>
  <img src="https://img.shields.io/badge/MC-26.3-brightgreen.svg" alt="26.3"/>
</p>

A Minecraft pathfinder bot. This is a fork of [Baritone](https://github.com/cabaletta/baritone) by
[leijurv](https://github.com/leijurv), tracking the Fabric branches of
[MeteorDevelopment/baritone](https://github.com/MeteorDevelopment/baritone), with fixes aimed at the
one thing anarchy servers ask of a pathfinder: travelling a very long way, unattended, without
dying. Everything upstream Baritone does — `#goto`, `#mine`, `#follow`, `#build`, `#farm` — works
here unchanged.

Every fix lands on every supported Minecraft version, except the handful of bugs that only ever
existed on one of them.

## Supported versions

| Minecraft | Branch                                              | Java | Release tag       |
|-----------|-----------------------------------------------------|------|-------------------|
| 1.21.4    | [`1.21.4`](https://github.com/dekrom/baritone/tree/1.21.4)   | 21   | `v<version>-1.21.4`  |
| 1.21.5    | [`1.21.5`](https://github.com/dekrom/baritone/tree/1.21.5)   | 21   | `v<version>-1.21.5`  |
| 1.21.8    | [`1.21.8`](https://github.com/dekrom/baritone/tree/1.21.8)   | 21   | `v<version>-1.21.8`  |
| 1.21.11   | [`1.21.11`](https://github.com/dekrom/baritone/tree/1.21.11) | 21   | `v<version>-1.21.11` |
| 26.1      | [`26.1`](https://github.com/dekrom/baritone/tree/26.1)       | 25   | `v<version>-26.1`    |
| 26.2      | [`26.2`](https://github.com/dekrom/baritone/tree/26.2)       | 25   | `v<version>-26.2`    |
| 26.3      | [`26.3`](https://github.com/dekrom/baritone/tree/26.3)       | 25   | `v<version>-26.3`    |

Each Minecraft version has its own branch and its own release. Fabric only.

## Install

1. Grab the jar for your Minecraft version from [Releases](https://github.com/dekrom/baritone/releases).
   - `baritone-api-fabric-*.jar` — use this one if another mod (Meteor Client, an addon, your own
     mod) drives Baritone through its API. This is what most people want.
   - `baritone-standalone-fabric-*.jar` — everything exposed, for using Baritone on its own.
   - `baritone-unoptimized-fabric-*.jar` — not obfuscated. Use it when reporting a bug so the stack
     trace is readable.
2. Drop it in `mods/` next to Fabric API.
3. Type `#goto 1000 500` in chat.

Verify your download against `checksums.txt` on the release. See [SETUP.md](SETUP.md) for anything
more involved, and [USAGE.md](USAGE.md) for the chat commands.

## What this fork changes

### Elytra

`#elytra` is the reason this fork exists. Upstream's implementation is good at flying a computed
path and bad at everything around it: getting into the air, and getting out of trouble once the
world stops matching the path.

- **Takeoff from anywhere.** `elytraAutoJump` only knew how to walk to an overhang and step off it.
  With no overhang in reach — most of the overworld, and most of a nether highway — it spent a
  couple of seconds pathfinding and then told you to go find a cliff. It now falls back to jumping
  on the spot, opening the elytra on the way up the way a vanilla double tap does, and lighting a
  firework the instant it opens. Three ways it could previously stand still forever are fixed as
  well, including landing at exactly y=31 in the nether, where the old fixed takeoff goal was
  already satisfied where you stood.
- **A survival fallback.** When the solver ran out of options it returned a heading with no pitch,
  which in practice means holding the last pitch straight into the terrain. That is exactly the
  case that matters: the world changed under the path, a wall appeared, something knocked you off
  course. It now simulates the pitch range and flies whatever trajectory stays clear the longest,
  preferring the one that ends higher, and forces a firework when nothing else buys enough time.
- **Physics that match the server.** The flight simulation had drifted from
  `LivingEntity.updateFallFlyingMovement`: hardcoded gravity instead of the `GRAVITY` attribute, no
  Slow Falling, a cosine term from `Mth`'s lookup table with a factor vanilla does not have, a
  missing divide-by-zero guard that produced `NaN` when looking straight up or down, and drag as
  `float` where vanilla uses `double`. Every tick of error compounds across the horizon the solver
  picks a pitch from.
- **Recalculating instead of hoping.** A path node buried in terrain used to be noticed and
  ignored. The segment is now recomputed, rejoining the existing path at the last node still in
  open air.
- **`elytraPathLookahead`** exposes how far ahead the solver looks for a node to aim at (was a
  hardcoded 20). Higher cuts corners harder at firework speed.
- **`elytraStandingTakeoff`** turns the standing takeoff on and off. On by default, capped at three
  attempts so a bad spot cannot burn a stack of rockets.
- **Taking off from a hole.** Where a nether flight ends when the rockets run out is where the next
  one starts, and in the basalt deltas that is a crevice with walls a couple of blocks away on every
  side and open sky straight up. The standing takeoff asked for a path from your feet, and the
  pathfinder starts every path from the nearest 4×4×4 cube of air, found by a search that walks
  straight through walls — from a hole, very often a cube on the far side of one. The rocket flew at
  it, hit the wall and dropped back in. The path now starts from the first clear cube straight
  overhead. With a rocket burning, the survival solver takes the pitch that ends highest rather than
  the first one that survives, and it forces a rocket as soon as an impact is anywhere in its
  horizon instead of a dozen ticks out.
- **The takeoff rocket was never accepted.** It was lit in the same tick the elytra opened, which no
  vanilla client can do — its use packet goes out before the glide packet — and it carried the
  camera's rotation while that tick's movement packet carried the takeoff aim, two looks the
  server's movement checks compare. The rocket goes the tick after now, every use packet carries
  the rotation the movement packet will, and the solver assumes a rocket it has just lit is burning
  instead of planning an unboosted glide into the nearest wall while the entity is in transit. A
  takeoff the server refuses is reported as such.
- **Lava.** An elytra stays open in lava but does nothing there — vanilla moves you by the fluid rules
  — so the rocket is the only thrust, and it was aimed at a path that leads through the pond's wall
  while the landing logic asked for a new path from inside the pool twenty times a second. In lava
  the process now swims up, opens the elytra once it bobs out of the top (26.3 doesn't open one in
  lava), and if it sinks back in, aims straight up and lights rockets until it is out; the landing
  search waits.
- **Unfinished segments.** A recomputation around an obstacle that ran out of time short of its
  rejoin node had the old path stitched on anyway, leaving a blind jump through whatever lay
  between; every recomputation ended the same way, and the solver circled next to a path drawn
  through solid ground. An unfinished segment now stands on its own and is continued from where the
  search got to.
- **A cache that disagrees with the world.** Everything the solver does runs against the
  pathfinder's copy of the world, and when that copy was wrong nothing noticed, because the
  raytraces look at the same copy. A chunk packet the client discarded was packed as a real chunk
  made of air, and a chunk whose packing was missed stayed missed until a cancel. Discarded chunks
  are skipped now, and a collision, a "we are inside a block" verdict or a failed recomputation
  re-reads the chunks around the player.
- **A hung teardown.** The pathfinder context's teardown waited without limit for a native search
  that the cancel cannot interrupt. On 26.2, where the teardown hands back the semaphore the next
  engage needs, one hung search silently killed every later `#elytra` for the session; elsewhere it
  pinned a thread and leaked the context. The wait is bounded now, and a context whose search is
  still wedged after it is abandoned rather than freed underneath it.
- **Cancelling could crash the client.** The nether pathfinder's native context was freed once its
  own executors had drained, but the solver and the game thread raytrace through it outside those
  executors, and the octree interface caches a raw pointer into it. Running one of those against
  freed memory is a segfault, not an exception. It is freed under the lock they hold now, and every
  native call is fenced behind a flag that fails safe.
- **The XaeroPlus path overlay.** XaeroPlus finds the elytra path by field name, and the obfuscated
  jars renamed those fields, so the path never showed on its map. They keep their names now.

### Chunk cache

- Region files were rewritten in place, from the cache save thread, while everything else was
  reading them. A read that landed mid-rewrite got a truncated gzip stream and threw away a
  512×512 region's worth of cached terrain. Saves are written to a temp file and renamed over the
  old one, so a reader sees either the previous region or the new one. On 26.2 this is what the
  nether pathfinder reads with `elytraUseCache` on, and a region it fails to parse is gone for the
  rest of the flight.
- Waypoint files were written the same way, in place, and a save cut off mid-write — a crash, or
  the game exiting while the file was still being written — left a truncated file that the next
  load silently discarded, taking every waypoint of that tag with it. They are written to a temp
  file and renamed over the old one too, so an interrupted save keeps the previous waypoints.
- **RAM is bounded.** Regions were only dropped from RAM after the ten minute save, and only by
  distance from the player, so nothing capped how much of the cache stayed resident on a long trip.
  A maintenance thread now saves changed regions every 30 seconds (`cachedRegionsSaveIntervalSeconds`),
  drops regions nothing has touched for three minutes (`cachedRegionsIdleSeconds`), and then the
  least recently used ones while the cache is over 192 MiB (`cachedRegionsRamBudgetMB`). A region
  with unsaved changes is kept while they can still be saved; with `chunkCaching` off or no cache
  directory nothing ever saves them, so those regions are evicted like any other instead of pinning
  the whole session's terrain in RAM. A path calculation that reaches a region on disk but not
  in RAM loads it back in the background (`cachedRegionsLoadOnDemand`), so terrain seen in an
  earlier session counts again.
- **Less packing.** The check meant to skip empty sections tested for `null`, which modern chunks
  never are, so every all-air section cost 4096 block lookups to pack to zeros: most of an overworld
  column above the surface and the nether above the roof. Those are skipped now, and a chunk that
  unloads unchanged since it was packed on load is not packed again
  (`repackUnchangedChunksOnUnload` brings that back).
- **Server folder names.** Only Windows had the colon of a `host:port` server replaced, so on an
  NTFS drive mounted under Linux such a server never got a cache directory and every region save
  failed. Names are sanitised on every platform now, and an existing directory under the old name
  keeps being used.

### Pathfinding correctness

- Descending onto a block counted one block of fall too many; the fall ends on top of the block.
- `GoalRunAway` folded its bounding box's max corner against the running minimum, so with more than
  one position the box collapsed towards the minimum corner.
- The dimension height check compared a y coordinate against a block count, letting the search
  climb 64 blocks above the overworld build limit.
- Waterlogged fences, walls, panes, bars, stairs and leaves were treated as plain water and walked
  into.
- `fullyPassable` listed the blocks you cannot jump through one at a time, so powder snow, honey,
  berry bushes and anything in `blocksToAvoid` were considered jumpable. The hitbox is
  the same width in the air as on the ground.
- A diagonal's second corner was tested for lava but its magma check read the first corner again.
- `GoalNear` and `GoalRunAway` squared `int` coordinate differences, which overflow: a point 65,536
  blocks away could satisfy a two-block `GoalNear`. `GoalRunAway` also truncated its radius and
  threw when hashed without a y constraint.
- `#find` searched the cache around the player's y where it meant their z.

### Building

- `#litematica` could report Litematica as missing with it installed: the check for it pulled in one
  of Litematica's world classes before the game could load it.
- With `buildIgnoreDirection` or `buildIgnoreProperties` set, the comparison between the placed
  block and the schematic checked each property value by reference rather than by value. Right for
  every vanilla property by luck — small integers happen to be interned — and nothing guaranteed it
  stayed that way; it compares by value now.

### Pathing thread

- `ToolSet` read the live inventory from the calculation thread — a data race with the game thread —
  and cached break speeds in a plain `HashMap`. The hotbar and selected slot are now snapshotted on
  construction and the cache is concurrent.
- `assumeWalkOnWater` was read off the settings mid-calculation, so flipping it made the cost
  function inconsistent with the nodes already expanded. It is read once per `BlockStateInterface`.
- `cancelRequested` is written by the game thread and read by the calculation thread, and was not
  `volatile`.
- `bestPathSoFar` allocated a `BetterBlockPos` per node on every tick a calculation was running,
  before the cheap checks that almost always decide the outcome; `PathExecutor` built a whole
  `CalculationContext` per tick to read two fields off it.

### 26.2 and 26.3 only

- Nether pathfinder chunk packing wrote solid sections as air, so `#elytra` planned paths straight
  through terrain. The 26.2 port had replaced the removed `LevelChunkSection.SECTION_SIZE` (4096,
  blocks per section) with a local `16`, and the all-solid fast path then memset 2 bytes instead of
  512.
- Baritone's threadpool threads are daemon threads. As of 26.2 the game waits on non-daemon threads
  at shutdown and files a crash report if any are still alive.
- **Cancelling `#elytra` froze the game.** 26.2 keeps one pathfinder context alive across engages,
  and re-engaging blocked the game thread on the old one until it was freed. A path calculation
  cannot be interrupted — nether-pathfinder's `cancel()` sets a flag its search loop does not read —
  so the client hung for whatever the in-flight calculation had left, up to ten seconds. The engage
  is deferred onto the teardown now, and the calculation timeout is three seconds.
- **The endless `Failed to compute path to destination`.** That same persistent context is fed
  Baritone's region cache, and a region it fails to parse is never retried, so one bad read leaves
  a permanent hole in its world and every later calculation fails against it. Three consecutive
  failures discard the context so the next attempt starts from a clean cache; skipped while flying,
  where a reset would drop the elytra.
- The above-build-limit fallback divided by a horizontal distance of zero, making every step of a
  straight-up path `NaN`, and compared a squared distance against an unsquared 32.
- **Segfault in `getChunkOrDefault`.** The native path calculation ran under the read lock whenever
  terrain prediction was off, on the theory that it only reads the cache. With `elytraUseCache` it
  also parses region files into it, and an insert that rehashes the map under the solvers' lookups
  is heap corruption. A path calculation is always a writer now.
- **`#elytra` going idle mid-engage.** An engage deferred behind the old context's teardown left the
  process without a behavior, so it reported itself inactive and dropped its destination; the
  pathing manager stopped ticking it and anything polling for the goal issued it again. It stays
  active and keeps its destination until the engage lands.
- **`#mine` stopped picking up items.** Upstream's #5058 resolved loot tables through the client's
  registries, which never contain them, so every block had no drops. Reverted, as upstream did.

### Walking, mining, farming and building

Bugs found by going through upstream's open issues against this code. Most of these exist upstream too. Where
upstream has merged a fix of its own by 2026-12-22 (#5207, #5208, #5212, #5215 to #5218, and `93bbef803` outside
the elytra code), that one is used.

- **Walking.** Mud can be walked on, and bottom slabs climbed from mud and soul sand. Pillaring works while
  standing in tall grass. Wither roses are avoided. A door that blocks the end of a diagonal is noticed.
  Wading costs about what it takes, so paths prefer land again. With `allowWalkOnMagmaBlocks`, it also
  sneaks while mining its way off the magma.
- **Bucket falls.** The water is placed while sneaking, so landing on a crafting table or a furnace no
  longer opens it, falls aren't planned onto blocks that would take the water in, and only water a bucket
  can hold is picked up again.
- **Clicking.** Placing uses the rotation Baritone is aiming with, also with `freeLook` on, a failed or
  successful use ends the click the way it does in the game, and a block that is being mined is let go of
  when Baritone stops.
- **`#mine`** keeps exploring after the last known ore, stops hitting a block that turned into something
  else, releases the mouse when it is done, doesn't lose ores at the edge of its reach, and with
  `allowOnlyExposedOres` looks further than the first few hidden ones.
- **`#goto <block>`** looks for the block again while it is exploring.
- **`#farm`.** Only blocks with work to do count towards `farmMaxScanSize`, so ripe crops behind a field that
  is still growing are found. `#farm <range>` stays in its range when it picks up drops, and drops on
  soul sand are picked up.
- **Builder.** Blocks that can't be broken are left alone instead of being clicked forever. Standing in
  candles or snow layers no longer makes it think those are missing. Positions that were wrong when their
  chunk unloaded are looked at again.
- **Elytra.** With a goal inside a solid block the landing search starts at the end of the path instead of
  finding nothing. Nylium, snow blocks and the floor of basalt deltas away from lava count as landing spots. If
  there's no path while gliding it asks for one again. An inventory swap that has to wait until we stand still no
  longer stops the steering.
  While a path search has the terrain locked, up to three seconds, it keeps steering at what it steered at last
  instead of flying wherever the camera points, and a solver that doesn't stop can't freeze the next `#elytra`.
  26.3 no longer opens an elytra in lava at all: it now swims up and opens it on the way out of the top.
- **Settings.** An empty list stays empty after a restart, and setting names work with the system set to
  Turkish.
- **Cache.** Chests, ladders and cobwebs in cached overworld chunks are at their real height, and so is
  the extra cost near bedrock.
- **Rendering.** The beam over an XZ goal covers the whole height of the world, also when seen from high up.
- **API.** `BlockChangeEvent` is also sent when a single block changes, not only for updates of several.

### Later upstream changes

Upstream Baritone's work since the last release is carried here too, with the fixes above kept
wherever the two meet. New settings are off unless a default is given.

- **A faster search.** The A\* loop considers more movements per second: the dimension bounds and
  world border are read once per calculation instead of per block, the open set is a primitive
  heap, every block state carries its pathing flags in a field of its own (a new mixin on
  `BlockState`), the search thread has a 64k-entry position cache in front of the chunk lookup, and
  mining costs are remembered per position. Upstream measures 1.2 to 1.6 times the nodes per second.
  Those caches only exist while a search runs, which also closes a race between the game thread and
  the search thread. The fork's build height fix stays: a path may still end standing on the
  topmost block.
- **Equal positions hash the same.** `Vec3i.hashCode` is overwritten with `BetterBlockPos`'s hash,
  so a `BlockPos` and a `BetterBlockPos` for the same spot no longer end up as two entries of one
  hash map. It applies to every `BlockPos` in the game, not just Baritone's. The overwrite is global:
  it also reaches the integrated server of a singleplayer or LAN-hosted world, where vanilla's
  redstone wire then updates its neighbours in a different order than without Baritone. Multiplayer
  servers are unaffected.
- **Cache loads.** A region loads about three times faster: buffered streams and a height map worked
  out a word at a time. The files are byte for byte the same, and the atomic save is unchanged.
  `#explore` queues one background load per region instead of a thread per chunk per tick. The
  block scanner stops at the hit limit in each chunk, reads palettes directly, and no longer throws
  when the game resizes a section in the middle of a scan.
- **Doors.** Most movements, diagonals included, open doors on the way; passability follows the
  door's hinge and facing; falling out of a doorway no longer derails the path executor.
- **New ways to move.** `headHitters` sprint-jumps under low ceilings for the jump's speed boost,
  and `headHittersDiagonal` (default on) extends it to diagonals. `sprintJumping` sprint-jumps along
  straight stretches, up single steps and down small hills, each jump simulated first to land back
  on the path without fall damage; `sprintJumpingDiagonals` (default on) extends it to flat
  diagonals. `allowSwimming` swims along the surface at sprint-swim speed instead of wading along
  the bottom, and prices water that way; its `Entity` hook only acts with the setting on, while the
  `Player` hook makes the swim pitch follow Baritone's rotation whenever Baritone is steering,
  setting or not, so in the swimming pose the vertical pull follows the look the server is sent.
- **Movement fixes.** Sneaking was slowed twice, once by Baritone and once by vanilla. Waterlogged
  blocks with a solid top, such as top slabs, are floors rather than water. `jumpPenalty` applies
  to diagonal ascents. Swimming past a vine no longer gets stuck on it. With Frost Walker boots,
  walking over magma no longer sneaks and costs a plain walk, and the enchantment only counts in the
  slot it works in.
- **Elytra.** Cutting loops out of a path could drop the path's end: A B C B D C came out as A B D.
  The landing search treats cave air as air (upstream has this on 1.21.4 only so far), and also
  searches outward from the player: seeded only at the goal block, it never found a spot when that
  block was solid (a `#goal x z` aims at y 64), and the player circled until the rockets ran out. The obstacle
  check stops casting rays once one path node is visible. A path search holds the pathfinder
  lock for as long as it runs; the elytra solver used to block on it for all that time,
  uninterruptibly, and now waits in 100 µs steps, takes the lock the moment the search ends, and
  gives up when the tick cancels it.
- **Mining and farming.** `mineDropsConsiderSilkTouch` (default **on**) makes `#mine` also go for
  what a block drops under Silk Touch, stone for stone and the ore block for an ore, with block state
  selectors kept. `farmWaitForGrowth` keeps `#farm` running while nothing is ripe yet.
- **Smaller fixes.** The pickaxe and throwaway hotbar swaps only happen while pathing. `#resume` no
  longer unpauses the builder while reporting "Not paused", and the builder keeps a held sneak while
  it picks a block to break. `#follow`, the builder's goal assembly and the get-to-block rescan lost
  their quadratic or lock-holding parts, and legit mining no longer redoes ores it already knows.
  `#tunnel` parses its arguments, `#eta` uses fitting units, `#sel` pastes from the clipboard under
  the right name, tab completion finds modded ids typed without a namespace, `GuiClick` stops
  highlighting over the void, `VarInt` serialises correctly, the explore filter file is closed after
  reading, and `GoalAxis.equals(null)` returns false. On 26.3 the render staging buffers are
  finished once per frame rather than after every overlay.

Upstream has also replaced the native nether-pathfinder with a Java port. This fork still flies on
the native library, with the fixes above, and has not taken the port. Left out on purpose as well:
upstream's unboxed `ToolSet` cache, which would replace the concurrent one the pathing thread
relies on.

## Building

Java 21 for the `1.21.x` branches, Java 25 for `26.x` (see the table above).

```sh
./gradlew build          # jars land in dist/, with checksums.txt
./gradlew test
```

Tagging `v<version>-<mc>` on a version branch builds it and publishes the release.

## Docs

- [Features](FEATURES.md)
- [Installation & setup](SETUP.md)
- [Usage (chat control)](USAGE.md)
- [Settings](https://baritone.leijurv.com/baritone/api/Settings.html#field.detail)
- [API Javadocs](https://baritone.leijurv.com/) (upstream)

## API

The API is heavily documented. Anything outside the `baritone.api` package is not supported by the
API release jar.

```java
BaritoneAPI.getSettings().allowSprint.value = true;
BaritoneAPI.getSettings().primaryTimeoutMS.value = 2000L;
BaritoneAPI.getProvider().getPrimaryBaritone().getCustomGoalProcess().setGoalAndPath(new GoalXZ(10000, 20000));
```

## Credits

Baritone is by [leijurv](https://github.com/leijurv) and
[its contributors](https://github.com/cabaletta/baritone/graphs/contributors); it grew out of
[MineBot](https://github.com/leijurv/MineBot/). The Fabric branches this fork tracks are maintained
by [MeteorDevelopment](https://github.com/MeteorDevelopment/baritone). The elytra pathfinder is
[nether-pathfinder](https://github.com/babbaj/nether-pathfinder) by
[babbaj](https://github.com/babbaj).

For help with Baritone itself, the [Baritone Discord](http://discord.gg/s6fRBAUpmr) is the place to
ask. Issues with *this fork* belong [here](https://github.com/dekrom/baritone/issues).

## License

LGPL-3.0, same as upstream. See [LICENSE](LICENSE).
