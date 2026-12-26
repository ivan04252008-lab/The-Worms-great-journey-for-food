# AGENTS.md — Coding Instructions for the Worm Maze Game

This file defines the rules and expectations for any AI agent or developer working
on this Java game project. Read this document **before** making any changes.

**Project:** *The Worm's Great Journey for Food*
**Author:** Ivan Yang
**Course:** CS180 (introductory Java)
**Target environment:** Ed, run with `java Main.java`

---

## 1. Follow the Project Documentation

- **`SPECS.md`** is the primary source of truth for the game's requirements and
  mechanics. Every feature, rule, threshold, and behavior is defined there.
- **`DECISIONS.md`** is the author's recorded design decision log. It must remain
  **completely untouched** — never edit, overwrite, rename, or delete it.
- If an implementation detail is unclear, consult `SPECS.md` and `DECISIONS.md`
  before making assumptions.
- Do **not** introduce features that contradict the specifications or recorded
  decisions.
- If a requirement is genuinely ambiguous, **ask the author** before making a
  significant design decision.

---

## 2. Java and Environment Requirements

- Use plain Java (JDK 17+ compatible with the Ed environment). No language features
  beyond what introductory students would reasonably use.
- The game must run using `java Main.java` from the top-level workspace directory
  (Java single-file source launcher).
- **Do not use Maven or Gradle.** No build tools.
- Keep **all `.java` files in the top-level workspace directory** with no `package`
  declarations.
- Load images using filenames alone, such as `"Worm-1.png.png"` (note: actual files
  on disk use double extension — see `SPECS.md` Section 5, Assumption A-1). Never
  use absolute file paths or paths specific to any particular machine.
- Use the provided JUnit standalone jar (`junit-platform-console-standalone-1.14.3.jar`)
  for testing.
- Compile and test the project regularly.

**Test command:**
```
java -jar junit-platform-console-standalone-1.14.3.jar --class-path . --scan-class-path
```

---

## 3. Coding Style

- Write **beginner-friendly** Java code appropriate for an introductory college
  programming course (CS180).
- Prefer straightforward solutions over unnecessarily complicated abstractions.
- Use meaningful variable, method, and class names.
- Follow standard Java naming conventions (`camelCase` for variables/methods,
  `PascalCase` for classes, `UPPER_SNAKE_CASE` for constants).
- Keep methods focused on one responsibility.
- Avoid unnecessarily long methods — break up logic when a method exceeds ~30 lines.
- Add comments explaining important logic, especially where the reasoning may not
  be obvious to a beginner.
- Do **not** add excessive comments that simply repeat what the code already says.
- Avoid unnecessary external libraries and dependencies beyond the JDK and JUnit.
- Add Javadoc on every class and public method (with `@author` and `@version` tags
  matching the existing starter file style).
- Do not introduce advanced design patterns unless they provide a clear, concrete
  benefit.

---

## 4. Object-Oriented Design

- Use classes to separate responsibilities.
- Keep player movement, enemy behavior, collisions, apple collection, power-up
  logic, and level progression organized into their own classes as outlined in
  `SPECS.md` Section 9.
- **Do not** place the entire game inside `Main.java` or `GamePanel.java`.
- Use inheritance or interfaces when they simplify shared behavior (e.g., `Enemy`
  base class with `WhiteBird` and `Crow` subclasses), not just for the sake of
  using them.
- Avoid unnecessary classes that make the project harder to understand.
- Make fields `private` where appropriate and expose functionality through
  methods.
- Keep the implementation easy to explain during a code walkthrough.

**Suggested class architecture (from SPECS.md Section 9):**

| Class | GUI? | Responsibility |
|-------|------|----------------|
| `Main` | yes | Entry point; creates `JFrame` and `GamePanel` |
| `GamePanel` | yes | `JPanel` subclass: owns `javax.swing.Timer`, forwards input, calls `Game.update(dt)`, renders via `Graphics2D` |
| `Grid` | no | Cell grid + coordinate conversions + terrain codes |
| `Game` | no | Top-level state machine, current level, lives, stars, reset |
| `Level` | no | One level's data: maze, spawn, apples, enemies, exit/door |
| `Player` | no | Worm position, facing, cooldown, animation, lives, invulnerability |
| `Enemy` | no | Abstract base: cell, cooldown, animation, `step()` |
| `WhiteBird` | no | Random-walk behavior |
| `Crow` | no | Greedy chase behavior |
| `Apple` | no | Position + type + collected flag |
| `PowerUpManager` | no | Timed effects, activation, expiration, replacement |
| `Sprite` / `PixelSprite` | yes | Image loading + draw |

---

## 5. Separation of Game Logic and GUI

**This is especially important.**

- Keep core game logic **completely independent** of Swing and graphical rendering.
- Classes responsible for movement, collisions, lives, scoring, power-ups, and
  level progression must be **testable without opening a window**.
- Use `GamePanel` (or another appropriate GUI class) exclusively for rendering and
  user input forwarding.
- Do **not** put gameplay rules directly inside painting methods.
- Do **not** modify game state inside `paintComponent`.
- Separate **updating** the game state from **drawing** it.
- All time-dependent behavior must be driven by an explicit **delta-time** or an
  **injectable clock** parameter (e.g., `Game.update(long deltaMs)`), never by
  `System.currentTimeMillis()` called internally or by `Thread.sleep`.
- Rendering only *reads* state; input handling converts key presses into calls to
  logic methods (e.g., `game.handleKey(...)`).
- Use Java Swing and `Graphics2D` for rendering.
- No `javax.swing` or `java.awt` types (other than a plain color constant or enum)
  should leak into `Game`, `Level`, `Player`, `Enemy`, `WhiteBird`, `Crow`,
  `Apple`, or `PowerUpManager`.

---

## 6. Game Loop and Animation

- Use a consistent game update mechanism via `javax.swing.Timer` in `GamePanel`.
  The timer should call `Game.update(deltaMs)` then `repaint()`.
- Keep enemy movement independent of player input (enemies move on their own
  cooldown ticks).
- Animate the player and enemies using their existing PNG frames:
  - **Worm (player):** Frames 1–4 = left-facing, frames 5–8 = right-facing.
    Up/Down reuses the most recent horizontal facing.
  - **White Bird:** Frames 1–4 cycle while moving; show frame 1 when idle.
  - **Crow:** Frames 1–4 cycle while moving; show frame 1 when idle.
- Do **not** replace existing sprite animations with placeholder rectangles or
  circles.
- Respect the animation frame ordering and directional rules in `SPECS.md`
  Section 5.
- Ensure that collision detection and movement respect maze walls.
- Avoid allowing enemies or the player to move through solid objects.

---

## 7. Power-Up Implementation

Follow the **Temporary Apple Power-Ups** rules in `SPECS.md` Section 7:

- Three effect types: **Red** (health, instant), **Green** (player speed),
  **Yellow** (enemy slowdown).
- Only **one timed effect** (Green or Yellow) can be active at a time.
- Red is instantaneous and does not occupy the timed-effect slot.
- Power-ups (Green/Yellow) must expire after exactly **5000 ms**.
- Collecting a new timed apple **replaces** the currently active effect and
  restarts the 5-second timer.
- Keep power-up timing independent of the GUI so it can be tested.
- Use an **elapsed-time approach** (`advanceTime(long deltaMs)`) rather than
  making tests wait in real time.
- The power-up system lives in a GUI-free `PowerUpManager` class.

---

## 8. JUnit Testing

- Write meaningful JUnit tests for game logic in `*Test.java` files in the
  top-level folder.
- Do **not** test only getters, setters, or constants.
- Test actual behavior, including:
  - Player movement in open directions
  - Player blocked by walls and boundaries
  - Apple collection and progress counting
  - Exit locked/unlocked states
  - Enemy collision reducing lives
  - Game over on zero lives
  - Level progression
  - Power-up activation, expiration, and replacement
  - Star thresholds
- Maintain **at least ten (10) meaningful tests**.
- **At least three (3) tests must cover the Temporary Apple Power-Ups twist**
  (activation, expiration after 5 seconds, replacement of active effect).
- Run the provided JUnit test command after significant changes.
- Do **not** remove or weaken existing tests just to make the test suite pass.

**Test command:**
```
java -jar junit-platform-console-standalone-1.14.3.jar --class-path . --scan-class-path
```

---

## 9. Working Process

Follow this workflow when implementing features:

1. Read the relevant sections of `SPECS.md` and `DECISIONS.md`.
2. Identify the specific feature being implemented.
3. Explain the intended approach before making substantial changes.
4. Implement **one manageable feature at a time**.
5. Compile the project (`java Main.java` or check for syntax errors).
6. Run relevant JUnit tests.
7. Fix any errors before moving on.
8. Explain which files were changed and what was implemented.

**Additional process rules:**
- Do **not** rewrite the entire project when a smaller modification is sufficient.
- Do **not** make unrelated changes to working code.
- If a requested change conflicts with existing project documentation, **stop and
  ask the author** instead of silently changing the design.

---

## 10. File Protection

The following rules are **mandatory**:

| File | Rule |
|------|------|
| `DECISIONS.md` | **READ-ONLY.** Never edit, overwrite, rename, delete, or regenerate. |
| `SPECS.md` | Do not modify during implementation work. |
| `AGENTS.md` | This file. Only modify if explicitly requested by the author. |

- Do not automatically update any documentation files unless the author explicitly
  requests it.
- Only modify files relevant to the task requested.

---

## 11. Final Expectations

The goal is to build a working, understandable, beginner-friendly Java game that
satisfies the CS180 assignment requirements.

**Prioritize (in order):**
1. Correct gameplay per `SPECS.md`
2. Reliable collision detection (walls, boundaries, enemies)
3. Working sprite animations (use existing PNG frames)
4. Understandable object-oriented code
5. Testable game logic (GUI-free core)
6. Compatibility with Ed (`java Main.java`, no build tools)
7. Easy-to-follow implementation

**Key game parameters (from SPECS.md — verify against source of truth):**
- 3 levels (13×9, 15×11, 17×13 grids)
- Player base cooldown: 220 ms | Green speed: 140 ms
- White Bird cooldown: 420 ms | Crow cooldown: 320 ms
- Yellow slowdown multiplier: ×1.5 on enemy cooldowns
- Power-up duration: 5000 ms
- Invulnerability window: 1500 ms
- Starting lives: 3 (max 3)
- Cell size: 64 pixels
- Game timer interval: 64 ms (existing `GamePanel` default)

---

*End of AGENTS.md*
