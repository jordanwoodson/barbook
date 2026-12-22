# Working on Barbook

A local-first Android lyric-writing studio: live phonetic rhyme highlighting, syllable margins, beat
tools and bring-your-own-key AI line editing. `README.md` lists the features,
`docs/research-and-plan.md` has the reasons and the technical design, and every visual decision
follows `DESIGN.md`.

- Check before pushing: `scripts/verify` (JDK 21, Android SDK 36). It runs
  `:app:testDebugUnitTest :app:lintRelease :app:assembleRelease` and prints only the result; the full
  log is in the file it names. `scripts/verify <gradle args>` runs other tasks the same way. Use it
  for every Gradle run, never a raw `./gradlew`.
- There are no screenshot tests and no Maestro flows here: a change to a screen needs an emulator.
- Devices: read `~/projects/android/AGENTS.md` before using an emulator or the phone. It has the rules
  for `android-emu` and `android-phone` that every Android repo here shares.
- There is no `.debug` application id: a debug build is `com.barbook.app` too, so it can't be
  installed beside the release.

## Releases

- Unlike the other repos here, a push to `main` publishes nothing. A pushed `v*` tag does
  (`.github/workflows/release.yml`), and Obtainium picks it up. Raise `versionCode` and `versionName`
  in `app/build.gradle.kts` by hand first.
- Never change the release signing key: Android only installs updates signed with the same certificate.
  The key is in `~/.local/share/barbook` and in the `BARBOOK_*` repository secrets. The workflow
  checks the certificate's SHA-256 before publishing.
- v1.0.2 and v1.1.0 were debug builds signed with throwaway keys. v1.1.1 is the first release with
  the permanent key, and the first built with R8, so test a release build, not only a debug one.
- To build a signed release here: `(set -a; . ~/.local/share/barbook/signing.env; scripts/verify)`.

## Code

One module, `app/`, Kotlin and Compose, under `app/src/main/kotlin/com/barbook/app`:

- `phonetics/`: the CMU dictionary (`assets/cmudict.tsv`), the fallback for words it lacks, and the
  rhyme, syllable and scheme analysis.
- `data/`: the SQLite vault, import and export, settings, and the API keys (`SecretVault`).
- `ai/`: the client for the AI providers; the provider presets are in `model/SettingsModels.kt`.
- `audio/`: click track, beat playback and voice takes.
- `ui/`: the library, editor, booth and settings screens, and the theme.
