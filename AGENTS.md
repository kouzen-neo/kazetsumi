# AGENTS.md: Kazetsumi

Instructions for coding agents and contributors. Kazetsumi is an Android manga downloader built
around gallery-dl. Read `docs/architecture.md` and `docs/design.md` before changing code.

## Rules

1. gallery-dl always runs in a separate process (`libkzpy.so`). Never load Python into the app
   process: gallery-dl is GPL-2.0-only and the app's libraries are Apache-2.0.
2. Do not copy code from other projects unless its licence is compatible; keep its header.
3. Commits: a conventional subject (`feat:`, `fix:`, `refactor:`, `docs:`, `chore:`) and a short
   bullet body. One purpose per commit.
4. Never commit keystores, `keystore.properties`, `.env`, signing keys, or the generated engine
   files (`app/src/main/engine-generated/`).
5. Everything in the repository is English: code, comments, docs, UI strings.
6. No magic numbers: sizes go in `ui/theme/Dimens.kt`, timeouts and limits in named constants.
   No dead code, no commented-out code, no swallowed exceptions.
7. Cards and banners stay plain like list rows; no tinted (`primaryContainer`) backgrounds.
8. Browse sources belong in the `kazetsumi-sources` repository, not in this app.

## Build and test

```sh
git submodule update --init
tools/prepare-engine.sh                               # after any change under engine/
./gradlew testDebugUnitTest assembleDebug -PabiFilter=x86_64
python3 -m unittest discover -s engine/python/tests -t engine/python
```

Test UI changes on an x86_64 emulator, then on an arm64 phone
(`./gradlew assembleRelease -PabiFilter=arm64-v8a`).
