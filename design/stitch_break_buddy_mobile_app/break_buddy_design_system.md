---
name: "Break Buddy Design System"
description: "A warm, cozy, playful light-mode mobile design system featuring red-panda orange, soft mint green, warm cream surfaces, and rounded typography."
---

## Overview

Break Buddy is a cozy, encouraging mobile break companion centered around a friendly red panda mascot who gets sleepy as you work and perks back up after real breaks. The interface is soft, warm, and playful yet uncluttered—built with generous cream white space, pillowy rounded cards, and gentle warm-tinted elevation so taking a break feels inviting rather than like another productivity chore.

## Colors

The palette pairs a warm cream canvas (`#FFF8F0`) with rich red-panda orange (`primary` and `primary-container`) for primary actions and mascot energy, and soft mint green (`secondary` and `secondary-container`) for restorative break states, progress accents, and calm affirmations.

- **Primary (Red-Panda Orange):** Used for main call-to-action buttons, active timer rings, and key mascot highlights.
- **Secondary (Soft Mint Green):** Used for break quests, energy/restoration bars, streak highlights, and positive completion states.
- **Surfaces (Warm Cream):** Pure white elevated cards (`surface-container-lowest`) rest gently on a warm cream canvas (`surface`) to create soft depth without harsh borders.

```yaml
colors:
  accent-orange: "#EA6944"
  accent-mint: "#7BD8B8"
  mint-soft: "#D8F5EA"
  peach-soft: "#FFEDE8"
  light:
    primary: "#A43716"
    on-primary: "#FFFFFF"
    primary-container: "#C54F2C"
    on-primary-container: "#FFFBFF"
    secondary: "#006B54"
    on-secondary: "#FFFFFF"
    secondary-container: "#94F2D1"
    on-secondary-container: "#007057"
    tertiary: "#006575"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#008093"
    on-tertiary-container: "#F8FDFF"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#FFF8F0"
    on-background: "#1D1B17"
    surface: "#FFF8F0"
    surface-dim: "#DFD9D2"
    surface-bright: "#FFF8F0"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F9F3EB"
    surface-container: "#F3EDE5"
    surface-container-high: "#EDE7DF"
    surface-container-highest: "#E7E2DA"
    on-surface: "#1D1B17"
    surface-variant: "#FCDBD3"
    on-surface-variant: "#58423C"
    outline: "#8B716A"
    outline-variant: "#DFC0B7"
    inverse-surface: "#32302B"
    inverse-on-surface: "#F6F0E8"
    inverse-primary: "#FFB5A0"
    shadow: "#3B0900"
    scrim: "#000000"
  dark:
    primary: "#FFB5A0"
    on-primary: "#601500"
    primary-container: "#EA6944"
    on-primary-container: "#3B0900"
    secondary: "#7BD8B8"
    on-secondary: "#00382A"
    secondary-container: "#00765C"
    on-secondary-container: "#9DFAD9"
    tertiary: "#6BD5EB"
    on-tertiary: "#00363F"
    tertiary-container: "#259EB3"
    on-tertiary-container: "#002026"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#15130F"
    on-background: "#E7E2DA"
    surface: "#15130F"
    surface-dim: "#15130F"
    surface-bright: "#3B3934"
    surface-container-lowest: "#100E0A"
    surface-container-low: "#1D1B17"
    surface-container: "#211F1B"
    surface-container-high: "#2C2A25"
    surface-container-highest: "#37352F"
    on-surface: "#E7E2DA"
    surface-variant: "#58423C"
    on-surface-variant: "#DFC0B7"
    outline: "#A78B83"
    outline-variant: "#58423C"
    inverse-surface: "#E7E2DA"
    inverse-on-surface: "#32302B"
    inverse-primary: "#A73918"
    shadow: "#000000"
    scrim: "#000000"
```

## Typography

**Nunito** brings soft, rounded terminals and friendly warmth to all headlines, timer readouts, and button labels. **Reddit Sans** pairs cleanly for readable body copy, quest descriptions, and settings explanations. **Spline Sans Mono** is available for monospace technical badges when needed, while numeric timers use `tabular-nums` so digits never jitter.

```yaml
typography:
  display-lg:
    fontFamily: "Nunito"
    fontSize: 48px
    fontWeight: 800
    lineHeight: 54px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Nunito"
    fontSize: 32px
    fontWeight: 800
    lineHeight: 38px
    letterSpacing: -0.25px
  headline-lg:
    fontFamily: "Nunito"
    fontSize: 28px
    fontWeight: 800
    lineHeight: 34px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Nunito"
    fontSize: 22px
    fontWeight: 700
    lineHeight: 28px
    letterSpacing: 0px
  title-md:
    fontFamily: "Nunito"
    fontSize: 18px
    fontWeight: 700
    lineHeight: 24px
    letterSpacing: 0px
  body-lg:
    fontFamily: "Reddit Sans"
    fontSize: 16px
    fontWeight: 500
    lineHeight: 24px
    letterSpacing: 0px
  body-md:
    fontFamily: "Reddit Sans"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0.1px
  label-lg:
    fontFamily: "Nunito"
    fontSize: 16px
    fontWeight: 700
    lineHeight: 20px
    letterSpacing: 0.1px
  label-sm:
    fontFamily: "Nunito"
    fontSize: 12px
    fontWeight: 700
    lineHeight: 16px
    letterSpacing: 0.2px
  mono-sm:
    fontFamily: "Spline Sans Mono"
    fontSize: 11px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.2px
```

## Layout & Spacing

Designed mobile-first for a `390px` viewport with generous breathing room (`20px`–`24px` outer page margins) and a single-column vertical flow. Cards use `16px`–`20px` internal padding and `16px` vertical gaps between sections. Bottom navigation sits anchored at the bottom with safe clearance above it.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 16px
  gutter-lg: 24px
  gutter-xl: 32px
  section: 40px
  page-margin: 20px
```

## Elevation & Depth

Hierarchy relies on soft tonal contrast and gentle, warm-tinted ambient shadows rather than sharp borders. Primary cards sit on `surface-container-lowest` (`#FFFFFF`) over the warm cream `surface` (`#FFF8F0`), paired with a subtle warm shadow (`0 8px 24px -6px rgba(59, 9, 0, 0.07)`). Inset elements such as energy bar tracks or segmented control wells use `surface-container-low` (`#F9F3EB`).

## Shapes

Every surface is soft and approachable. Cards use `xl` (`24px`) or `lg` (`20px`) corners; primary action buttons and chips use `full` (`9999px`) pill shapes; inner wells and toggles step down proportionally to `md` (`16px`) or `sm` (`10px`).

```yaml
rounded:
  sm: 10px
  DEFAULT: 16px
  md: 16px
  lg: 20px
  xl: 24px
  2xl: 28px
  full: 9999px
```

## Motion & Micro-interaction

Motion is gentle, cushioned, and unhurried—like a sleepy red panda stretching. Interactive button presses and toggle switches respond within `150ms` using `transform` and `opacity` only. Nothing flashes or pulses aggressively.

```yaml
motion:
  state-change:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0.8, 0.2, 1)
  surface-enter:
    duration: 280ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 180ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone of voice:** Warm, gentle, encouraging, and playful—never guilt-tripping or clinical. ("Break time!", "Your answers stay on your phone.")
- **Capitalisation:** Sentence case across headings, buttons, and labels.
- **Privacy & On-Device Clarity:** Reassure users unobtrusively with compact chips (`AI: on device`, `made on device`) and clear footer notes (`Your answers stay on your phone.`).
- **Numbers & Timers:** Always use `tabular-nums` for countdowns (`18:42 left`, `05:00`) and daily goals (`2h 35m of 4h today`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **Toggle** → `@components/toggle.html` — `toggle-standard`, `toggle-label`, `toggle-description`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`
