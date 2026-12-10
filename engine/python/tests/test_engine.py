# Unit tests for the engine's pure functions. Run from the repository root:
#   python3 -m unittest discover -s engine/python/tests -t engine/python
#
# SPDX-License-Identifier: GPL-2.0-only

import unittest

from kazetsumi_engine import doh, errors, site_fixes


class ClassifyTest(unittest.TestCase):
    CASES = {
        "No site supports https://example.com/x": errors.UNSUPPORTED,
        "HttpError:  NewConnectionError: Failed to establish a new connection: "
        "[Errno 111] Connection refused": errors.BLOCKED_CONNECTION,
        "HttpError:  SSLError: UNEXPECTED_EOF_WHILE_READING] EOF occurred in violation "
        "of protocol (_ssl.c:1085)": errors.BLOCKED_TLS,
        "HttpError:  NameResolutionError: Failed to resolve 'api.weebdex.org'": errors.DNS,
        "ChallengeError: Cloudflare challenge": errors.CLOUDFLARE,
        "AuthRequired: 'username & password' needed": errors.LOGIN_REQUIRED,
        "NotFoundError: Requested chapter could not be found": errors.NOT_FOUND,
        "An unexpected error occurred: JSONDecodeError - Expecting value": errors.SITE_CHANGED,
        "Read timed out. (read timeout=30)": errors.NETWORK,
        "something nobody expected": errors.UNKNOWN,
    }

    def test_known_messages(self):
        for message, kind in self.CASES.items():
            with self.subTest(message=message):
                self.assertEqual(errors.classify(message), kind)


class DohAnswerTest(unittest.TestCase):
    def test_keeps_a_records_and_smallest_ttl(self):
        payload = {"Answer": [
            {"type": 5, "data": "alias.example.", "TTL": 30},
            {"type": 1, "data": "203.0.113.7", "TTL": 300},
            {"type": 1, "data": "203.0.113.8", "TTL": 120},
        ]}
        self.assertEqual(doh.parse_answer(payload), (["203.0.113.7", "203.0.113.8"], 120))

    def test_short_ttl_is_raised_to_the_minimum(self):
        payload = {"Answer": [{"type": 1, "data": "203.0.113.7", "TTL": 5}]}
        self.assertEqual(doh.parse_answer(payload)[1], doh.MIN_CACHE_SECONDS)

    def test_no_answer(self):
        self.assertEqual(doh.parse_answer({"Status": 3}), ([], doh.MIN_CACHE_SECONDS))


if __name__ == "__main__":
    unittest.main()


class SiteFixesTest(unittest.TestCase):
    def test_rawkuma_reads_both_quote_styles_once(self):
        page = (
            '<img alt="Cover" class="wp-post-image" src="https://example.org/cover.jpg">'
            '<img src="https://cdn.example.org/t/1.jpg" alt="" />'
            "<img src='https://cdn.example.org/t/2.jpg'>"
            '<img src="https://cdn.example.org/t/1.jpg" alt="" />'
        )
        self.assertEqual(site_fixes.rawkuma_images(page), [
            ("https://cdn.example.org/t/1.jpg", None),
            ("https://cdn.example.org/t/2.jpg", None),
        ])
