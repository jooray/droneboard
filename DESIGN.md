---
name: Droneboard website
description: An ECM-sleeve landing page — one fog photograph, vast quiet space, the keyboard as the only sharp object.
colors:
  slate: "#2e3a44"
  slate-deep: "#20282f"
  fog: "#c9d1d3"
  mist: "#9aa8b1"
  ink: "#f2f2ee"
  red: "#b23a2e"
  red-lit: "#d0584b"
  rule: "rgba(201, 209, 211, 0.16)"
typography:
  display:
    fontFamily: "PT Sans, Helvetica Neue, Arial, sans-serif"
    fontSize: "max(26px, 3.22vmin)"
    fontWeight: 400
    lineHeight: 1.15
    letterSpacing: "0.005em"
  headline:
    fontFamily: "PT Sans, Helvetica Neue, Arial, sans-serif"
    fontSize: "clamp(1.6rem, 2.6vw, 2.3rem)"
    fontWeight: 400
    lineHeight: 1.15
    letterSpacing: "0.01em"
  title:
    fontFamily: "PT Sans, Helvetica Neue, Arial, sans-serif"
    fontSize: "1.15rem"
    fontWeight: 400
    lineHeight: 1.3
  body:
    fontFamily: "PT Sans, Helvetica Neue, Arial, sans-serif"
    fontSize: "1.0625rem"
    fontWeight: 400
    lineHeight: 1.6
  label:
    fontFamily: "PT Sans, Helvetica Neue, Arial, sans-serif"
    fontSize: "0.95rem"
    fontWeight: 400
    letterSpacing: "0.08em"
  wordmark:
    fontFamily: "PT Sans, Helvetica Neue, Arial, sans-serif"
    fontSize: "max(17px, 2.15vmin)"
    fontWeight: 400
    letterSpacing: "0.3em"
rounded:
  hairline: "2px"
  media: "0.6rem"
  device: "1.1rem"
  keyboard: "1.6vmin"
spacing:
  row: "0.85rem"
  track: "1.25rem"
  section: "clamp(4.5rem, 10vw, 8rem)"
  gutter: "clamp(1.25rem, 5vw, 3rem)"
components:
  link-install-primary:
    textColor: "{colors.ink}"
    typography: "{typography.title}"
  link-install-alt:
    textColor: "{colors.fog}"
  track-row:
    textColor: "{colors.fog}"
    padding: "1.25rem 0"
---

# Design System: Droneboard website

## Overview

**The Fog Sleeve.** The site is the front and back of an ECM record cover. The first viewport is one grainy photograph of fog over still water with small lowercase type and a single dark keyboard sitting sharp inside it; everything below is the back of the sleeve: slate ground, hairline rules, a track listing, liner-note credits. Calm is the point, but the offer is never hidden: the install line sits directly under the keyboard.

The world refuses the app-landing template (headline beside a phone mockup over a row of feature cards). There are no cards, no gradients as decoration, no icon tiles. Lowercase display type, tracked labels, and hairlines carry the structure.

## Colors

### Primary
- **Held-Note Red** (#b23a2e, lit #d0584b): the only accent. Install underline, the swipe trace, focus rings, text selection, the active-language underline and the privacy check's left rule. Never a fill for large areas, never body text.

### Neutral
- **Lake Slate** (#2e3a44): theme colour and brand slate; the photograph's mid-water tone.
- **Night Water** (#20282f): the page ground below the first viewport; footer and panels.
- **Fog** (#c9d1d3): body text on slate.
- **Mist** (#9aa8b1): secondary text, ledes, captions, track numbers, table heads.
- **Sleeve Ink** (#f2f2ee): headings, display type, links.
- **Hairline** (rgba(201,209,211,0.16)): every rule and divider.

### Named Rules
- **The One Red Rule.** Red marks the one action or the one moving line on screen. If two red things compete in a viewport, one of them is wrong.
- **The Photograph Owns the Light.** The first viewport's colour comes from the fog plate (assets/plates/fog-photo.png, shipped as img/fog-photo.webp). A bottom wash (rgba(92,106,114,0→0.2), stronger on phones) only restores the approved tone and legibility; it is not a gradient motif.

## Typography

One family, PT Sans (ParaType, OFL), self-hosted in latin and latin-ext subsets for SK/CS/DE/ES diacritics. Display voice is set lowercase with near-zero tracking; the wordmark is lowercase tracked wide (0.3em).

### Hierarchy
- **Display** (400, max(26px, 3.22vmin), 1.15): the hero headline only, lowercase, balanced.
- **Headline** (400, clamp(1.6rem, 2.6vw, 2.3rem), 1.15): section heads, lowercase.
- **Title** (400, 1.15rem, 1.3): track titles and the install line.
- **Body** (400, 1.0625rem, 1.6): copy, max ~62ch.
- **Label** (400, 0.95rem, 0.08em, lowercase): sleeve-side markers (“side a — today”) and table heads.

### Named Rules
- **Tabular Numerals Rule.** Track numbers, step numbers, stats and dates use tabular figures.

## Layout

The hero scales on `--u: min(1vw, 1svh)`, the smaller side of the viewport, like the square sleeve it was comped on; the stack (headline, subcopy, keyboard, install) is centred and starts at 57% of the viewport height. Below, content sits in a 70rem column with `clamp(1.25rem, 5vw, 3rem)` gutters and `clamp(4.5rem, 10vw, 8rem)` vertical rhythm between panels, each panel separated by one hairline. Two-column panels (privacy + numbers, steps + routes) collapse to one column under 760px. On phones the stack anchors to the bottom of the photograph within thumb reach and the section nav hides (languages stay).

One full-bleed photographic band (img/held-note.webp: fog with a red line low over the water) breaks the panels once, carrying the name's origin as its caption.

## Elevation & Depth

Flat. Depth exists only on objects that are physically objects: the illustrated keyboard (soft ambient shadow, inset hairline) and the phone screenshots (soft drop shadow). Everything else is tonal: hairlines on slate.

## Shapes

Hairline rules and square edges for structure. Rounded corners only on device-like objects: keyboard (1.6vmin), its keys (0.45em), screenshots (1.1rem), media in nostr posts (0.6rem).

## Components

- **Illustrated keyboard.** A dark phone keyboard drawn in HTML (keys as flex rows) with a canvas overlay. Signature motion: one swipe trace for “ďakujem” draws as a continuous line in ~1.7s with an exponential ease-out, the tail fading like a decaying note; the suggestion strip dims while the finger moves and brightens when the word lands. Replays on hover or tap. Reduced motion shows the finished trace.
- **Install line.** “Get it on Zapstore” in ink with a 2px muted-red underline that thickens on hover; APK and Obtainium as plain underlined links beside it. Repeated in the install section with the steps.
- **Track listing.** Ordered list, each row: tabular number (a1…/b1…), lowercase title, description; hairline between rows. Side B lists what is coming, titles only.
- **Stats table.** Real `<table>`, tabular numerals right-aligned, Droneboard rows in ink, comparison row in fog, caption below.
- **Nostr feed.** The shared nostr-live widget (vendored website/nostr-live.js), themed only through its `--nl-*` properties with these tokens; four newest posts, lazy-loaded, signatures verified, page language passed through `data-lang`.

## Do's and Don'ts

- Do keep the first viewport to the photograph, small lowercase type and the keyboard.
- Do keep red to one moving line or one action per viewport.
- Do set every number in tabular figures.
- Don't add cards, icon tiles, gradient text or glass.
- Don't add kickers/eyebrows above headings; the sleeve-side labels mark lists, not headings.
- Don't claim languages or features that are not released; “coming” lives on side B.

## App settings

Everything above is the website. The app's settings screens (Jetpack Compose, Material 3) follow their own rules, written down here so new screens match. The website's "no cards, no icon tiles" does not apply to them. The look was proposed by hermeticvm in #13; the numbers live in `SettingsCard` (`app/src/main/java/helium314/keyboard/settings/preferences/Preference.kt`).

### Colours
- Material You on Android 12 and newer (dynamic colours from the wallpaper); before that the brand scheme, `BrandColors` in `Theme.kt` (slate primary, fog in dark, red secondary). The brand scheme sets every surface role the settings use (page, cards, search field, dialogs, menus, switch tracks, outlines, secondary text), so nothing falls back to Material's baseline purple. Light: page `#F8FAFB`, card `#E9EDF0`; dark: page `#121619`, card `#1F2529`. A card is a subtle but visible step from the page (contrast 1.12 in light and 1.17 in dark, against 1.05 and 1.09 in Material's baseline); `BrandColorsTest` keeps it between 1.08 and 1.3, checks that the icon tile (light `#D3DCE1`) shows on a card and that text stays readable.
- Page: `surface`. Card: `surfaceContainerLow`. Search field and dialogs: `surfaceContainerHigh`. Icon tile: `secondaryContainer` with the icon in `onSecondaryContainer`. Section label and its bar: `primary`. Descriptions and trailing values: `onSurfaceVariant`.
- The brand header is the only fixed-colour object: slate `#2E3A44` to Night Water `#20282F`, white text, the red `#B23A2E` swipe line. Do not add red elsewhere in settings, except `error` for destructive actions.

### Rows are cards
- One row, one card: rounded 20 dp, 12 dp from the screen edges, 4 dp between cards, at least 60 dp tall, 14 dp inside left and right and 10 dp top and bottom. The ripple is clipped to the card.
- Any list row that is not a `Preference` uses `Modifier.settingsCard(onClick)`, so Languages, Dictionaries, the personal dictionary's words, the recorded swipes and new lists look the same as the preference rows. A setting that picks from a menu (the layouts of a language) is a `DropDownCard`: title on top, the name of the current choice below it like a description, and at the end, on one vertically centred line, the choice's own buttons (edit, delete), the chevron and the card's buttons (add, default). The card and the chevron open the menu whenever there is a choice, a single one too, so its buttons stay reachable; each menu entry shows its name with its own buttons.
- The personal dictionary's word list is cards too, with its letter index beside them at the end edge: the index stays outside the cards, so it does not cover them and the rows keep their whole tap target. The word is the card title (`titleMedium`), shortcut and weight the description.
- A block of text or controls that is not a row (the summary of the recorded swipes, the options and the export note of the swipe recorder) is one card with `settingsCard(null)`. The swipe recorder's prompt and its text field stay on the page: they are the work area, not a setting.
- An action of a screen (Import, Export, Delete all) is a card with only its label in `titleMedium`, `primary`, or `error` for a destructive one.
- Title `titleMedium` (semi-bold), description `bodyMedium` 2 dp below. A trailing control (switch, chevron, value) sits at the end, vertically centred.
- Trailing buttons are icon buttons with a 48 dp touch target, a 24 dp icon whatever size its drawable has, in `onSurfaceVariant`, side by side without extra gaps.
- A card with a switch is one switch: the whole card toggles (`SwitchCard`, `Modifier.settingsToggleCard`, `Role.Switch`) and the `Switch` inside has no `onCheckedChange` of its own, so TalkBack reads the title with the state once. A card whose tap does something else (open a language) keeps its switch as a separate control.
- No shadows, borders or gradients on rows: scrolling a long list must stay as cheap as before.

### Icons
- Material Symbols Rounded, 24 dp, from Google's material-design-icons repository (Apache-2.0), with the SPDX header naming the symbol. Brand logos (GitHub) stay logos.
- On a card the icon sits in a 40 dp tile rounded 12 dp (`SettingsIconTile`). Rows without an icon have no empty tile.

### Headers and top bar
- A section starts with a 4 x 16 dp bar and the label in `titleSmall`, both `primary`; no divider lines, anywhere in settings (also not between the tips in a dialog: space separates them).
- The top bar is on the page background: a round tonal back button, the screen title in `headlineSmall` bold, a round tonal search button. Every button in the top bar is round and tonal (`FilledTonalIconButton`): the overflow menu too, and the delete button of a language, whose bin is in `error`.
- The title is at most two lines and ends with an ellipsis, on every screen: `SearchScreen` takes the title as text (with an optional one-line subtitle, such as the language of a list) and draws it with `SettingsScreenTitle`. Only a title that is not text (the name field of the colours screen) uses the `titleContent` overload.
- The search field is a filled field with the card's 20 dp corners and no underline.

### Density
- The main screen must show every entry down to "About & support" on a Pixel 9 sized phone (about 410 x 920 dp) without the support ask. Other screens may scroll. When adding spacing, take it from the gaps before growing the cards.

### Dialogs
- Dialogs stay close to stock Material 3 on purpose: a dialog is a different layer from the page, and cards inside it would repeat the page. `ThreeButtonAlertDialog` (which every settings dialog uses) has Material's dialog container: 28 dp corners (20 dp, the card corner, for the layout editor with its reduced padding) on `surfaceContainerHigh`. Title in `titleMedium` (semi-bold, like a card title), text buttons at the end, `error` on a destructive confirm button.
- Their list rows (radio buttons, check boxes, reorderable keys) are not cards and have no divider lines.
