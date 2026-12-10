# JSON-lines protocol between the engine and the app.
#
# gallery-dl prints file paths and messages to stdout, so the protocol takes over the real
# stdout file descriptor at start-up and points sys.stdout at stderr. Everything the app
# reads from stdout is then one JSON object per line.
#
# SPDX-License-Identifier: GPL-2.0-only

import json
import os
import sys
import threading


class Channel:
    """Writes protocol events to the stdout that existed before redirect()."""

    def __init__(self, stream):
        self._stream = stream
        self._lock = threading.Lock()

    def emit(self, event, **fields):
        line = json.dumps({"event": event, **fields}, ensure_ascii=False)
        with self._lock:
            self._stream.write(line + "\n")
            self._stream.flush()


def redirect():
    """Keep the original stdout for the protocol and send everything else to stderr."""
    protocol_fd = os.dup(sys.stdout.fileno())
    stream = os.fdopen(protocol_fd, "w", encoding="utf-8", buffering=1)
    os.dup2(sys.stderr.fileno(), sys.stdout.fileno())
    sys.stdout = sys.stderr
    return Channel(stream)
