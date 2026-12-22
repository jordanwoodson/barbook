# Barbook

A local-first Android lyric-writing studio with live phonetic rhyme highlighting, aligned syllable and scheme margins, tempo/beat tooling, vocal scratch memos, and bring-your-own-key (BYOK) AI line editing for **OpenAI**, **Anthropic**, and **OpenAI-compatible** endpoints (OpenRouter, Ollama, LM Studio).

No accounts, no social feeds, no subscriptions, and no lock-in.

## Why Barbook

Read the full gap research and technical design in [docs/research-and-plan.md](docs/research-and-plan.md) and visual tokens in [DESIGN.md](DESIGN.md). Highlights:

- **Offline phonetic rhyme engine** — Bundles the CMU Pronouncing Dictionary (125,938 entries, APK-compressed to ~0.9 MB, BSD-2-Clause), automatic inflection and dropped-`g` handling (`runnin'`), a rule-based grapheme-to-phoneme fallback for slang/neologisms, and per-word `"sounds like"` / ARPAbet pronunciation overrides.
- **Live inline rhyme highlighting** — Single unified document editor (`BasicTextField`) with identity-mapped `VisualTransformation` and eight muted Risograph ink washes across four modes: `Fam` (internal, end, and multisyllabic chains), `End` (end-of-line families), `Multi` (2–3 syllable vowel-sequence echoes), and `Off`.
- **Sub-pixel aligned phonetic gutter** — Monospace trailing margin tracks each logical bar's vertical offset even across soft-wrapped lines, showing phonetic syllable counts, meter-drift warnings against an explicit target or section median, and per-section end-rhyme scheme letters (`A`, `B`, `C`). Supports `[Section]` headers and dimmed `/` beat-tick markers.
- **Contextual rhyme ribbon & Word Inspector** — Single-row strip above the keyboard follows the cursor with ranked `Near`, `Exact`, `Multi`, and `Consonance` matches (tap to swap, preserving capitalization). Blank lines flip the strip to one-tap section tags (`[Verse]`, `[Chorus]`, `[Bridge]`, `/`).
- **BYOK AI line editor — never a cliché ghostwriter** — Includes **60 built-in provider presets** across Frontier labs (OpenAI, Anthropic, Google Gemini, xAI, DeepSeek, Mistral), regional/specialist model labs (Qwen, Moonshot/Kimi, Z.ai/GLM, MiniMax, Cohere, Perplexity, Upstage, StepFun, Xiaomi MiMo, Inception, Reka, AI21, Arcee), fast & sovereign open-weight inference clouds (Groq, Together, Fireworks, Cerebras, SambaNova, DeepInfra, Nebius, SiliconFlow, Novita, Hyperbolic, Chutes, Featherless, Venice, Synthetic, Baseten, Parasail, Lambda, FriendliAI, Scaleway, OVHcloud, IONOS, Infomaniak), multi-model routers & hubs (OpenRouter, Hugging Face, NVIDIA NIM, GitHub Models, Vercel AI Gateway, Requesty, Glama, NanoGPT, Poe, Azure OpenAI, Cloudflare AI, BytePlus ModelArk), and local/self-hosted runners (Ollama, LM Studio, llama.cpp, vLLM, LiteLLM Proxy, Open WebUI, Custom) — each with its own endpoint, live `/models` discovery with filtering, and encrypted key stored via Android Keystore (`AES/GCM/NoPadding`). Ships with an editable artist voice brief, an editable banned-cliché list, and surgical actions (`Punch up`, `Slant & multi`, `Next 2 bars`, `Flip line`, `Critique`, `Custom note`). Every returned option is **audited locally** for exact phonetic syllables and banned clichés before you tap `Replace`, `Insert below`, or `Stash`.
- **Tempo, beats & scratch takes** — Synthesized low-jitter `AudioTrack` click track with tap tempo (`4/4`, `3/4`, `6/8`), local instrumental beat playback with A–B section looping, and local `.m4a` voice scratch memo takes tied to each sheet.
- **Booth teleprompter mode** — Distraction-free full-screen sheet keeping the screen awake with adjustable type size, optional rhyme tinting, BPM-scaled frame-synced auto-scroll, and quick beat/click toggle.
- **Revision safety & open portability** — Local SQLite vault with autosave, per-song **Alt bars** scratchpad, manual & automatic **snapshots** with inline `+`/`−` line diffs (plus automatic safety checkpoint before restoring), folders/pins/statuses (`Scrap`, `Draft`, `Studio`, `Finished`), YAML-frontmatter Markdown (`.md`) and plain text (`.txt`) import/export, and full `.json` vault backup/restore.

## Install with Obtainium

Import [`obtainium.json`](obtainium.json) from the repository root inside Obtainium (`Import / Export` → `Obtainium import`), or track this GitHub repository URL directly:

```text
https://github.com/jordanwoodson/barbook
```

**Updating from v1.1.0 or older:** those releases were signed with temporary keys, so Android can't update them in place. Export the vault in Studio settings, uninstall Barbook, install v1.1.1 or newer, then import the vault. The vault holds songs, folders, alt bars, snapshots and custom pronunciations. It does not hold voice takes, beat files, settings or API keys, and uninstalling deletes those: Barbook has no export for voice takes, so copy any you want to keep first.

Tagged releases (`v*`) are built automatically via [`.github/workflows/release.yml`](.github/workflows/release.yml) and attach `barbook-vX.Y.Z.apk` plus its SHA-256 checksum.

### Release signing in GitHub Actions

The workflow signs tagged APKs with the release keystore in these repository secrets. It stops without them, and when the APK's certificate is not the one named in `CERT_SHA256`:

- `BARBOOK_KEYSTORE_BASE64`
- `BARBOOK_KEYSTORE_PASSWORD`
- `BARBOOK_KEY_ALIAS`
- `BARBOOK_KEY_PASSWORD`

## Build locally

Requires JDK 21 and Android SDK platform 36 (`minSdk = 26`).

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

## License & Notices

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for CMUdict (BSD-2-Clause) and bundled typeface licenses (Source Serif 4, DM Sans, JetBrains Mono — SIL OFL 1.1).
