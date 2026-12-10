# Security policy

Please report security problems privately through GitHub: the repository's **Security** tab,
**Report a vulnerability**. Do not open a public issue.

Useful to include: the app version (More, About), Android version, what an attacker can do, and
steps to reproduce.

Areas that matter most:

- Source packs: the app loads them as code, so anything that lets an unsigned or foreign pack
  load is critical.
- The engine process and engine updates from PyPI (SHA-256 checks, rollback).
- The built-in browser: cookies handed to gallery-dl, file downloads, redirects.

Only the latest release gets fixes.
