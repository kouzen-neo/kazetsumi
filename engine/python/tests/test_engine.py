# Unit tests for the engine's pure functions. Run from the repository root:
#   python3 -m unittest discover -s engine/python/tests -t engine/python
#
# SPDX-License-Identifier: GPL-2.0-only

import datetime
import os
import tempfile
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


class JobsHelpersTest(unittest.TestCase):
    def test_clamp_path_fields_shortens_long_titles_safely(self):
        # Test jobs helpers without needing gallery_dl installed on the test host.
        import sys
        import types

        fake_gdl = types.ModuleType("gallery_dl")
        fake_job = types.ModuleType("gallery_dl.job")
        fake_job.Job = object
        fake_job.DownloadJob = object
        fake_gdl.job = fake_job
        prev_gdl = sys.modules.get("gallery_dl")
        prev_job = sys.modules.get("gallery_dl.job")
        sys.modules["gallery_dl"] = fake_gdl
        sys.modules["gallery_dl.job"] = fake_job
        try:
            from kazetsumi_engine import jobs

            long_ascii = "A" * 200
            long_utf8 = "風" * 80  # 240 UTF-8 bytes
            kw = {"manga": long_ascii, "title": long_utf8, "chapter": 1}
            jobs.clamp_path_fields(kw)
            self.assertLessEqual(len(kw["manga"].encode("utf-8")), jobs.MAX_NAME_BYTES)
            self.assertLessEqual(len(kw["title"].encode("utf-8")), jobs.MAX_NAME_BYTES)

            fields = jobs._chapter_fields({
                "chapter": 5,
                "date": datetime.datetime(2026, 12, 11, 9, 53, tzinfo=datetime.timezone.utc),
            })
            self.assertEqual(fields["date"], "2026-12-11T09:53:00+00:00")

            with tempfile.TemporaryDirectory() as tmp:
                self.assertFalse(jobs.directory_has_files(tmp))
                with open(os.path.join(tmp, "1.jpg"), "wb") as f:
                    f.write(b"x")
                self.assertTrue(jobs.directory_has_files(tmp))
                self.assertFalse(jobs.directory_has_files(os.path.join(tmp, "missing")))
        finally:
            if prev_gdl is None:
                sys.modules.pop("gallery_dl", None)
            else:
                sys.modules["gallery_dl"] = prev_gdl
            if prev_job is None:
                sys.modules.pop("gallery_dl.job", None)
            else:
                sys.modules["gallery_dl.job"] = prev_job
