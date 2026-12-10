# Design: Barbook

Status: draft, not yet confirmed

## Product

Barbook is a local-first Android lyric-writing studio for rappers, R&B vocalists, poets, and songwriters. Writers open it daily on phones — on a commute, beside studio monitors, or in a vocal booth — to draft verses, sculpt internal and multisyllabic rhymes, keep bars locked to tempo, stash alternate lines, record quick vocal scratch takes, and call their own OpenAI, Anthropic, or OpenAI-compatible AI model strictly as a line editor.

This is a focused working instrument, not a showcase page or social network.

## Signature

The live phonetic lyric sheet: a full-bleed, chromeless drafting canvas where matching vowel families and multisyllabic chains bloom in muted Risograph ink washes as you type, anchored beside a hairline monospace gutter listing per-line phonetic syllable counts, section meter-drift cues, and end-rhyme scheme letters (`A`, `B`, `C`), riding above a single-line offline rhyme ribbon synced to the cursor.

Everything around the page recedes into matte dark studio paper and 1dp hairline dividers.

## Tokens

Defined in code at: `app/src/main/kotlin/com/barbook/app/ui/theme/Theme.kt`, `Color.kt`, and `Type.kt`.

```yaml
colors:
  # Studio Dark (default — warm charcoal vinyl & archival paper ink)
  dark.canvas: "#111110"        # primary page & scaffold background (~75% of screen)
  dark.surface: "#181816"       # bottom sheets, docked trays, metadata drawers (~15%)
  dark.surfaceRaised: "#22211E" # subtle interactive pills, inputs, inactive chips (~7%)
  dark.border: "#2E2C28"        # 1dp hairline structural rules & ledger rows
  dark.borderStrong: "#44413B"  # focused field outlines & active chip rims
  dark.ink: "#F1EDE4"           # primary lyric text and titles
  dark.inkMuted: "#A59F93"      # secondary labels, timestamps, excerpts
  dark.inkDim: "#6E695F"        # gutter rules, inactive hints, slash beat ticks
  dark.accent: "#E05A3A"        # studio grease-pencil vermilion (FAB, active states, record, AI cue; <3%)
  dark.accentInk: "#FFF9F5"     # label text atop vermilion fill
  dark.accentWash: "#331A14"    # subtle vermilion badge/status fill
  dark.warn: "#E5B454"          # meter drift indicator & cliché alert text

  # Cotton Light (optional daylight ledger)
  light.canvas: "#F6F2E9"       # unbleached cotton paper
  light.surface: "#EDE7DA"      # sheets and docked tray
  light.surfaceRaised: "#E3DCCD"# pills and input fields
  light.border: "#D4CCB9"       # hairline ledger rules
  light.borderStrong: "#B5AC97" # focused outlines
  light.ink: "#1A1916"          # rich carbon ink
  light.inkMuted: "#625C51"     # secondary text
  light.inkDim: "#8F8779"       # gutter ticks & hints
  light.accent: "#C94729"       # pressed vermilion
  light.accentInk: "#FFF9F5"
  light.accentWash: "#F5DDD6"
  light.warn: "#9B6800"

  # 8 Risograph rhyme family ink washes (bg / ink)
  rhyme.A: ["#3B2E14/#F6CC70", "#F7E3B5/#6B4700"] # Ochre
  rhyme.B: ["#3F201A/#F49C88", "#F7CFC6/#7A2414"] # Terracotta
  rhyme.C: ["#1B3226/#8AD6AE", "#CBEAD9/#145233"] # Sage
  rhyme.D: ["#1A2D3D/#8CC5F2", "#CAE2F5/#12446B"] # Cerulean
  rhyme.E: ["#33203A/#D9A7EB", "#E7D1F0/#542169"] # Fig
  rhyme.F: ["#163133/#7ED4D8", "#C4E8EA/#0F4F54"] # Verdigris
  rhyme.G: ["#36291A/#EAB880", "#F2DEC6/#663E12"] # Sand
  rhyme.H: ["#3C1F2B/#F09EBC", "#F4CEDC/#731B3E"] # Clay

typography:
  wordmark:
    fontFamily: Source Serif 4
    fontSize: 28sp
    fontWeight: 600
    lineHeight: 32sp
  sheetTitle:
    fontFamily: Source Serif 4
    fontSize: 20sp
    fontWeight: 600
    lineHeight: 26sp
  uiBody:
    fontFamily: DM Sans
    fontSize: 14sp
    fontWeight: 400
    lineHeight: 20sp
  uiLabel:
    fontFamily: DM Sans
    fontSize: 12sp
    fontWeight: 600
    lineHeight: 16sp
  lyricDefault:
    fontFamily: DM Sans # user switchable to Source Serif 4 or JetBrains Mono
    fontSize: 16sp      # user adjustable 14sp–22sp
    fontWeight: 400
    lineHeight: 26sp
  monoMeta:
    fontFamily: JetBrains Mono
    fontSize: 11sp
    fontWeight: 500
    lineHeight: 15sp

spacing:
  xs: 4dp
  sm: 8dp
  md: 12dp
  lg: 16dp
  xl: 24dp

rounded:
  chip: 6dp
  input: 8dp
  card: 10dp
  sheet: 16dp

motion:
  chipSwitch:
    duration: 140ms
    timingFunction: FastOutSlowIn
  sheetReveal:
    duration: 220ms
    timingFunction: FastOutSlowIn
  autoScroll:
    duration: frame-synced
    timingFunction: Linear
```

## Composition

- **One clear hero per screen:** Library shows the hairline-separated song ledger; Studio shows the full-bleed lyric page; Booth shows oversized teleprompter lines; Settings shows grouped matte rows.
- **Hairlines over drop shadows:** Separate ledger entries, toolbar rails, and section groups with `1dp` `border` rules and quiet spacing instead of nested elevated cards. Use tonal fill (`surfaceRaised`) only for pills, input boxes, AI candidate cards, and modals.
- **Aligned phonetic gutter:** Reserve a fixed `50dp` trailing column on the Studio canvas anchored via `TextLayoutResult` line vertical offsets so syllable count and scheme letter track the exact first visual baseline of each logical bar, including soft-wrapped lines.
- **Keyboard ergonomics:** Dock the live rhyme ribbon and 5-item studio rail directly above the IME using `imePadding()`. Keep tap targets at least `36dp–44dp` tall with crisp labels so thumbs never guess ambiguous glyphs.
- **Section syntax:** Lines wrapped in square brackets (`[Verse 1]`, `[Chorus]`, `[Bridge]`) render in muted bold uppercase monospace styling with subtle vermilion tag hue and are excluded from syllable/rhyme scoring.
- **Adaptive width:** On wider tablets (`>= 700dp`), center sheet text within a comfortable `680dp` reading measure with generous side margin.

## Voice

Direct, grounded studio craft terms — short imperative verbs, zero marketing buzzwords or playful chatbot fluff.

- Labels: `New sheet`, `Punch up`, `Slant & multi`, `Next 2 bars`, `Flip line`, `Critique`, `Alt bars`, `Booth`, `Snapshots`.
- Inline verification badges: `11 syl · target 12`, `cliché: neon`, `exact · 2 syl`, `CMUdict`, `estimated`.
- Empty state (library): `"Quiet page."` / `"Start a sheet or import a Markdown lyric file to keep everything offline."`
- Missing API key notice: `"Add an OpenAI, Anthropic, or custom endpoint key in Settings to enable line editing. Offline rhymes work everywhere."`

## Never

1. **No AI purple/blue gradients or glowing sparkles.** Vermilion grease-pencil is the sole chromatic accent outside phonetic rhyme washes.
2. **No silent overwrites of user lyrics.** AI suggestions always appear in reviewable cards with local syllable counts and cliché flags; the writer chooses Replace, Insert, or Stash.
3. **No neon RGB highlighter backgrounds.** Only the eight tuned Risograph washes above may tint words so dense multi-rhyme pages stay legible over long writing sessions.
4. **No social feed, login gate, or telemetry.** Launching the app lands straight in the writer's local ledger with full offline portability.
5. **No separate per-line text fields inside the lyric sheet.** The document remains a single unified `BasicTextField` so native selection, copy/paste, wrapping, and multiline editing stay seamless.

## References

- Pending visual approval — initial emulator captures live in session scratch output.
