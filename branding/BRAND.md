# Medicare — Brand Identity & Logo System

**Version:** 3.0 · **Mark name:** *Vitalis* · **Status:** Original work, all rights reserved to the Medicare project.
All artwork here is created from scratch for this application. No third-party or stock artwork is used, and every asset is derived from the SVG sources in `branding/src/`.

---

## 1. Design concept

Medicare is a personal and family medicine manager. The identity had to feel like a real software product — trustworthy, calm, modern — without falling back on the two clichés that dominate pharmacy UI: the medical cross and the heart-in-a-box.

**The idea — *Vitalis*, the care capsule with a pulse.**
The mark is a **capsule (pill)** split at its waist into two halves. Running through the seam where the halves meet is a single **heartbeat pulse**. Three meanings fuse into one simple, memorable shape:

- **The capsule** → medicine, treatment, the object the whole app revolves around. Its rounded, closed silhouette also reads as a protective shell — *safety and reliability*.
- **The two halves** → the personal *and* the shared, the patient and the caregiver, the dose taken and the dose remaining. Two tones, one whole.
- **The pulse seam** → life, monitoring, and the daily rhythm of adherence. It literally holds the two halves together — care is what keeps the regimen whole.

The result is a geometric, balanced emblem that is legible at 16px and distinctive at poster scale, and that does not rely on a cross or a heart glyph.

### Construction
Built on a 512 unit grid. The capsule is a 200×340 stadium centred at (256, 256); the waist seam sits on the horizontal centre line; the pulse is a symmetric waveform balanced ±32 units about that line so it always reads centred. Everything is expressed as plain paths (two half-shapes + one stroked polyline) so the same geometry powers the SVG exports **and** the Android `VectorDrawable`s without clipping or masks.

---

## 2. Colour palette

The palette is deliberately restrained: one brand hue (teal) in three values, one warm accent (coral) used sparingly for the pulse, and a cool neutral set. No unnecessary gradients; gradients are only used on the app-icon and the two-tone capsule for depth.

### Core brand
| Token | Hex | Role |
|---|---|---|
| **Care Teal** (primary) | `#0E9F8F` | Primary brand colour, buttons, links, active states |
| **Vital Teal** (bright) | `#12A79A` | Gradient start, highlights, top capsule half |
| **Deep Tide** (secondary) | `#0A5750` | Depth, bottom capsule half, dark accents |
| **Pulse Coral** (accent) | `#FF6B5B` | The heartbeat mark + rare emphasis. Never a primary fill. |

### Neutrals
| Token | Hex | Role |
|---|---|---|
| Ink | `#0F1B1E` | Primary text, monochrome mark |
| Slate | `#55666B` | Secondary text |
| Mist | `#E4EEEC` | Dividers, subtle fills |
| Cloud | `#F6FAF9` | Light app background |
| White | `#FFFFFF` | Surfaces, reversed text |

### Dark surfaces
| Token | Hex | Role |
|---|---|---|
| Base | `#0A1416` | Dark background |
| Surface | `#12222A` | Dark cards |
| Teal (on dark) | `#16B8A8` / `#2BD3C2` | Brightened brand tints for dark backgrounds |
| Coral (on dark) | `#FF8676` | Lifted pulse accent for dark backgrounds |

### Contrast
- **Ink `#0F1B1E` on Cloud `#F6FAF9`** ≈ 16:1 — body text, AA/AAA.
- **Care Teal `#0E9F8F` on White** ≈ 3.0:1 — use for large text, icons, and UI fills, not small body copy. Body copy uses Ink.
- **White on Care Teal** ≈ 3.0:1 — icons/large labels on teal.
- On dark surfaces the brightened teal (`#2BD3C2`) and lifted coral (`#FF8676`) restore contrast so the mark never sinks into the background.

---

## 3. Typography

- **Wordmark & UI:** a humanist/geometric sans. The exported wordmark is set in **Segoe UI / Arial (weight 600)**, with tight tracking on "Medicare" and wide tracking on the tagline. Inside the app the wordmark is rendered as live text using the app's UI typeface, so it stays crisp and localised rather than being a baked bitmap.
- **Wordmark style:** `Medicare` — capital M, lowercase, weight 600, tracking −2%. Tagline `MEDICINE, ON YOUR TERMS` in all-caps, weight 500, +7% tracking, brand teal.
- **Hierarchy in-app:** Display / Title / Body / Caption / Overline scale (see `branding/DESIGN_SYSTEM.md`).

---

## 4. Logo variations

| Variation | File | Use |
|---|---|---|
| **Primary lockup** (symbol + wordmark + tagline) | `logo/primary.svg`, `png/primary-light.png` | Marketing, About, first-run |
| **Primary lockup — dark** | `logo/primary-dark.svg`, `png/primary-dark.png` | On dark surfaces |
| **Standalone symbol** | `logo/symbol.svg`, `png/symbol-*.png` | Generic brand mark |
| **Symbol — dark surface** | `logo/symbol-dark.svg` | On dark backgrounds |
| **App icon** | `logo/app-icon.svg`, `png/app-icon-*.png` | Store / showcase (squircle) |
| **App icon — full bleed** | `logo/app-icon-square.svg` | Legacy launcher source |
| **Monochrome** | `logo/monochrome.svg`, `png/monochrome-*.png` | One-colour printing, stamps, favicons |
| **Small-size** | `logo/symbol-small.svg`, `png/small-*.png` | ≤ 32px, favicons, list bullets |

All variations share the same geometry and proportions; only colour treatment changes.

---

## 5. Android integration

- **Adaptive launcher icon:** `mipmap-anydpi-v26/ic_launcher.xml` (+ `_round`) layer a **Care-Teal gradient background** (`drawable/ic_launcher_background.xml`) with the **white mark foreground** (`drawable/ic_launcher_foreground.xml`), scaled to 82% so it stays inside the safe zone on every launcher mask. A **monochrome** layer (`drawable/ic_launcher_monochrome.xml`) powers Android 13+ themed icons.
- **Legacy densities:** full-bleed PNGs generated at `mipmap-mdpi…xxxhdpi` for `ic_launcher` and circular-masked `ic_launcher_round`.
- **In-app:** `drawable/ic_brand_mark.xml` (white, for the teal hero on splash) and `drawable/ic_brand_mark_color.xml` (full colour, for light surfaces) — used on splash, login, owner-setup, the About card, and the medicines empty state. The full lockup is deliberately *not* repeated on every screen.

---

## 6. Usage rules

**Do:** keep clear space ≥ the height of the pulse seam on all sides; use the dark variant on dark surfaces; use monochrome/small when colour or size is constrained.
**Don't:** recolour the mark arbitrarily, add drop shadows/outlines, rotate it, stretch it, place coral text on teal, or substitute a medical cross.

---

## 7. Asset manifest

```
branding/
  src/      symbol.svg  symbol-dark.svg  symbol-small.svg  monochrome.svg
            primary.svg  primary-dark.svg  app-icon.svg  app-icon-square.svg   (editable masters)
  logo/     copy of all SVG masters
  png/      symbol-{1024,512,256,128,48}, symbol-dark-{512,256},
            monochrome-{512,256}, small-{128,64,32},
            app-icon-{1024,512}, primary-light.png, primary-dark.png
  DESIGN_SYSTEM.md   (V2 visual language carried forward)
  BRAND.md           (this document)
```
