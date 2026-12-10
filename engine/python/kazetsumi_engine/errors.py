# Turns gallery-dl error messages into a small set of causes the app can explain.
#
# gallery-dl catches exceptions inside Job.run() and only logs them, so the engine
# collects ERROR records from the logging system and classifies their text.
#
# SPDX-License-Identifier: GPL-2.0-only

import logging
import re

UNSUPPORTED = "unsupported"
DNS = "dns"
BLOCKED_CONNECTION = "blocked_connection"
BLOCKED_TLS = "blocked_tls"
CLOUDFLARE = "cloudflare"
LOGIN_REQUIRED = "login_required"
NOT_FOUND = "not_found"
SITE_CHANGED = "site_changed"
NETWORK = "network"
UNKNOWN = "unknown"

# Checked in order; the first match wins.
_RULES = (
    (UNSUPPORTED, r"NoExtractorError|Unsupported URL|No suitable extractor|No site supports"),
    (CLOUDFLARE, r"ChallengeError|Cloudflare|cf-ray|DDoS-Guard"),
    (LOGIN_REQUIRED, r"AuthRequired|AuthenticationError|AuthorizationError|login required|401 Unauthorized"),
    (NOT_FOUND, r"NotFoundError|404 Not Found|'404'"),
    (DNS, r"NameResolutionError|Failed to resolve|Name or service not known|getaddrinfo failed|DoH lookup failed"),
    (BLOCKED_TLS, r"UNEXPECTED_EOF_WHILE_READING|EOF occurred in violation of protocol|Connection reset by peer|SSLError"),
    (BLOCKED_CONNECTION, r"Connection refused|NewConnectionError"),
    (NETWORK, r"Timeout|timed out|Network is unreachable|ConnectionError|RemoteDisconnected"),
    (SITE_CHANGED, r"JSONDecodeError|unexpected error occurred|KeyError|IndexError|AttributeError|TypeError"),
)
_COMPILED = tuple((kind, re.compile(pattern, re.IGNORECASE)) for kind, pattern in _RULES)


def classify(message):
    """Return the cause for one error message."""
    for kind, pattern in _COMPILED:
        if pattern.search(message):
            return kind
    return UNKNOWN


class ErrorCollector(logging.Handler):
    """Keeps the ERROR records gallery-dl logs while a job runs."""

    def __init__(self):
        super().__init__(level=logging.ERROR)
        self.messages = []

    def emit(self, record):
        self.messages.append(record.getMessage())

    def first_error(self):
        """(kind, message) of the first error, or None when nothing failed."""
        if not self.messages:
            return None
        message = self.messages[0]
        return classify(message), message
