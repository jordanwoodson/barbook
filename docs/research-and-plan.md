# Barbook — Gap Research & Android Architecture Plan

## 1. Competitive Research & Current Gaps in Lyric-Writing Software

Comparing **Rhymer's Block**, **Rhyme Notes**, **RhymeFlux**, **SpeechTones**, **MasterWriter**, **Songcraft**, and general note apps alongside songwriter feedback (r/Songwriting, r/makinghiphop, r/WeAreTheMusicMakers):

| Area | Current Gap / Pain Point | How Barbook Solves It |
| --- | --- | --- |
| **Phonetic rhyme engine** | Basic apps rely on suffix spelling or single-syllable end words and miss slant rhymes, internal echoes, multisyllabic chains, and slang/dialect. | Bundles the full **CMU Pronouncing Dictionary** (`cmudict.tsv`, 125,938 entries, APK-compressed, BSD-2-Clause) + deterministic grapheme-to-phoneme fallback + user-editable `"sounds like"` / ARPAbet overrides that immediately re-color every song offline. |
| **Editing ergonomics** | Splitting songs into per-line text inputs breaks multiline selection, paste, and deletion across line breaks. | Single unified `BasicTextField` paired with an identity-mapped `VisualTransformation` and `TextLayoutResult`-aligned trailing margin gutter so soft-wrapped lines keep accurate per-bar syllable counts and end-rhyme letters. |
| **Meter & groove visibility** | Plain text pads ignore syllable cadence and tempo placement, forcing constant app-switching to click tracks or music players. | Monospace gutter with phonetic syllable count, section target/median variance indicator, inline `/` beat-tick rendering, synthesized low-jitter `AudioTrack` metronome with tap tempo (`4/4`, `3/4`, `6/8`), local instrumental beat player with A–B section looping, and quick `.m4a` vocal scratch memos. |
| **AI quality & voice ownership** | Subscription AI lyric tools act as cliché-heavy ghostwriters (*"neon shadows echoing in the static"*), lock users into proprietary billing, ignore writer style, and routinely miscount syllables. | **BYOK** support for **OpenAI**, **Anthropic**, and **Custom OpenAI-compatible** endpoints (OpenRouter, Ollama, LM Studio) with Android Keystore AES-256-GCM key storage, live model fetching, customizable voice instructions, editable banned-cliché guardrails, surgical line/selection editor actions, and **local phonetic verification** counting exact syllables and flagging cliché matches on every returned option. |
| **Cut lines & revision safety** | Songs routinely leave strong alternate couplets orphaned, while updates/account glitches in cloud-gated apps (notably complained about with Rhymer's Block) have caused permanent lyric loss. | Local-first SQLite storage with debounced autosave, manual & automatic **version snapshots** with line-diff preview and one-tap restore, per-song **Alt Bars scratchpad**, plus open **Markdown with YAML frontmatter** (`.md`), plain text (`.txt`), and full `.json` vault import/export. |
| **Noise & paywalls** | Social feeds attract spam and distraction; essentials like folders and syllable counts sit behind recurring subscriptions. | Zero accounts, zero feeds, zero telemetry, zero ads. Folders, pins, statuses (`Scrap`, `Draft`, `Studio`, `Finished`), tags, and **Booth** teleprompter mode ship free and offline. |

## 2. Core Architecture

Single-module Kotlin + Jetpack Compose + Navigation 3 app (`com.barbook.app`, `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`) using a clean feature/layer package split and explicit manual dependency container (`BarbookContainer`):

```text
app/src/main/kotlin/com/barbook/app/
├── BarbookApp.kt                  # Application & DI container owner
├── BarbookContainer.kt            # Wires dictionary, SQLite, keystore prefs, AI client, audio
├── MainActivity.kt                # Edge-to-edge host + Navigation 3 back stack
├── model/
│   ├── SongModels.kt              # Song, SongStatus, Folder, AltBar, Snapshot, VoiceMemo
│   ├── PhoneticModels.kt          # PhoneticWord, HighlightMode, RhymeSensitivity, AnalysisResult
│   ├── SettingsModels.kt          # AppSettings, ThemeMode, EditorFont, AiProvider, ProviderConfig
│   └── AiModels.kt                # AiAction, AiRequest, AiSuggestion, AiLineAudit, AiResponse
├── phonetics/
│   ├── CmuDictionary.kt           # Lazy async loader for assets/cmudict.tsv + inverted rhyme indexes
│   ├── FallbackG2p.kt             # Deterministic English G2P + syllable estimator for OOV/slang
│   ├── PhoneticEngine.kt          # Resolves user overrides -> CMUdict -> fallback; queries exact/near/multi/consonance
│   └── LyricAnalyzer.kt           # Line tokenization, end-rhyme scheme, slant clusters, 2+ syl multi chains, meter drift
├── data/
│   ├── BarbookDatabase.kt         # ACID SQLiteOpenHelper (songs, folders, alt_bars, snapshots, voice_memos, custom_prons)
│   ├── SongRepository.kt          # Reactive StateFlow repository + first-launch authentic demo sheets + diff helper
│   ├── SecretVault.kt             # Android Keystore AES/GCM/NoPadding encryption for API keys
│   ├── SettingsRepository.kt      # Persisted preferences + per-provider encrypted config + default cliché list
│   └── PortabilityCodec.kt        # YAML-frontmatter Markdown (.md), plain text (.txt), and JSON vault serializer
├── ai/
│   └── AiStudioClient.kt          # OkHttp client for OpenAI Chat Completions, Anthropic Messages, Custom OpenAI-compat + model fetch + local phonetic scoring
├── audio/
│   └── StudioAudioEngine.kt       # Synthesized wood-click AudioTrack metronome, MediaPlayer beat A–B looper, MediaRecorder voice scratch memo handler
└── ui/
    ├── theme/                     # Color.kt, Type.kt, Theme.kt (Studio Dark, Cotton Light, 8 Risograph washes)
    ├── components/                # Shared hairline rows, section headers, lyric VisualTransformation
    ├── library/                   # LibraryScreen + LibraryViewModel (search, status/folder pills, import, row menu)
    ├── editor/                    # EditorScreen + EditorViewModel + sheets (WordInspector, AltBars, Audio, AiAssist, Snapshots, Metadata)
    ├── booth/                     # BoothScreen (keep-screen-on teleprompter with BPM-linked auto-scroll + audio bar)
    └── settings/                  # SettingsScreen (BYOK providers, model discovery, voice/clichés, typography, custom dict, backup)
```

## 3. Phonetic Engine Design

1. **Vowel Nucleus & Stress Extraction:** Every ARPAbet phoneme string splits into ordered syllables `(onset, vowel, coda, stress)`. Vowel classes collapse minor unstressed/dialect variants for slant matching (e.g., `AA/AO`, `AH/AX/ER` closeness groups, diphthong tail grouping) while preserving exact tail `(primary-stressed vowel .. final coda)` for perfect rhymes.
2. **Highlighting Modes:**
   - `Families` — highlights both internal and end-of-line rhyme families clustered within a local stanza/section window (up to ~8 lines reach so patterns feel crisp and relevant like Rhymer's Block rather than painting every `"a"`/`"the"` across the whole song). Common unstressed function words are suppressed unless placed at line end or participating in a multisyllabic chain.
   - `End` — highlights end-of-line rhyming words and assigns crisp `A B C D` scheme letters per section.
   - `Multis` — scans sliding 2-syllable and 3-syllable vowel-nucleus fingerprints across adjacent lines inside each section (spanning word boundaries — e.g., *"heavy metal"* ↔ *"steady settle"*, *"corner store"* ↔ *"quarter more"*) and paints matching phrases together.
   - `Off` — uncolored drafting ink while optionally keeping margin syllable counts.
3. **Instant Offline Lookup Strip:** Tracks the token under or directly left of the cursor selection. Queries pre-built inverted maps keyed by perfect tail, stressed vowel+coda class (near/slant), consonant skeleton (consonance), and 2-vowel tail (multi) in single-digit milliseconds off the UI thread, boosting words that share a family already active in the current stanza.

## 4. Distribution & Obtainium Readiness

- Repository root includes `obtainium.json` configured for `https://github.com/jordanwoodson/barbook` targeting GitHub Releases APK assets.
- `.github/workflows/release.yml` automatically verifies unit tests, builds the release APK on semantic version tags (`v*`), and attaches `barbook-vX.Y.Z.apk` to the GitHub Release (signing with repository keystore secrets when provided, or clearly outputting an installable signed APK).
