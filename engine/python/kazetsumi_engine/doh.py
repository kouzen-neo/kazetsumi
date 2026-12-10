# DNS-over-HTTPS for every connection the engine makes.
#
# Indonesian ISPs block many manga sites by answering DNS queries with a block page
# address. Resolving names through a DoH server reached by IP address avoids that.
# Sites blocked by SNI inspection still need a proxy or VPN.
#
# SPDX-License-Identifier: GPL-2.0-only

import ipaddress
import json
import socket
import ssl
import threading
import time
import urllib.parse
import urllib.request

# JSON DoH endpoints reached by IP address, so no DNS lookup is needed to use them.
DEFAULT_SERVERS = (
    "https://1.1.1.1/dns-query",
    "https://8.8.8.8/resolve",
)
LOOKUP_TIMEOUT_SECONDS = 10
MIN_CACHE_SECONDS = 60
RECORD_TYPE_A = 1

_original_getaddrinfo = socket.getaddrinfo


def parse_answer(payload):
    """IPv4 addresses and the smallest TTL from a JSON DoH response."""
    answers = [a for a in payload.get("Answer", []) if a.get("type") == RECORD_TYPE_A]
    addresses = [a["data"] for a in answers]
    ttl = min((a.get("TTL", MIN_CACHE_SECONDS) for a in answers), default=MIN_CACHE_SECONDS)
    return addresses, max(ttl, MIN_CACHE_SECONDS)


def _is_ip_literal(host):
    try:
        ipaddress.ip_address(host)
    except ValueError:
        return False
    return True


class Resolver:
    def __init__(self, servers, ssl_context):
        self._servers = servers
        self._ssl_context = ssl_context
        self._cache = {}
        self._lock = threading.Lock()

    def _query(self, server, host):
        url = server + "?" + urllib.parse.urlencode({"name": host, "type": "A"})
        request = urllib.request.Request(url, headers={"accept": "application/dns-json"})
        with urllib.request.urlopen(request, timeout=LOOKUP_TIMEOUT_SECONDS,
                                    context=self._ssl_context) as response:
            return parse_answer(json.load(response))

    def resolve(self, host):
        now = time.monotonic()
        with self._lock:
            cached = self._cache.get(host)
            if cached and cached[1] > now:
                return cached[0]
        errors = []
        for server in self._servers:
            try:
                addresses, ttl = self._query(server, host)
            except (OSError, ValueError) as exc:
                errors.append(f"{server}: {exc}")
                continue
            if addresses:
                with self._lock:
                    self._cache[host] = (addresses, now + ttl)
                return addresses
            errors.append(f"{server}: no A record")
        raise socket.gaierror(socket.EAI_NONAME, f"DoH lookup failed for {host} ({'; '.join(errors)})")

    def getaddrinfo(self, host, port, family=0, type=0, proto=0, flags=0):
        if host is None or _is_ip_literal(host) or host == "localhost":
            return _original_getaddrinfo(host, port, family, type, proto, flags)
        results = []
        for address in self.resolve(host):
            results.extend(_original_getaddrinfo(address, port, socket.AF_INET, type, proto, flags))
        return results


def install(ca_file, servers=DEFAULT_SERVERS):
    """Route every later name lookup in this process through DoH."""
    resolver = Resolver(servers, ssl.create_default_context(cafile=ca_file))
    socket.getaddrinfo = resolver.getaddrinfo
    return resolver
