# Deaftly style guide

How Deaftly looks and sounds, in the app, on deaftly.com and in anything else we publish. It records the choices already in use. It isn't a redesign. Values come from the code, and the code wins if the two ever disagree: fix whichever is wrong in the same change.

Sources: the app's `ui/theme/` (`DeaftlyColors.kt`, `Type.kt`, `DeaftlyShapes.kt`, `DeaftlySpacing.kt`, `ShowColours.kt`, `ParticipantColours.kt`) and the website's `static/styles/site.css`.

Everything here applies across the app, except **Page layout**, which applies only to the screens it lists.

## Logo

The logo is a white lower-case **d** followed by a lavender dot, on Deaftly purple. The master artwork is [`deaftly-logo.svg`](deaftly-logo.svg), 2048 px square.

| Part | Colour |
|---|---|
| Background | Accent `#6A4596` |
| The **d** | White `#FFFFFF`. Its counter, the bowl's inside, is cut out, so the background shows through |
| The dot | Lavender `#C7A8E6`, the dark-theme accent |

Contrast: white on the accent is 7.2:1. The dot is 3.5:1, which is enough for a graphic element but not for text.

### Where each version goes

| Use | Version |
|---|---|
| Android launcher icon | Adaptive icon: the accent background layer, the white **d** and lavender dot as the foreground (`ic_launcher_foreground.xml`) |
| Android themed icon | Monochrome layer (`ic_launcher_monochrome.xml`): the **d** and the dot as one shape, with the counter as a hole. Android tints it |
| Website favicon and Apple touch icon | The full-colour square: `favicon.png` and `favicon.ico`, and the 180 px `apple-touch-icon.png` |
| Profile pictures | The full-colour square. Keep the mark inside the `profile-pic-and-favicon` guide circle, which is 70% of the width, so a circular crop doesn't clip it |

### Safe zone and clear space

The master file holds Android's adaptive-icon guides as layers. As fractions of the square's width:
- **Visible area:** a circle 66.7% wide (`android-adaptive-max`, 72 of 108 dp).
- **Guaranteed safe zone:** a circle 61.1% wide (`android-adaptive-guaranteed-min`, 66 of 108 dp).
- **The mark itself:** sits inside a circle 52.6% wide (`android-adaptive-logo-guide`), which leaves room on every launcher shape.

Proposed, not yet used anywhere: away from the square, leave clear space around the mark of at least the dot's diameter on every side.

### Minimum size

The smallest size shipped is 16 px, in `favicon.ico`, which also holds 32 and 48 px. Proposed: below 24 px, always use the full-colour square rather than the mark on its own, so the dot stays visible.

### Don't

- Recolour the **d**, the dot or the background, except as Android does with the monochrome icon.
- Fill the counter, or put the mark on a background other than the accent.
- Stretch, rotate, outline or add effects.

## Colour

Light and dark themes follow the system setting unless the user picks one in Settings. Both repos use the same values for the shared tokens.

### Core tokens

| Token | Light | Dark | What it's for |
|---|---|---|---|
| `ground` | `#F7F6F2` | `#14141A` | Page and screen background |
| `surface` | `#FFFFFF` | `#1E1E26` | Cards, sheets and fields |
| `surfaceSunken` | `#ECEAE4` | `#2A2A34` | Wells and pressed areas |
| `ink` | `#15151A` | `#F1F0EC` | Main text |
| `inkSecondary` | `#45454F` | `#CFCFD6` | Supporting text |
| `inkMuted` | `#5C5C66` | `#A9A9B3` | Hints and captions |
| `line` | `#E4E2DC` | `#2E2E38` | Hairline dividers |
| `lineStrong` | `#D6D3CB` | `#40404C` | Stronger dividers |
| `outline` | `#85837C` | `#7E7E8C` | Field and control borders |
| `accent` | `#6A4596` | `#C7A8E6` | Primary actions, links, selection and the brand |
| `accentStrong` | `#4E2F75` | `#E0CCF4` | Pressed or emphasised accent |
| `accentSoft` | `#EFE7F7` | `#33264A` | Tinted panels, such as the Transcribe sign |
| `accentTint` | `#DACDE7` | `#514069` | Tabs on `accentSoft`, such as the help tab on a hub card |
| `onAccent` | `#FFFFFF` | `#1E1030` | Text and icons on `accent` |
| `highlight` | `#FFE15C` | `#FFE15C` | The highlight mark |
| `onHighlight` | `#15151A` | `#15151A` | Text on `highlight` |

The app also has tokens for the second person in a chat (`personB`, a warm peach and orange family) and for errors (Material's red family). They're in `DeaftlyColors.kt`, and the website doesn't use them.

### Contrast

All text pairs meet WCAG 2.2 AA (4.5:1), and controls meet 3:1. `ThemeContrastTest` checks them in the app.

| Pair | Light | Dark |
|---|---|---|
| `ink` on `ground` | 16.8:1 | 16.1:1 |
| `inkSecondary` on `ground` | 8.8:1 | 11.8:1 |
| `inkMuted` on `ground` | 6.1:1 | 7.9:1 |
| `accent` on `ground` (links) | 6.7:1 | 8.9:1 |
| `onAccent` on `accent` (buttons) | 7.2:1 | 8.7:1 |
| `onHighlight` on `highlight` | 14.0:1 | 14.0:1 |
| `outline` on `ground` (control borders) | 3.5:1 | 4.6:1 |

### High contrast

High contrast is a checkbox under Appearance. It swaps in a third token set for the current light or dark theme, so it also works with System. Text pairs meet WCAG AAA (7:1), and controls and dividers meet 3:1. `ThemeContrastTest` checks both sets.

| Token | Light | Dark |
|---|---|---|
| `ground` | `#FFFFFF` | `#000000` |
| `surface` | `#F2F1EE` | `#141418` |
| `surfaceSunken` | `#E6E4DF` | `#24242B` |
| `ink` | `#000000` | `#FFFFFF` |
| `inkSecondary` | `#26262B` | `#E8E8EC` |
| `inkMuted` | `#33333A` | `#D2D2D9` |
| `line` | `#8A8884` | `#6E6E78` |
| `lineStrong` | `#6B6964` | `#8A8A94` |
| `outline` | `#4A4844` | `#A8A8B3` |
| `accent` | `#4A2A70` | `#D6BEF0` |
| `accentStrong` | `#341A55` | `#EDE2FA` |
| `accentSoft` | `#EFE7F7` | `#2A1D40` |
| `accentTint` | `#D5C9E1` | `#4C3D63` |
| `onAccent` | `#FFFFFF` | `#000000` |
| `cardOutline` | `#8A8884` | `#8A8A94` |

`cardOutline` borders the tinted hub cards, which would otherwise blend into the ground. It's transparent in the standard themes. Show colours and chat colours don't change, because the user picks those. The person B and error families are in `DeaftlyColors.kt`.

### Show colours

Show offers three high-contrast schemes. The user cycles them on the Show screen and sets the starting one in Settings.

| Scheme | Background | Text | Muted | Text contrast |
|---|---|---|---|---|
| Black on white | `#FFFFFF` | `#000000` | `#55555E` | 21:1 |
| White on black | `#000000` | `#FFFFFF` | `#A9A9B3` | 21:1 |
| Yellow on black | `#000000` | `#FFE15C` | `#BDB27A` | 16.2:1 |

### Chat colours

Each person in a side by side chat picks a colour. Their name sits on a solid label in that colour, flush with the screen edge on their side, at the start of each run of their messages, so the conversation reads like a script. Messages in a run are 12 dp apart, so a short one isn't too close to the next to tap.

Face to face uses the same message box and bar as Side by side, in the user's own chat colour. It leaves out the name label, because only one person types there. The line beside the text they're typing, on the other person's half, uses the same colour.

Wherever a screen leads into Side by side, it uses the same plain button, `ContinueSideBySide`: the Side by side icon and "Continue side by side". On Show it takes the text colour of the chosen Show colours.

Each colour has one fill per theme, used everywhere that colour appears, so a person's colour looks the same across the screen. Every fill meets 3:1 against the ground, surface and sunken colours in its theme, and the text on it meets 4.5:1.

| Colour | Light fill | Text on it | Dark fill | Text on it |
|---|---|---|---|---|
| Red | `#CD001A` | White | `#DF262B` | White |
| Orange | `#DC6204` | `#15151A` | `#EF6A00` | `#15151A` |
| Gold | `#B07D02` | `#15151A` | `#F2CD00` | `#15151A` |
| Green | `#5C9601` | `#15151A` | `#79C300` | `#15151A` |
| Blue | `#1961AE` | White | `#3075C3` | White |
| Indigo | `#61007D` | White | `#A251C1` | White |

See `ParticipantColours.kt`.

## Typography

Two families, both variable fonts bundled in the app and served from deaftly.com:
- **Atkinson Hyperlegible Next** for everything people read: body text, labels, buttons and messages. It was designed for legibility by the Braille Institute. Weights 400, 500 and 700.
- **Bricolage Grotesque** for headings and the wordmark only. Weights 700 and 800, at an optical size of 24 in the app.

### App type scale

Sizes are in sp, so they follow the system font size.

| Style | Family | Size / line height | Weight | Letter spacing |
|---|---|---|---|---|
| `displayLarge` | Bricolage | 57 / 64 | 800 | -0.57 |
| `displayMedium` | Bricolage | 46 / 53 | 800 | -0.46 |
| `displaySmall` | Atkinson | 26 / 40 | 500 | |
| `headlineLarge` | Bricolage | 30 / 34 | 800 | -0.9 |
| `headlineMedium` | Bricolage | 26 / 32 | 700 | |
| `headlineSmall` | Bricolage | 22 / 28 | 700 | |
| `titleLarge` | Bricolage | 20 / 26 | 700 | |
| `titleMedium` | Atkinson | 18 / 24 | 700 | |
| `titleSmall` | Atkinson | 17 / 24 | 700 | |
| `bodyLarge` | Atkinson | 19 / 27 | 400 | |
| `bodyMedium` | Atkinson | 17 / 24 | 400 | |
| `bodySmall` | Atkinson | 15 / 22 | 400 | |
| `labelLarge` | Atkinson | 17 / 22 | 700 | |
| `labelMedium` | Atkinson | 14 / 18 | 700 | 0.84 |
| `labelSmall` | Atkinson | 13 / 16 | 700 | 0.52 |

### Title roles

Each kind of title has one style, so people can tell what level they're reading:

| Role | Style | Example |
|---|---|---|
| Page title | `headlineMedium` in `accent` | "Transcribe" at the top of its page |
| Sheet or dialog title | `headlineSmall` in `ink` | "Who is chatting?" on Side by side's sheet |
| Section heading | `titleLarge` in `ink`, marked as a heading | "Show" and "Chat" on the hub |
| Card title | `titleMedium` in `ink` | "Start typing" on its hub card |
| Control label | `titleSmall` in `ink` | "Fuzzy marking" above its slider |

Two sizes sit outside the scale, because they're shown to someone else:
- **Show text:** Atkinson 500, Small 36, Medium 46 or Large 56 sp, chosen with the volume keys. Each size is capped at 1.5 times itself at large system font sizes, and long words hyphenate.
- **Chat messages:** Atkinson, Small 16, Medium 20, Large 26 or Extra large 32 sp, chosen in the chat.

### Website

Body text is Atkinson at 1.1875rem (19 px), matching the app's `bodyLarge`. Headings are Bricolage and scale with the viewport. The page title is `clamp(2.5rem, 6vw, 4.5rem)`.

## Shape

Corners are rounded, and larger things have rounder corners.

| Shape | Radius | Used for |
|---|---|---|
| `chip` | 8 dp | Placeholder chips |
| `pill` | Fully round | Category chips and toggles |
| `controlSmall` | 14 dp | Small controls |
| `control` | 16 dp | Text fields |
| `cardSmall` | 18 dp | List rows |
| `button` | 20 dp | Buttons |
| `card` | 22 dp | Cards and hub tiles |
| `cardLarge` | 24 dp | Large panels |
| `sheet` | 28 dp, top corners only | Bottom sheets |

The website uses 28 px (`--radius`) for large panels and 18 px (`--radius-small`) for smaller ones.

## Spacing

The app spaces things in steps of 4, 8, 10, 12, 14, 16, 20, 22, 24 and 32 dp (`DeaftlySpacing.kt`). Screen edges use 16 or 20 dp. Touch targets are at least 48 dp (`TouchTarget`). A disabled control fades to 38% (`DISABLED_ALPHA`).

Vertical space shows what belongs together: the closer two things are, the more they belong together. **Page layout** sets the gaps for pages; elsewhere, follow the same rhythm where you can.

## Page layout

These rules apply to Settings (every page, including Transcribe), Templates, the template editor, Saved chats, Help's topic list, the Transcribe permission prompts, the camera notice and tray, and setup where it reuses Settings' parts. The home hub is the reference they follow.

The camera notice, shown before the camera opens, is the one centred page: its icon, title and text sit together in the middle of the screen, so everything on it shares one alignment. Its title uses the page title style, and the top bar keeps only its back button.

They don't apply to the modules, the screens used to communicate: Start typing and Show, filling in a template, Face to face, Side by side and Transcribe. Modules keep their own layouts and have no page title. Nor do they apply to the hub itself, the welcome screen and tour, Share, or Help's articles.

### Spacing

| Gap | Between |
|---|---|
| 4 dp | Parts of one control: a label and its slider, a field and its helper text |
| 12 dp | A heading and the first thing under it; one item and the next in a group |
| 24 dp | Groups and sections; the page title and the first section; above and below a graphical picker, such as Show's colours or the theme picker |

On Settings pages, `Section` (`SettingsRows.kt`) applies the 12 dp gaps, and the page applies 24 dp between sections. `Hint` in the same file gives a bold "Hint:" tip, and `PageTitle` (`Bars.kt`) gives any page its title.

### Headings and hints

- **Every group has a section heading,** flush with the content. Only the hub indents its headings, by 4 dp, to balance its cards' corners.
- **A page's title is its first item,** not in the top bar, which keeps only its buttons. Templates has no page title: it's the first step of choosing, filling in and showing a template, and its search box already says what the screen is.
- **A page's main action** is a full-width `PrimaryButton` fixed at the bottom, which stays above the keyboard. It's disabled while there's nothing to act on: **Save template** needs a change to save.
- **A hint about a group** sits under the group's heading. **A tip that isn't about one control** sits at the end of the group it relates to and starts with a bold "Hint:".
- **A checkbox's helper text** sits inside its row, under the label, in `bodySmall`. The checkbox lines up with the label's first line, and the whole row is one touch target, read by TalkBack as one item (`CheckRow` in `SettingsRows.kt`).

## Icons

App icons are line icons in `DeaftlyIcons.kt`, drawn on a 24 unit grid with a 1.67 unit stroke and round caps and joins.

- Keep the ink, stroke included, inside the central 20 by 20 units, so icons carry the same visual weight side by side. Give square shapes the full 20 by 20.
- At the hub card size of 36 dp, the stroke is 2.5 dp.
- Home screen shortcut icons use the same paths and stroke as their hub cards.
- A hub card's help tab is a 32 dp `accentTint` corner with an 18 dp question mark in `accent`, 7 dp in from the top and right edges. Its touch target is 48 dp.

## Pinned template cards

Pinned templates use the standard white `cardSmall` list card, marked in two ways so they're recognisable at a glance (`ListCard` in `Cards.kt`):

- An 8 dp `accent` edge down the card's leading side, clipped to the card's corners.
- An 18 dp pin icon in `accent` before the title, 8 dp from it.

The text keeps the card's standard 16 dp padding, so previews line up with unpinned cards. TalkBack reads a pinned card's state as "Pinned", or "Pinned, 2 of 3" where the pinned templates can be reordered.

Where pinned templates can be reordered, each card has a drag handle at its trailing edge: six `inkMuted` dots in a 2 by 3 grid, in a 48 dp touch target that runs into the card's 16 dp end padding to the trailing edge. Pressing and dragging the handle moves the card, which lifts with an 8 dp shadow while it's held. TalkBack users reorder with the card's **Move up** and **Move down** actions instead, so the handle has no label of its own.

## Action tiles

Where a sheet offers several actions on one thing, they sit in a row of tiles rather than a stack of full-width buttons (`ActionTiles.kt`). Template options is the reference.

- Each tile is a 24 dp icon above a one-word `labelSmall` label, on `accentSoft` in `ink`, with `controlSmall` corners, at least 64 dp tall and 8 dp apart. Tiles share the width equally.
- A tile always shows its label. TalkBack reads the full action, such as "Move up" for **Up**.
- When the longest label no longer fits, as at large text sizes, the tiles wrap to three a row.
- An action that can't be used right now is dimmed in place, so the others don't move. One that never applies, such as **Up** on an unpinned template, is left out.
- A destructive action comes last, in `onErrorContainer` on `errorContainer`.

The thing the actions apply to is shown above them as a summary of its card (`CardSummary` in `Cards.kt`), on `ground` with one line of its preview, not as a heading.

## Drop-downs

Choosing one of a few short options, or of a list that can grow, is a read-only field that opens a menu (`DropDown.kt`). The current choice has a tick. Drop-downs are full width, one above the other, at every text size.

Where there's no room for a field, as in Side by side's header, a button opens the same menu (`TextSizeMenu.kt`): `surface`, a 1 dp `line` border and `controlSmall` corners. When the choice is a size, each option is shown at that size.

A category (`CategoryPicker.kt`) ends with **Create new…**, which has a plus and shows a field for the new name under the drop-down.

## Radio lists

Choosing one of a few options that each need explaining is a radio list (`RadioList.kt`). A placeholder's **How it's filled in** is the reference.

- The options share one `outline` border with `control` corners, with a `line` divider between them.
- Each has a radio button, a `titleSmall` label and a `bodySmall` line saying what it does. The radio button lines up with the label, and the whole row is one touch target.
- The chosen option has an `accentSoft` background. Any settings of its own open inside it, in line with its label.

## Info popups

A hub card's help tab opens an info popup (`HubHelpDialog.kt`), laid out like the card it explains:

- The icon disc and title sit at the top left, stacked 12 dp apart. The title uses the sheet or dialog title style.
- An X button at the top right closes the popup, with a 48 dp touch target, read by TalkBack as "Close".
- The explanation follows, then **Open**, the popup's one button, at the bottom right.
- Where the popup offers **Add to home screen**, the link sits in a full-width `accentSoft` band along the popup's bottom edge, 24 dp in from the left, with 12 dp above and below. Popups without the link have no band.

## Text links

Text links are for secondary actions that shouldn't compete with the main buttons on a screen. They're accent-coloured `labelLarge` text with no background or border, and a touch target of at least 48 dp. There are two kinds, and the icon says which (`TextLinks.kt`):

| Kind | Icon | Use it when | Example |
|---|---|---|---|
| Navigation link | Trailing arrow | It takes you to a deeper screen inside the app | Transcribe's "More settings" |
| Action link | Leading icon for the action, no arrow | It does something rather than going somewhere, sometimes outside the app | "Add to home screen" in a hub option's info |

Don't use an arrow on an action link, or a text chevron (">") on either.

## Copy and voice

- **British English.** For example colour, organise, centre.
- **No en dashes or em dashes** in anything a user reads. Rewrite the sentence, or use a full stop, comma, colon or brackets.
- **Curly apostrophes and quote marks** (’ ‘ ’ “ ”) in the app's text and its help pages, never straight ones. The Licences page keeps other people's text as they wrote it.
- **Titles** separate parts with " | ", page first, as in "Privacy | Deaftly".
- **Sentence case** for headings, buttons and labels.
- **Say "free" plainly.** Deaftly is free on principle.
- **Say "device", not "phone",** unless something is only true of phones. Words said to a hearing person avoid "device" and use "here" instead, as in "please type here".
- **Plain, direct and kind.** Name things by what people do, not how the app works. Errors say what happened and what to do, without apologising.
- **Example names** mix English, Arabic and Afro-Caribbean names across genders. Never default to white names, and never use a real person's name.
- **Don't promise "no internet".** It isn't a design rule, and it would stop being true the moment a feature needs a connection.

## Known differences

- `deaftly-logo.svg`: the `standard` guide layer uses `#6A4696` where the accent is `#6A4596`. It's a guide layer, so no exported icon is affected. Correct it the next time the master is edited.
