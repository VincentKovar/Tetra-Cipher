# TETRA // CIPHER

**A Classical Cryptography Workbench & Puzzle Game** designed for mystery and literature enthusiasts as well as younger puzzle solvers (ages 9–14).

Navigate an interactive 3D tetrahedron (`d4`) hub across four historical eras, zoom into each triangular face to explore twelve classical ciphers, switch between **Explorer** (guided visual traces) and **Cryptanalyst** (frequency histograms, Index of Coincidence, and scratchpads) modes, and crack twelve curated sample mysteries.

Play it on your computer here: https://vincentkovar.github.io/Tetra-Cipher/app/src/main/assets/tetra_cipher.html 

Or, for Chrome on Android, click the three-dot menu, then "Add to Home screen." 
On iPhone, it's the Share button in Safari, then "Add to Home Screen."

---

## Screenshots

| 3D Tetrahedron Hub & Search | Face Zoom Sub-Zones | Cipher Workspace |
| :---: | :---: | :---: |
| <img src="public/assets/aistudio/screenshot_1_86e594a9.png" alt="TETRA // CIPHER 3D Tetrahedron Hub with cipher search bar" width="260" /> | <img src="public/assets/aistudio/screenshot_3_ac884557.png" alt="Face II zoomed sub-zones showing Pigpen, Baconian, and Polybius Square" width="260" /> | <img src="public/assets/aistudio/screenshot_2_11b45f61.png" alt="Beaufort and Porta cipher workspace in emerald courts theme" width="260" /> |

---

## Key Features

- **Interactive 3D Tetrahedron (`d4`) Hub:** Built with Three.js (with a resilient 2D Canvas 3D fallback). Drag freely to inspect all four faces, tap any face to smoothly zoom in and reveal its three ciphers, or use the top search bar and quick-jump pills.
- **Persistent Return & Hotkeys:** Every workspace pins a rotating `48×48` 3D mini-tetrahedron at the top-left to return to the hub. Supports `1–4`, `1–3`, and `Esc` keyboard shortcuts as well as Android hardware/gesture back navigation.
- **Era-Appropriate Transitions & Themes:** Each face transitions with a 700ms thematic animation (brass iris, unfolding vellum, ruled emerald ledger, or split-flap mechanical tiles) and adapts its palette and typography (`Cinzel`, `Playfair Display`, `Courier Prime`, `Space Mono`, `DM Sans`).
- **Explorer & Cryptanalyst Modes:**
  - **Explorer:** Step-by-step live transformation clues and highlighted dials, grids, and matrix intersections.
  - **Cryptanalyst:** Live English-vs-input letter frequency histograms, Index of Coincidence (IoC), Chi-squared scoring, and a per-cipher persistent scratchpad.
- **Sample Mysteries & Local Persistence:** Twelve built-in literary and historical puzzles with hints, automatic solution verification, and `localStorage` progress tracking.

---

## The 12 Ciphers

### I. Imperial & Shifts
1. **Caesar Shift (incl. ROT13)** — Concentric dual-wheel cipher dial, `0–25` shift slider, and expandable 25-shift brute-force drawer ranked by English frequency match.
2. **Atbash** — Interactive reciprocal mirror-alphabet bridge (`A ↔ Z`) with one-click flip.
3. **Affine** — Coprime multiplier `a` (`1, 3, 5, 7, 9, 11, 15, 17, 19, 21, 23, 25`) and shift `b` steppers with live modular inverse display.

### II. Symbols & Shadows
4. **Pigpen (Masonic)** — Clickable 26-key visual symbol keypad of grid and X-cross chambers plus live symbol stream output.
5. **Baconian** — Two-button `A` / `B` tactile pad, 24-letter classic vs. 26-letter modern toggle, and a **Formatting Detector** to extract hidden mixed-case steganography.
6. **Polybius Square** — Keyword-sortable `5×5` grid with `I/J` toggle and selectable `1–5` or `A–E` coordinate headers.

### III. Courts & Keywords
7. **Vigenère** — Keyword bar, interactive `26×26` Tabula Recta highlighting row/column intersections, and IoC key-length estimator.
8. **Beaufort / Porta** — Reciprocal subtraction and Della Porta paired-alphabet matrix modes.
9. **Playfair** — Keyword-generated `5×5` matrix, automatic **Digram Splitter** highlighting `X` padding, and `Row` / `Col` / `Rect` rule badges.

### IV. Patterns & Grids
10. **Simple Substitution (Aristocrat)** — Click-to-assign letter tile board, frequency comparison bars, and a dictionary-backed **Word-Pattern Helper**.
11. **Homophonic Substitution** — Multi-token parser (`2-digit` codes), editable multi-slot letter mappings, and token frequency badges.
12. **Rail Fence & Columnar Transposition** — Live zigzag rail diagram (`2–10` rails with offset) and ranked keyword columnar transposition matrix.

---

## Architecture & Running Locally

- **Single-File Web Workbench:** [`app/src/main/assets/tetra_cipher.html`](app/src/main/assets/tetra_cipher.html) is completely self-contained (HTML/CSS/JS with zero backend dependencies) and can also be opened directly in any modern desktop or mobile browser.
- **Android Wrapper:** [`MainActivity.kt`](app/src/main/java/com/example/MainActivity.kt) hosts the workbench inside a hardware-accelerated, edge-to-edge Jetpack Compose `WebView` with `domStorageEnabled` for `localStorage` persistence and `BackHandler` navigation.
- **Build APK:** Open in Android Studio or run `gradle assembleDebug` (or build via AI Studio).
