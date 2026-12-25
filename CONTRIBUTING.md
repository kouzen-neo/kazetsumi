# Contributing to Kazetsumi

Thanks for helping. This repository holds the Android app and the gallery-dl engine wrapper.
**Sites belong elsewhere**: native Browse sources live in
[`kazetsumi-sources`](https://github.com/Notko-dump/kazetsumi-sources); add or fix a site there.
Download support for a site comes from [gallery-dl](https://github.com/mikf/gallery-dl) itself.

## Set up

Either install JDK 21, Python 3.14 and the Android SDK (platform 37, build-tools 37.0.0,
NDK 26.3), or use one of the prepared environments:

```sh
nix develop                         # Nix flake dev shell
docker build -t kazetsumi .         # or the Dockerfile
```

Then:

```sh
git submodule update --init
tools/prepare-engine.sh             # CPython, gallery-dl and the launcher (SHA-256 pinned)
./gradlew testDebugUnitTest assembleDebug -PabiFilter=x86_64
python3 -m unittest discover -s engine/python/tests -t engine/python
```

## What every pull request is checked for

CI runs on every pull request and must pass before a merge:

- ktlint with the rules in `.editorconfig` (format locally with `ktlint -F`)
- engine tests, Kotlin unit tests, Android Lint, and an x86_64 debug build
- the Docker and Nix builds when those files change

A maintainer reviews every pull request as well.

## Code rules

- gallery-dl always runs in a separate process. Never load Python into the app process:
  gallery-dl is GPL-2.0-only and the app's libraries are Apache-2.0.
- One responsibility per file. No magic numbers: sizes go in `ui/theme/Dimens.kt`, timeouts and
  limits in named constants. No dead or commented-out code, no swallowed exceptions.
- Errors at boundaries (network, files, engine) get a clear message for the user.
- Use `Log`, not `println`.
- UI strings go in `res/values/strings.xml`, in English; counts use `<plurals>`.
- Cards and banners stay plain like list rows (no tinted `primaryContainer` backgrounds).
- Do not copy code from other projects unless its licence is compatible; keep its header.
- New dependencies need a reason in the pull request and a pinned version.

## Commits and pull requests

- Conventional subject (`feat:`, `fix:`, `refactor:`, `docs:`, `ci:`, `chore:`) plus a short
  bullet body. One purpose per pull request.
- UI changes: add a screenshot (light or dark) to the pull request.
- Never commit keystores, `keystore.properties`, `.env` files, or `app/src/main/engine-generated/`.

## Licence of contributions

Contributions to the app are licensed under the Apache License 2.0 (see `LICENSE`), and changes
under `engine/` under GPL-2.0-only (see `engine/LICENSE`), the same as the files they change.

## Releases (maintainers)

Add a `## [vX.Y.Z]` section to `CHANGELOG.md`, then run the Release workflow from the Actions tab
with that version (or push the tag `vX.Y.Z`). It builds signed APKs, attaches the bundled
engine wheels and uses the changelog section as the release description. Text above the section's
first `###` becomes the summary at the top of the description.

## Reporting a security problem

See [SECURITY.md](SECURITY.md). Please do not open a public issue for it.
