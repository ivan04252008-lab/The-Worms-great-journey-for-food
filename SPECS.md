# Worm Maze Game — Specifications

**Working title:** *The Worm's Great Journey for Food*
**Author:** Ivan Yang
**Course:** CS180 (introductory Java)
**Target environment:** Ed, run with `java Main.java` (no Maven, no Gradle).

> This document is the single source of truth for *what* the game must do.
> `DECISIONS.md` is the author's decision log and must never be modified by
> tooling or implementation work. This file only *reads* the assignment
> concept; it does not duplicate or replace the decision log.

---

## 1. Game Overview

The player controls a worm inside a maze. Each level contains a maze-like
layout of walls, collectible apples, roaming/chasing enemies, and a single exit
that is initially locked by a door. To finish a level the player must collect a
required number of apples, which unlocks the door, and then walk into the exit.
The game has **three levels** that grow larger and harder. The player has
**three lives**; losing all lives ends the game. Stars are awarded per level
based on how many apples were collected, and a final victory screen shows the
total stars. There will be a sign below the lives that tell you how much more apples you need to unlock the exit.

The **required game twist** is the *Temporary Apple Power-Ups* system
(Red = health, Green = player speed, Yellow = enemy slowdown). See Section 7.

Design philosophy for this course: keep the implementation **beginner-friendly**,
**grid/turn-based** (entities move cell-to-cell, not with pixel physics), and
keep **all game logic testable without opening a window** (see Sections 9–10).

---

## 2. Detailed Gameplay Rules

### 2.1 Movement model (chosen for simplicity and testability)
- The world is a square-cell grid (provided by `Grid.java`). Each entity occupies
  exactly one cell.
- Entities move **one cell at a time** and respect a per-entity **move cooldown**
  measured in elapsed milliseconds, so movement is smooth on screen but still
  discretely grid-based and never passes through a wall.
- Player base move cooldown: **220 ms** per step.
- While the **Green speed** power-up is active, player cooldown drops to **140 ms**
  (≈1.5× faster).
- The player presses/holds an arrow key (or WASD); the worm steps one cell in the
  last-pressed direction whenever its cooldown has elapsed and the target cell is
  walkable.

### 2.2 Direction and boundaries
- Four directions: Up, Down, Left, Right (keyboard-driven).
- The player **cannot** move into a wall cell or out of the grid boundary; such a
  move is simply ignored (the worm stays put and keeps facing that direction).

### 2.3 Apples
- Stepping onto an apple cell collects it. Apples disappear after being collected
  and are **not** re-added on the same playthrough of that level.
- Each level tracks `applesCollected` and `applesRequired`.
- Apples are placed only on reachable open cells (guaranteed by the hand-authored
  layouts in Section 6).

### 2.4 Exit / door
- Each level has one exit cell and one door cell that visually blocks the exit.
- The door is solid while `applesCollected < applesRequired`.
- When `applesCollected >= applesRequired`, the door becomes walkable and its
  appearance changes (open door). The exit cell then advances the level when the
  player steps onto it.

### 2.5 Enemies and collisions
- Two enemy types: **White Bird** (random movement, from Level 1) and **Crow**
  (chases the player, from Level 2). See Section 4.
- If an enemy enters the player's cell (or the player enters the enemy's cell),
  the player is "caught": lose 1 life, respawn at a safe cell, and gain a short
  **invulnerability window**.
- **Invulnerability:** for **1500 ms** after being caught, the player cannot lose
  another life. During this window the worm blinks.
- **Anti-trap on respawn:** the player respawns at the level start cell; the game
  guarantees no enemy is within **2 cells** (Manhattan distance) of the spawn. If
  one is, that enemy is relocated to its own spawn point before play resumes.

### 2.6 Lives
- Player starts a game with **3 lives** (max 3).
- A collision removes 1 life. Reaching 0 lives triggers the **Game Over** screen.
- A Red Apple adds 1 life, clamped to a maximum of 3 (never exceeds 3, and a Red
  Apple collected at full lives is still consumed but grants no extra life — see
  Section 7.4).
- Lives are **preserved across levels**; they are not reset between Level 1 → 2 → 3.
  A brand-new game (from Restart or fresh start) resets lives to 3.

---

## 3. Screens and Game Flow

The game has five states. `GamePanel` is the single Swing component; it routes
keyboard input and rendering through the current state held by the `Game` object.

| State | Name | Description |
|-------|------|-------------|
| `TITLE` | Title Screen | Game name, objective, controls, the three apple effects, and a **Start** button (click or press Enter). |
| `PLAYING` | Gameplay | Maze + sprites + HUD (lives, level, star progress, apples-collected/required, active power-up + remaining time). |
| `LEVEL_TRANSITION` | Level Complete | Brief screen showing the level's stars earned; advance on key/click. Loads next level. |
| `GAME_OVER` | Game Over | Loss message + **Restart** button (click or Enter). Restarts a fresh game at Level 1. |
| `VICTORY` | Victory | Shown after completing Level 3: victory message, per-level star breakdown, total stars, and a **Play Again** / restart option. |

### 3.1 Flow
1. Launch → `TITLE`.
2. Start → `PLAYING` at Level 1 (lives = 3, stars reset).
3. Reach unlocked exit → `LEVEL_TRANSITION`. Save stars for the current level.
   - If current level < 3: reset level-specific state (apples, enemy positions,
     power-ups, door) but **preserve lives**; increment level; → `PLAYING`.
   - If current level == 3: → `VICTORY`.
4. Lose last life → `GAME_OVER`.
5. Restart from `GAME_OVER` or `VICTORY` → fresh game at Level 1 (full reset,
   Section 3.2).

### 3.2 Full reset (Restart) must reset
- Player lives → 3.
- Current level → 1.
- Apples collected / required for the current level → rebuilt from Level 1 layout.
- Stars for all levels → 0.
- Active power-up and its timer → cleared.
- Enemy positions, behavior, and animation frames → rebuilt from layout.
- Player position, facing, animation, invulnerability → rebuilt from spawn.
- Door state → locked.

### 3.3 Demonstration shortcut (for the 3-minute demo)
- Pressing **`N`** during `PLAYING` immediately completes the current level (it
  awards stars from apples collected *so far* and follows the same transition
  logic). This lets the player reach later levels quickly.
- `N` has **no effect** in `TITLE`, `GAME_OVER`, or `VICTORY` so it cannot skip
  past a screen the grader expects to interact with.
- `N` does **not** collide with movement keys. It must be documented in the README.

### 3.4 Keyboard map (default)
| Key(s) | Action |
|--------|--------|
| Arrow keys / `W` `A` `S` `D` | Move worm up / left / down / right |
| `Enter` / `Space` | Confirm (Start / Restart / continue transition) |
| `N` | Demo: skip to next level (only in `PLAYING`) |
| Mouse click | Click on-screen buttons (Start / Restart / Play Again) |

---

## 4. Player and Enemy Behavior

### 4.1 Player (the worm)
- Grid movement per Section 2.1; cannot pass walls or leave the grid.
- Remembers the most recent **horizontal facing** (left or right) for vertical
  animation (Section 5).
- Tracks lives, current cell, move cooldown, power-up effects, invulnerability
  timer.

### 4.2 White Bird (random)
- Appears in **Level 1** (1 in Level 1; also 1 in Levels 2 and 3).
- On each of its cooldown ticks, picks a direction at random from the directions
  that are **walkable** (not a wall, not out of bounds). If none are walkable, it
  stays put for that tick.
- White Bird move cooldown: **420 ms** per step (slower than the chasing Crow and
  slower than the player's base 220 ms, so it is avoidable).
- Animates through its 4 frames while moving.

### 4.3 Crow (chaser)
- Appears starting in **Level 2** (1 in Level 2; 2 in Level 3).
- On each cooldown tick, chooses the walkable neighbor cell that **minimizes the
  Manhattan distance to the player's current cell**. Ties are broken deterministically
  (prefer horizontal move toward player, then vertical). This makes chasing
  meaningfully harder than the White Bird.
- Crow move cooldown: **320 ms** per step (faster than the player's base 220 ms is
  false — note the player is faster; the Crow is faster than the White Bird but
  slightly slower than the player, so the player can outrun it but must keep
  moving; with Green speed the player can clearly escape it).
- Cannot move through walls. The Crow may be blocked by walls; it does **not** use
  full pathfinding (kept beginner-friendly). This is intentional: it is aggressive
  but not perfect.
- Animates through its 4 frames while moving.

### 4.4 While Yellow (enemy slowdown) is active
- All enemy cooldowns are multiplied by **1.5** for the 5-second duration
  (e.g., Crow 320 → 480 ms, White Bird 420 → 630 ms).

### 4.5 Catching the player
- Triggered when an enemy and the player occupy the same cell and the player is
  not invulnerable. Reduces lives by 1 and applies respawn + invulnerability per
  Section 2.5. If lives hit 0 → `GAME_OVER`.

---

## 5. Sprite Animation Rules

All sprite images are loaded **by filename only** (no absolute or machine-specific
paths). Use `ImageIO.read(new File(filename))` as the starter `PixelSprite` does.

> **Filename note (assumption A-1, see Section 13):** the PNG files actually
> present in the workspace use a **double extension**: `Worm-1.png.png`,
> `White Bird-1.png.png`, `Crow-1.png.png`, etc. The spec text in the brief uses
> the clean form (`Worm-1.png`). Implementation must load the files that exist on
> disk. A small constant/helper resolves the logical name (`Worm-1.png`) to the
> on-disk name (`Worm-1.png.png`) so this stays in one place. Whichever naming the
> author finalizes, all code must reference the same constant table.

### 5.1 Worm (player)
- Frames **1–4** (`Worm-1..4`) = left-facing animation.
- Frames **5–8** (`Worm-5..8`) = right-facing animation.
- Base frame standing-left = `Worm-1`; base frame standing-right = `Worm-5`.
- While moving, cycle frames in order (1→2→3→4→1… or 5→6→7→8→5…) at a fixed
  animation rate (advance one frame every ~2 game ticks / ~128 ms).
- **Up/Down movement** reuses the most recent horizontal facing: if the last
  horizontal move was left, animate the left set (1–4); if right, animate the
  right set (5–8).
- When stationary, show the base frame of the current facing (`Worm-1` or `Worm-5`).

### 5.2 White Bird
- Frames **1–4** (`White Bird-1..4`) cycle while it moves.
- When it pauses (no walkable direction), show frame 1.
- A horizontal flip for the opposite facing is optional polish, not required.

### 5.3 Crow
- Frames **1–4** (`Crow-1..4`) cycle while it moves; show frame 1 when idle.

### 5.4 Apples and doors are NOT sprites
- Red, Green, and Yellow apples and the wall/door/exit tiles are drawn directly
  with `Graphics2D` (Section 7.1, 8). They require no PNG files.

---

## 6. Maze and Level Design

### 6.1 Layout strategy (guarantees a solvable maze)
- All three layouts are **hand-authored as 2D character arrays** (a `Level`
  "blueprint" string grid). Hand-authoring guarantees reachability and avoids
  unwinnable random mazes.
- Cell codes (extend `Grid`'s terrain int or map at load time):
  - `#` = WALL (solid to all)
  - `.` = open ground (walkable)
  - `P` = player spawn (walkable)
  - `E` = exit tile (walkable only when unlocked)
  - `D` = door tile (solid when locked, walkable when unlocked) — adjacent to `E`
  - `a` = generic apple position; specific apple type is assigned at load time
  - `W` = White Bird spawn (walkable)
  - `C` = Crow spawn (walkable)
- **Reachability rule:** before a layout is accepted, a flood fill from `P` over
  all walkable cells (treating the door `D` as open, since it can always be
  unlocked) must reach the exit `E` and every apple and every enemy spawn. The
  provided levels must satisfy this; a small dev-only assertion can verify it at
  load. If a level ever fails this check, it is a bug to fix in the layout.

### 6.2 Per-level parameters

| Level | Grid (cols × rows) | Total Apples Placed | Apples Required to Unlock Exit | White Birds | Crows | Notes |
|-------|-------------------|---------------------|--------------------------------|-------------|-------|-------|
| 1 | 13 × 9  | 8  | 3  | 1 | 0 | Small, gentle maze; teaches mechanics. |
| 2 | 15 × 11 | 12 | 5  | 1 | 1 | Larger, more corridors; introduces the Crow. |
| 3 | 17 × 13 | 16 | 7  | 1 | 2 | Largest, most winding; two Crows, longest haul. |

> These **Total Apples** and **Required to Unlock** values are authoritative.
> The star thresholds for the same per-level totals/requirements are defined in
> one master table in **Section 8.2** so the two never drift apart.

- Cell pixel size stays **64 px** (as in `Main.java`); the window may be sized to
  fit the current level's grid (center it using `Grid`'s offset logic).
- Apple type distribution per level (fixed, not random, for testability):
  - Red, Green, and Yellow apples are each placed at least once per level; the
    remaining apple cells are Red apples. Exact type per cell is encoded in the
    blueprint (use `r`/`g`/`y` letters instead of `a` for the specials, `a` for
    ordinary red filler). This makes "apple collection progress" deterministic and
    testable.

### 6.3 Door / exit visual
- Locked door: drawn as a brown plank/barred rectangle over the `D` cell.
- Unlocked door: drawn open (e.g., outline only / green tint) to signal it is
  passable.
- Exit `E`: a glowing/green tile so the destination is obvious.

---

## 7. Apple and Power-Up Mechanics (the Twist)

### 7.1 Apple appearance (drawn with `Graphics2D`, distinct at a glance)
- **Red Apple:** red circle with a small green leaf + brown stem.
- **Green Apple:** green circle with a leaf + stem.
- **Yellow Apple:** yellow/gold circle with a leaf + stem.
- Same shape/size across types so only **color** differs → quick identification.

### 7.2 Power-up rules (the named twist)
- Three effect apples: Red (health), Green (player speed), Yellow (enemy slowdown).
  (Ordinary "filler" apples in a level are Red apples too; they still restore
  health per Section 7.4.)
- **Duration:** each non-health effect (Green, Yellow) lasts exactly **5000 ms**.
- **One effect at a time:** at most one *timed* effect (Green or Yellow) may be
  active. Collecting a different timed apple **replaces** the current effect and
  restarts the 5000 ms timer.
  - Collecting Green while Green is active simply refreshes Green's timer.
- **Expiration:** when the 5000 ms elapse, movement/enemy speeds return to normal
  and the HUD clears the power-up indicator.
- **Red (health)** is **instantaneous**, not a timed effect: it adds a life (clamped
  to 3) and does not occupy or interrupt the active timed-effect slot.

### 7.3 HUD for power-ups
- While a timed effect is active, show its name and remaining whole seconds
  (e.g., `SPEED 4s`, `SLOW 3s`) at the top/side of the gameplay screen.

### 7.4 Effects, made concrete (noticeable but small)
- **Red:** `lives = min(3, lives + 1)`. At 3 lives, no change (still consumed).
- **Green:** player cooldown 220 → 140 ms for 5000 ms. (≈1.5× faster.)
- **Yellow:** every enemy cooldown × 1.5 for 5000 ms.
- Effects are intentionally mild so they help without trivializing the maze.

### 7.5 Testability requirement
- The power-up system lives in a GUI-free `PowerUpManager` class driven by a
  **controllable clock**. It exposes a method such as `advanceTime(long deltaMs)`
  (or `tick(long nowMs)` given an injectable time source) so tests can simulate
  the full 5 seconds without sleeping. See Section 10.

---

## 8. Lives, Stars, Victory, and Defeat

### 8.1 Lives & HUD
- Current lives shown during all of `PLAYING` (e.g., worm-heart icons or "Lives: 3").

### 8.2 Star system (one authoritative, gap-free table)

Stars are awarded when a level is completed, based on how many of the level's
**total** apples the player collected **before leaving**. The thresholds are
defined here as **explicit integers** (no percentages, no gaps) and must match the
Total/Required values in **Section 6.2** exactly.

**General rule (identical for every level):**
- **3 stars** — collected **all** apples (`collected == total`).
- **2 stars** — collected **at least 75% of total**, rounded **up**, but fewer than
  all (`twoStarMin <= collected < total`).
- **1 star** — collected **at least the unlock requirement**, but fewer than
  `twoStarMin` (`required <= collected < twoStarMin`).
- The exit only unlocks at `required`, so a completed level always earns **at least
  1 star**.

**Authoritative per-level table** (these integers are the source of truth;
`total`/`required` here must equal Section 6.2):

| Level | Total apples | Required to unlock (≥1★) | 2★ threshold (`twoStarMin`) | 1★ range | 2★ range | 3★ range |
|-------|--------------|--------------------------|-----------------------------|----------|----------|----------|
| 1 | 8  | 3 | 6  | 3–5  | 6–7  | 8   |
| 2 | 12 | 5 | 9  | 5–8  | 9–11 | 12  |
| 3 | 16 | 7 | 12 | 7–11 | 12–15| 16  |

- `twoStarMin = ceil(0.75 × total)` → Level 1: `ceil(6)=6`, Level 2: `ceil(9)=9`,
  Level 3: `ceil(12)=12`. These match the table above.
- The ranges are contiguous and cover every value from `required` to `total` with
  **no gaps and no overlaps**.
- The **star progress** shown on the HUD while playing reflects the star tier the
  player is *currently* on track to earn, recomputed live from `applesCollected`
  against this table.
- On completion, the tier for that level is saved in an array `stars[3]` (1–3 per
  level; 0 only if a level is somehow left without unlocking, which normal play
  prevents).
- **Victory screen** displays `stars[0]`, `stars[1]`, `stars[2]` and their sum
  (max 9).

### 8.3 Defeat
- Lives reach 0 → `GAME_OVER` screen with a Restart button. Restart performs the
  full reset of Section 3.2.

### 8.4 Victory
- Completing Level 3 → `VICTORY` screen (Section 3).

---

## 9. Suggested Class Architecture and Responsibilities

Class names below match the existing starter files where applicable. Keep the set
small; do **not** create a class for every trivial operation.

| Class | GUI? | Responsibility |
|-------|------|----------------|
| `Main` | yes | Entry point; builds the `JFrame`, creates `GamePanel`, hands the panel a `Game`. |
| `GamePanel` (exists) | yes | `JPanel` subclass: owns the `javax.swing.Timer`, forwards keyboard to `Game`, calls `Game.update(dt)` then renders via `Game` + `Graphics2D`. Handles on-screen button hit-testing. |
| `Grid` (exists) | no | Cell grid + coordinate conversions + terrain codes (already present). Extend terrain codes for walls/door/exit if needed. |
| `Game` | no | Top-level state machine (`TITLE/PLAYING/LEVEL_TRANSITION/GAME_OVER/VICTORY`), current level, lives, per-level stars, demo-skip, level load/advance, full reset. The single object tests drive. |
| `Level` | no | Holds one level's blueprint-derived data: maze, spawn, apples, enemies, exit/door, `applesRequired/Collected`, unlock state, reachability check. Builds itself from a blueprint string. |
| `Maze` | no | Thin wrapper/validation around the wall grid: `isWalkable(col,row,doorOpen)`, bounds checks, flood-fill reachability. (Can be merged into `Grid`/`Level` if simpler — keep one of them, not three redundant copies.) |
| `Player` | no | Worm cell position, facing, move cooldown/timer, animation frame index, lives, invulnerability timer, power-up-modified speed. |
| `Enemy` (abstract/base) | no | Common fields (cell, cooldown, animation frame) + `step(Game)` template method. |
| `WhiteBird` | no | Random-walk `step` (Section 4.2). |
| `Crow` | no | Greedy chase `step` (Section 4.3). |
| `Apple` | no | Position + `AppleType {RED, GREEN, YELLOW}` + collected flag; describes its effect. |
| `PowerUpManager` | no | The twist. Tracks the single active timed effect, its remaining time, `applyType(AppleType)`, `advanceTime(long)`, `isSpeedActive()`, `isSlowActive()`, `getRemainingSeconds()`, `reset()`. |
| `Sprite` / `PixelSprite` (exist) | yes | Image loading + draw. Reuse for worm/bird/crow frames. |

> `Maze` and `Level` overlap; pick the arrangement that stays simplest and document
> the choice. The requirement is clean separation of logic from GUI, not a fixed
> number of classes.

---

## 10. Game Logic / GUI Separation

- **No `javax.swing`/`java.awt` types (other than maybe a plain color/enum) leak
  into `Game`, `Level`, `Maze`, `Player`, `Enemy`, `WhiteBird`, `Crow`, `Apple`,
  `PowerUpManager`.** These classes contain pure game state and rules.
- All time-dependent behavior is driven by an explicit **delta-time** or an
  **injectable clock** parameter (e.g., `Game.update(long deltaMs)`,
  `PowerUpManager.advanceTime(long deltaMs)`), never by `System.currentTimeMillis()`
  called internally or by `Thread.sleep`. This is what makes power-up timing and
  cooldowns unit-testable.
- Rendering (`GamePanel.paintComponent`) only *reads* the state of the `Game`/`Level`
  objects and draws them; it does not mutate core rules. Input handling converts a
  key press into a call to a logic method (e.g., `game.handleKey(...)`), so logic
  can be exercised headlessly by calling those methods directly in tests.
- Because logic is GUI-free, tests instantiate `Game` (or smaller classes) directly
  with no window.

---

## 11. JUnit Testing Plan

**Runner:** the provided standalone jar `junit-platform-console-standalone-1.14.3.jar`.
**Requirement:** at least **10 meaningful** tests that assert real behavior (not
just getters/constants). **At least 3 must test the twist (power-ups).**

Suggested test suite (each maps to the numbered brief requirements):

| # | Test | What it asserts |
|---|------|-----------------|
| 1 | playerMovesInOpenDirection | From an open cell, moving toward a walkable cell changes position by one cell. |
| 2 | playerBlockedByWall | Attempting to move into a wall leaves position unchanged. |
| 3 | playerCannotLeaveBounds | Attempting to move off the grid edge leaves position unchanged. |
| 4 | appleCollection | Stepping onto an uncollected apple marks it collected and increments `applesCollected`. |
| 5 | collectionProgressCounted | Collecting several apples yields the correct running count vs. required. |
| 6 | exitLockedUntilRequirement | `isExitUnlocked()` is false while `collected < required`. |
| 7 | exitUnlocksAfterRequirement | `isExitUnlocked()` becomes true at `collected >= required`; door becomes walkable. |
| 8 | enemyCollisionReducesLife | A forced same-cell collision (outside invulnerability) reduces lives by 1 and applies invulnerability/respawn. |
| 9 | gameOverOnZeroLives | Losing the last life sets state to `GAME_OVER`. |
| 10 | levelProgression | Reaching an unlocked exit on Level 1 advances to Level 2 and resets level-specific state while preserving lives. |
| 11 | powerUpActivation (twist) | Applying GREEN makes `isSpeedActive()` true and reports the player's faster cooldown. |
| 12 | powerUpExpiresAfterFiveSeconds (twist) | After `advanceTime(5000)` the effect is inactive and speed returns to normal. |
| 13 | powerUpReplacement (twist) | Applying YELLOW while GREEN is active replaces GREEN with YELLOW and restarts the 5s timer. |
| 14 *(extra)* | redAppleHealthCap | Red apple at 3 lives does not exceed the maximum. |
| 15 *(extra)* | starThresholds | Apples collected map to the correct 1/2/3-star tier at boundaries. |

**Power-up timing in tests:** use `PowerUpManager.advanceTime(...)` with explicit
millisecond deltas (e.g., `advanceTime(4999)` still active, `advanceTime(1)` more
→ expired). No test may `Thread.sleep`.

**Tests must go in `*Test.java` files in the top-level folder** so they run with
the standalone jar (see Section 12 for the command). Tests instantiate logic
classes directly (no `GamePanel`/`JFrame`).

---

## 12. README and Ed Compatibility Requirements

**Ed / build constraints**
- Run with `java Main.java` — Java single-file source launcher. To make this work
  while still referencing multiple classes, **all `.java` files must live in the
  top-level workspace folder** with **no `package` declaration** (matches the
  current starter files).
- **No Maven or Gradle.** No external dependencies beyond the JDK and the provided
  JUnit standalone jar.
- **Image loading by filename only** (e.g., `Worm-1.png`), never an absolute path.
  (See assumption A-1 about the actual `*.png.png` filenames on disk.)
- Keep it beginner-friendly: simple loops, clear method names, Javadoc on every
  class and public method in the style of the existing starter files
  (`@author`, `@version`).

**`README.md` must contain (to be authored later — NOT written now):**
1. Game description.
2. Objective and rules.
3. Controls (arrow keys/WASD, Enter/Space, buttons, and the **`N`** demo skip key).
4. Description of all three apple types and their effects + 5s duration.
5. Description of both enemies (White Bird random, Crow chaser).
6. How to compile & run in Ed: `java Main.java`.
7. How to run the tests with the standalone jar, e.g.:
   `java -jar junit-platform-console-standalone-1.14.3.jar --class-path . --scan-class-path`
   (final exact command to be confirmed at implementation time).
8. Note the `N` demonstration shortcut and that it does not affect normal play.

*(Per the brief, this task does not write `README.md`; it only lists its required
contents here so implementation knows the target.)*

---

## 13. Assumptions and Open Decisions (need confirmation)

- **A-1 (filenames):** The brief names sprites `Worm-1.png`, but the workspace
  contains `Worm-1.png.png` (double extension), and also extra frames
  `Worm-5..8`, `White Bird-5..8`, `Crow-5..8`. **Assumption:** code loads the
  on-disk names via a single constant table; frames `5..8` for the birds are
  available for the optional facing-flip polish but are **not required** (bird
  behavior only needs 4 frames). Please confirm the final filenames before coding.
- **A-2 (movement model):** Grid/turn-based movement was chosen over pixel physics
  for beginner-friendliness and guaranteed wall-blocking. Confirm acceptable.
- **A-3 (timed effects scope):** Health (Red) is instant and does **not** occupy the
  single timed-effect slot (only Green/Yellow compete for "one at a time").
  Confirm.
- **A-4 (ordinary apples):** Non-special apples placed to fill the level are Red
  (health) apples. Confirm, or change to "no-effect" collectibles if the intent is
  that only special apples affect gameplay.
- **A-5 (Crow pathfinding):** The Crow uses greedy nearest-step, not BFS pathfinding.
  It can get "stuck" on walls. Confirm this difficulty level is acceptable (keeps it
  simple) versus requiring shortest-path chasing (more complex).
- **A-6 (window sizing):** Window grows per level to fit the larger grids (17×13 at
  64 px = 1088 px wide). Confirm a fixed large window vs. dynamic sizing vs. smaller
  cell size for Level 3.
- **A-7 (star tier boundaries):** *(Resolved — now finalized.)* Section 8.2 defines
  explicit integer thresholds consistent with the Total/Required values in
  Section 6.2 (1★ = required, 2★ = ⌈75%⌉, 3★ = all). No gaps/overlaps. Confirm the
  exact integers only if you want different numbers; otherwise these stand.
- **A-8 (`Maze` vs `Level` vs `Grid` overlap):** Confirm whether to keep a distinct
  `Maze` class or fold its validation into `Grid`/`Level` to avoid redundancy.
- **A-9 (DECISIONS.md "item bar"):** The decision log mentions an "Item bar that
  lets the player use items whenever after picked up." The assignment brief instead
  makes apples **instant auto-applied** power-ups (5s). **Assumption:** follow the
  brief (auto-apply, no inventory/item bar). Confirm this supersedes the item-bar
  idea, or note it as future work.

---

*End of specifications. No implementation performed in this task; only `SPECS.md`
was created. `DECISIONS.md` was read but not modified.*
