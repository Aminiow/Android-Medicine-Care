# Medicare — Design System ("Aurora Glass")

V1 delivered a faithful, functional port. V2 is a full visual re-architecture driven by the
two master design prompts: **premium glassmorphism**, **floating spatial surfaces**,
**original iconography**, **fully-designed dual themes**, and **restrained motion**. The
functional layer (data, domain, notifications) is unchanged — only the presentation was
elevated.

> Guiding rule from the briefs: *glassmorphism does not mean making everything transparent.*
> Blur, translucency, lighting and shadow are used selectively to preserve readability,
> contrast and performance.

---

## 1. Creative direction

Three concepts were explored and unified:

1. **Sophisticated Dark Glass** — graphite base, luminous translucent panels, delicate
   top-light borders.
2. **Elegant Light Glass** — porcelain gradient, frosted white surfaces, soft depth.
3. **Floating Spatial** — a floating pill navigation, ambient accent orbs for parallax-like
   depth, layered elevation.

The merged identity is **"Aurora Glass"**: calm healthcare-grade surfaces lit by a
teal→aqua→violet aurora. It is recognizable without the logo through three signature
elements — the **asymmetric card radius**, the **floating glass navigation pill**, and the
**gradient avatar disc**.

## 2. Color system

Tokens are declared once in `values/colors.xml` (light) and overridden in
`values-night/colors.xml` (dark). Every screen uses the same semantic tokens.

| Token | Light | Dark | Role |
|---|---|---|---|
| `teal_600 / 500` | `#0d9488 / #14b8a6` | `#14b8a6 / #2dd4bf` | Primary accent |
| `violet_deep / aqua` | `#6366f1 / #22d3ee` | `#818cf8 / #38e0f0` | Gradient luminance |
| `app_bg` | `#eef2f9` | `#0b1017` | Base |
| `surface` | `#ffffff` | `#161e2b` | Solid fill |
| `glass_card` | `#c7ffffff` | `#14ffffff` | Frosted panel |
| `glass_stroke` | `#330f172a` | `#24ffffff` | Delicate border |
| `on_surface` | `#0f1b2d` | `#e7eef8` | Text |
| `on_surface_muted` | `#5b6b82` | `#93a2b7` | Secondary text |
| `success / warning / danger / info` | teal-adjacent, amber, rose, sky | brighter tints | Semantic |

Backgrounds use a **linear aurora gradient** (`bg_app_gradient`) with **radial accent orbs**
(`bg_orb_a/b/c`) placed behind content for spatial depth.

## 3. Themes

Both themes are independently art-directed (light is not a faded dark). The status bar and
navigation bar are transparent so the gradient shows through; `windowLightStatusBar` flips
per theme. Card fills, strokes and text all swap through the same token names.

## 4. Typography

A sans-serif scale with tuned tracking and line-height:

- **Display** (`Text.Display`) — headings, `-0.02` tracking, bold.
- **Title** (`Text.Title`) — `sans-serif-medium`, `0.005`.
- **Body** (`Text.Body`) — `0.008`, `+2dp` line spacing.
- **Caption** (`Text.Caption`) — muted, `0.02`.
- **Overline** (`Text.Overline`) — `0.12`, caps, labels/eyebrows.

## 5. Shape language

Deliberately **not** uniform rounded rectangles:

- `radius_sm 12 / md 20 / lg 28 / xl 36`.
- **Asymmetric card**: `28 / 20 / 8 / 20` (TL/TR/BR/BL) — the signature silhouette.
- **Pill buttons** (`radius_xl`), **floating nav pill**, **sculpted FAB** corner set.
- Hairline `stroke_glass 1dp` borders on every glass surface.

## 6. Components (`values/themes.xml`)

| Style | Notes |
|---|---|
| `Card.Glass` / `Card.Section` | translucent fill + stroke + `ripple_glass` foreground |
| `Button.Medicare.Primary` | gradient pill, white text, elevation, full states via `bg_button_primary` |
| `Button.Medicare.Outlined` / `.Ghost` | glass-outlined and text variants |
| `Widget.Medicare.BottomNav` | transparent bar, `nav_item_color` selector, `Nav.ActiveIndicator` pill |
| `Widget.Medicare.TextInput(.Dropdown)` | filled glass box, `radius_sm`, accent focus |
| `Widget.Medicare.Toolbar` | transparent over gradient |
| `bg_status_pill` | dose-state chip tinted by `DoseAdapter` |

## 7. Iconography

An **original outlined family** drawn as Android VectorDrawables with a shared language:
24dp grid, **1.8–2.2 stroke**, round caps/joins, consistent optical weight. Redrawn:
`ic_nav_dashboard`, `ic_nav_pill`, `ic_nav_calendar`, `ic_nav_inventory`, `ic_nav_more`,
`ic_add`, `ic_check`, `ic_close`, `ic_chevron_left/right`. Icons tint via
`?attr/colorControlNormal` / selector so they adapt to both themes and active states.

## 8. Motion

Restrained and purposeful:

- **Activity transitions** (`Animation.Medicare.Activity`) — fade + subtle scale in/out.
- **Fragment switching** — cross-fade (`fragment_fade_enter/exit`).
- **Ripples** on glass surfaces; Material elevation on the floating nav and FAB.
- No bouncing or heavy effects; respects system animation settings.

## 9. Blur decision

Real `RenderEffect` blur is API 31+. To keep minSdk 26, performance and readability, V2
achieves the frosted look through **translucent layered surfaces over an ambient gradient +
orbs + delicate strokes + soft elevation** rather than a full-screen blur. This is the
recommended, accessible interpretation of the glassmorphism brief.

## 10. Accessibility

- Text/surface contrast maintained in both themes (muted text stays ≥ 4.5:1 on glass).
- Touch targets ≥ 48dp (`touch_min`), labelled nav, semantic dose colors paired with text
  labels (never color alone).
- RTL support retained (`supportsRtl`), asymmetric shapes mirror correctly.

## 11. Assets

- Design tokens & styles: `app/src/main/res/values*/{colors,themes,dimens}.xml`
- Surfaces & shapes: `app/src/main/res/drawable/bg_*.xml`
- Icon set: `app/src/main/res/drawable/ic_*.xml`
- Motion: `app/src/main/res/anim/*.xml`
- Launcher: adaptive icon (`mipmap-anydpi-v26`) with the medical-cross foreground.
