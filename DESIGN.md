# Ledgerly — Design System (`DESIGN.md`)

> **Source of Truth**: Extracted from Stitch project **`Ledgerly`** (`projects/10318415754215309692`) and **`Ledgerly — Design System`** (`assets/canvas_node_node_1550790861325585516`).
> **Platform**: Android (Jetpack Compose, Material 3), 390dp mobile-first viewport.

---

## 1. Overview

Ledgerly is a personal UPI expense tracker designed for Android users in India. The interface prioritizes calm clarity, financial trust, and effortless one-handed use. Built on modern Material 3 principles, it pairs generous breathing room and `16dp` rounded cards with a restrained color system where semantic hues—green for credits, red for debits, and amber for budget warnings—carry clear, unmistakable meaning. Both light and dark modes are first-class citizens, using soft tonal surface steps rather than harsh borders or pure black backgrounds.

---

## 2. Stitch Screens

All 10 screens in the `Ledgerly` Stitch project (`deviceType: MOBILE`, `width: 390`):

| # | Screen Name | Stitch Screen ID | Dimensions |
| --- | --- | --- | --- |
| 1 | **Home** | `node_10099802924157955983` | `390 × 959` |
| 2 | **Add Transaction** | `node_1223871242677709822` | `390 × 884` |
| 3 | **Transactions** | `node_11580045399318028260` | `390 × 884` |
| 4 | **Analytics** | `node_10999698036090138718` | `390 × 1173` |
| 5 | **Budgets** | `node_2059793866952642997` | `390 × 884` |
| 6 | **Onboarding — Step 1** | `node_17565129949856612303` | `390 × 884` |
| 7 | **Onboarding — Step 2** | `node_17375209196409096746` | `390 × 884` |
| 8 | **Onboarding — Step 3** | `node_16894148868835417544` | `390 × 884` |
| 9 | **Settings** | `node_5606563399804478742` | `390 × 1245` |
| 10 | **App Lock** | `node_16320851623820776490` | `390 × 884` |

---

## 3. Color Palette (Light & Dark)

Anchored by a deep teal primary (`#005C55` light / `#80D5CB` dark, with `#0F766E` as `primary-container`). Semantic roles are strictly reserved for financial meaning: `credit` (green) for incoming UPI transfers and refunds, `error` (red) for outgoing debits, and `warning` (amber) for budget threshold alerts.

### Brand & Accent Roles

| Token | Light | Dark | Usage |
| --- | --- | --- | --- |
| `primary` | `#005C55` | `#80D5CB` | Primary actions, active nav, key highlights |
| `on-primary` | `#FFFFFF` | `#003733` | Text/icons on `primary` |
| `primary-container` | `#0F766E` | `#0F766E` | FABs, prominent action containers |
| `on-primary-container` | `#A3FAEF` | `#A3FAEF` | Text/icons on `primary-container` |
| `secondary` | `#466460` | `#ACCDC8` | Supporting accents |
| `on-secondary` | `#FFFFFF` | `#173532` | Text/icons on `secondary` |
| `secondary-container` | `#C5E6E1` | `#304E4B` | Selected filter chips, category avatar backgrounds |
| `on-secondary-container` | `#4A6864` | `#9EBFBA` | Text/icons on `secondary-container` |
| `tertiary` | `#7F4025` | `#FFB598` | Warm earthy accent |
| `on-tertiary` | `#FFFFFF` | `#552007` | Text/icons on `tertiary` |
| `tertiary-container` | `#9C573A` | `#9C573A` | Tertiary container |
| `on-tertiary-container` | `#FFE5DB` | `#FFE5DB` | Text/icons on `tertiary-container` |

### Semantic Financial Roles

| Token | Light | Dark | Usage |
| --- | --- | --- | --- |
| `credit` | `#006D30` | `#79DB8D` | Incoming UPI credits, refunds (`+₹`) |
| `on-credit` | `#FFFFFF` | `#003916` | Text/icons on `credit` |
| `credit-container` | `#95F8A7` | `#005323` | Credit badge/summary container |
| `on-credit-container` | `#00210A` | `#95F8A7` | Text/icons on `credit-container` |
| `error` | `#BF0715` | `#FFB4AB` | Outgoing UPI debits (`−₹`), destructive/error states |
| `on-error` | `#FFFFFF` | `#690005` | Text/icons on `error` |
| `error-container` | `#FFDAD6` | `#93000B` | Error/over-budget container |
| `on-error-container` | `#93000B` | `#FFDAD6` | Text/icons on `error-container` |
| `warning` | `#904D00` | `#FFB77D` | Budget threshold alerts, action buttons |
| `on-warning` | `#FFFFFF` | `#4D2600` | Text/icons on `warning` |
| `warning-container` | `#FFDCC3` | `#6E3900` | Warning alert card background |
| `on-warning-container` | `#2F1500` | `#FFDCC3` | Text/icons on `warning-container` |

### Neutral & Surface Roles

| Token | Light | Dark | Usage |
| --- | --- | --- | --- |
| `background` | `#F7FAF8` | `#101414` | Screen background |
| `on-background` | `#181C1C` | `#E0E3E1` | Primary text on background |
| `surface` | `#F7FAF8` | `#101414` | Base surface |
| `surface-dim` | `#D7DBD9` | `#101414` | Dimmed surface |
| `surface-bright` | `#F7FAF8` | `#363A39` | Brightened surface |
| `surface-container-lowest` | `#FFFFFF` | `#0B0F0E` | Elevated cards & list containers (light) |
| `surface-container-low` | `#F1F4F3` | `#181C1C` | Interactive cards, icon buttons, unselected chips (light) |
| `surface-container` | `#EBEFED` | `#1C2020` | Elevated cards & list containers (dark), input chips (light) |
| `surface-container-high` | `#E5E9E7` | `#262B2A` | Interactive cards, icon buttons, chips (dark) |
| `surface-container-highest` | `#E0E3E1` | `#313635` | Disabled states, hover states |
| `on-surface` | `#181C1C` | `#E0E3E1` | Primary text/icons on surface |
| `surface-variant` | `#D9E5E2` | `#3E4947` | Variant surface |
| `on-surface-variant` | `#3E4947` | `#BDC9C6` | Secondary/muted text & icons |
| `outline` | `#6E7977` | `#889391` | Disabled text, strong outlines |
| `outline-variant` | `#BDC9C6` | `#3E4947` | Subtle dividers (40% opacity), chip borders |
| `inverse-surface` | `#2D3130` | `#E0E3E1` | Snackbars, tooltips |
| `inverse-on-surface` | `#EEF1F0` | `#2D3130` | Text on inverse surface |
| `inverse-primary` | `#80D5CB` | `#006A63` | Action text on inverse surface |
| `shadow` | `#000000` | `#000000` | Ambient elevation shadow |
| `scrim` | `#000000` | `#000000` | Modal/sheet backdrop scrim |

---

## 4. Typography Scale

**Inter** is used across all display, headline, title, body, and label roles with `tabular-nums` (`fontFeatureSettings = "tnum"`) for numeric alignment. **Roboto Mono** is reserved for UPI IDs, reference numbers, and masked bank account digits.

| Token | Font Family | Size | Weight | Line Height | Letter Spacing |
| --- | --- | --- | --- | --- | --- |
| `display-lg` | Inter | `36sp` (`36px`) | `700` (Bold) | `42sp` (`42px`) | `-0.5sp` |
| `display-lg-mobile` | Inter | `30sp` (`30px`) | `700` (Bold) | `36sp` (`36px`) | `-0.5sp` |
| `headline-md` | Inter | `22sp` (`22px`) | `600` (SemiBold) | `28sp` (`28px`) | `-0.25sp` |
| `title-lg` | Inter | `18sp` (`18px`) | `600` (SemiBold) | `24sp` (`24px`) | `-0.1sp` |
| `title-md` | Inter | `16sp` (`16px`) | `600` (SemiBold) | `22sp` (`22px`) | `0sp` |
| `body-lg` | Inter | `16sp` (`16px`) | `400` (Regular) | `24sp` (`24px`) | `0sp` |
| `body-md` | Inter | `14sp` (`14px`) | `400` (Regular) | `20sp` (`20px`) | `0.1sp` |
| `label-lg` | Inter | `14sp` (`14px`) | `600` (SemiBold) | `20sp` (`20px`) | `0.1sp` |
| `label-md` | Inter | `12sp` (`12px`) | `500` (Medium) | `16sp` (`16px`) | `0.25sp` |
| `label-sm` | Inter | `11sp` (`11px`) | `500` (Medium) | `14sp` (`14px`) | `0.3sp` |
| `mono-sm` | Roboto Mono | `12sp` (`12px`) | `400` (Regular) | `16sp` (`16px`) | `0sp` |

---

## 5. Layout, Spacing & Shapes

### Spacing Tokens

Designed for a `390dp` mobile-first viewport with single-column vertical flow and minimum `48dp` touch targets. Bottom content must clear the fixed 4-tab bottom navigation bar and floating action button.

| Token | Value | Usage |
| --- | --- | --- |
| `gutter-xs` | `4dp` (`4px`) | Tight inline/vertical gaps (e.g., chip icon-to-label, title-to-subtitle) |
| `gutter-sm` | `8dp` (`8px`) | Standard element gaps (chip groups, card internal spacing) |
| `gutter-md` | `16dp` (`16px`) | List row spacing, standard horizontal padding |
| `gutter-lg` | `24dp` (`24px`) | Button horizontal padding, section spacing |
| `gutter-xl` | `32dp` (`32px`) | Large vertical breaks |
| `card-padding` | `16dp` (`16px`) | Internal padding of cards and list items |
| `section` | `24dp` (`24px`) | Vertical rhythm between major sections |
| `page-margin` | `16dp` (`16px`) | Horizontal screen margins |

### Corner Radius Tokens

| Token | Value | Usage |
| --- | --- | --- |
| `sm` | `8dp` (`8px`) | Filter chips, input chips |
| `DEFAULT` | `12dp` (`12px`) | Default medium-small containers |
| `md` | `16dp` (`16px`) | Cards, primary containers |
| `lg` | `16dp` (`16px`) | Cards, list containers, squircle FAB |
| `xl` | `24dp` (`24px`) | Bottom sheets, large modal containers |
| `full` | `9999dp` (Pill / Circle) | Primary buttons, icon buttons, avatars, action pills |

### Elevation & Motion

- **Elevation**: Tonal surface stepping (`surface` → `surface-container-low` → `surface-container-lowest` in light mode; `surface` → `surface-container` → `surface-container-high` in dark mode). Light mode pairs tonal contrast with soft ambient shadows (`shadow-sm` / `shadow-md`). Avoid heavy borders; use `outline-variant` at `40%` opacity for list dividers.
- **Motion**:
  - `state-change`: `150ms`, `cubic-bezier(0.2, 0, 0, 1)` (tap feedback, chip selection, theme toggles)
  - `surface-enter`: `250ms`, `cubic-bezier(0.05, 0.7, 0.1, 1)` (bottom sheets, new transaction cards)
  - `surface-exit`: `150ms`, `cubic-bezier(0.3, 0, 1, 1)`

---

## 6. Component Styles

### Buttons
- **Primary (`button-primary`)**: Pill (`full`), `minHeight = 48dp`, padding `24dp × 8dp`, `primary` background, `on-primary` text (`label-lg`), `shadow-sm`. Disabled state uses `surface-container-highest` background, `outline` text, `60%` opacity.
- **Icon (`button-icon`)**: Circle (`full`), `48dp × 48dp`, `surface-container-low` (light) / `surface-container-high` (dark) background, `on-surface` icon (`22dp`).
- **With Icon / Extended FAB (`button-with-icon`)**: Squircle (`16dp`), `minHeight = 56dp`, padding `16dp × 16dp`, `8dp` icon-label gap, `primary-container` background, `on-primary-container` content (`22dp` icon + `label-lg`), `shadow-md`.

### Cards
- **Elevated (`card-elevated`)**: `16dp` radius, `16dp` padding, `8dp` internal gap, `surface-container-lowest` (light) / `surface-container` (dark), `shadow-sm`. Header pairs `title-md` (`on-surface`) with `label-md` (`on-surface-variant`); hero metric uses `display-lg-mobile` with `tabular-nums`.
- **Action (`card-action`)**: `16dp` radius, `16dp` padding, `8dp` gap, `warning-container` background, `on-warning-container` text, `shadow-sm`. Leading `20dp` icon in `warning`, `title-md` heading, `body-md` message, trailing pill button (`warning` background, `on-warning` `label-md` text).
- **Interactive (`card-interactive`)**: `16dp` radius, `16dp` padding, `16dp` gap, `surface-container-low` (light) / `surface-container-high` (dark). Left column: `title-md` (`on-surface`) + `mono-sm` (`on-surface-variant`); right: `20dp` `chevron_right` icon (`on-surface-variant`).

### Chips
- **Action / Filter (`chip-action`)**: `8dp` radius, `minHeight = 36dp`, padding `16dp × 4dp`. Unselected: `surface-container-low` (light) / `surface-container-high` (dark), `1dp` `outline-variant` border, `on-surface-variant` `label-md`. Selected (`chip-action-selected`): `secondary-container` background, `on-secondary-container` `16dp` `check` icon + `label-md`, no border.
- **Input (`chip-input`)**: `8dp` radius, `minHeight = 36dp`, padding `16dp` start / `8dp` end / `4dp` vertical, `4dp` gap, `surface-container` (light) / `surface-container-high` (dark), `on-surface` `label-md` + `20dp` circular remove button (`14dp` `close` icon).
- **With Icon (`chip-with-icon`)**: `8dp` radius, `minHeight = 36dp`, padding `16dp × 4dp`, `4dp` gap, `surface-container-low` (light) / `surface-container-high` (dark), `1dp` `outline-variant` border, `16dp` icon in `primary` + `on-surface` `label-md`.

### Lists
- **Container**: `16dp` radius, `surface-container-lowest` (light) / `surface-container` (dark), horizontal dividers using `outline-variant` at `40%` opacity.
- **Single Line (`list-single`)**: `minHeight = 48dp`, padding `16dp × 16dp`, `body-md`.
- **Two Line / Transaction Row (`list-two-line`)**: `minHeight = 64dp`, padding `16dp × 16dp`, `16dp` gap, `shadow-sm`. Leading `40dp` circular avatar (`secondary-container` bg, `on-secondary-container` `20dp` icon), middle `title-md` merchant (`on-surface`, truncated) + `label-md` metadata (`on-surface-variant`), trailing `title-md` `tabular-nums` amount (`error` for `−₹`, `credit` for `+₹`).
- **With Leading Icon (`list-leading-icon`)**: `minHeight = 52dp`, padding `16dp × 16dp`, `16dp` gap, `20dp` icon in `primary` + `body-md`.
- **With Trailing Action (`list-trailing-action`)**: `minHeight = 52dp`, padding `16dp × 16dp`, `16dp` gap, `body-md` + `36dp` circular button (`primary-container` bg, `on-primary-container` `18dp` icon).
- **Interactive (`list-interactive`)**: `minHeight = 48dp`, padding `16dp × 16dp`, `primary` `label-lg` + `18dp` `chevron_right`.

---

## 7. Voice & Content Strategy

- **Tone**: Calm, transparent, and matter-of-fact. Avoid financial jargon or hype.
- **Currency & Numbers**: Always format amounts with `₹` and Indian numbering system grouping (e.g., `₹1,23,456`, `₹42,850`) using `tabular-nums`. Prefix debits with `−₹` and credits with `+₹` alongside semantic color and directional icons.
- **Capitalisation**: Sentence case for all headings, labels, chips, and buttons (e.g., *"Add expense"*, *"Recent transactions"*, *"Monthly budget"*).
- **Action Labels**: Clear verb-noun phrases (`Add expense`, `Review SMS`, `View all`).
