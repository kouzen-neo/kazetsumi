# gallery-dl jobs that report to the app instead of printing.
#
# SPDX-License-Identifier: GPL-2.0-only

import datetime
import os

from gallery_dl import job

CHAPTER_FIELDS = ("chapter", "chapter_minor", "title", "lang", "volume", "count", "date")

# Keep directory and filename components safely below Android/FAT 255-byte limits.
MAX_NAME_BYTES = 120
_CLAMPED_FIELDS = ("manga", "title")


def _serialize_value(value):
    if isinstance(value, (datetime.datetime, datetime.date)):
        return value.isoformat()
    return value


def _chapter_fields(kwdict):
    return {
        key: _serialize_value(kwdict[key])
        for key in CHAPTER_FIELDS
        if kwdict.get(key) not in (None, "")
    }


def _truncate_utf8(text, max_bytes=MAX_NAME_BYTES):
    encoded = text.encode("utf-8")
    if len(encoded) <= max_bytes:
        return text
    return encoded[:max_bytes].decode("utf-8", errors="ignore").rstrip(" ._-")


def clamp_path_fields(kwdict, max_bytes=MAX_NAME_BYTES):
    """Shorten overly long title fields in place so generated paths fit Android storage limits."""
    for field in _CLAMPED_FIELDS:
        value = kwdict.get(field)
        if isinstance(value, str) and len(value.encode("utf-8")) > max_bytes:
            kwdict[field] = _truncate_utf8(value, max_bytes)


def directory_has_files(path):
    """True when [path] exists and already contains at least one file."""
    if not path or not os.path.isdir(path):
        return False
    try:
        with os.scandir(path) as entries:
            return any(entry.is_file() for entry in entries)
    except OSError:
        return False


def _http_headers(extr, kwdict):
    headers = {}
    extra = kwdict.get("_http_headers")
    if isinstance(extra, dict):
        for key, value in extra.items():
            if value:
                headers[str(key)] = str(value)
    if "Referer" not in headers and "referer" not in headers:
        referer = getattr(extr, "page_url", None) or getattr(extr, "root", None)
        if referer:
            headers["Referer"] = str(referer)
    return headers


class ListJob(job.Job):
    """Lists the chapters behind a URL without downloading anything.

    A series URL queues one URL per chapter. A chapter URL yields its own directory
    metadata, which is reported as a single chapter.
    """

    def __init__(self, extr, channel):
        super().__init__(extr)
        self._channel = channel
        self._url = extr.url
        self._manga_sent = False
        self._directory_seen = False
        self.chapters = 0

    def _send_manga(self, kwdict):
        if self._manga_sent:
            return
        self._manga_sent = True
        self._channel.emit("manga", title=kwdict.get("manga") or kwdict.get("title") or "",
                           site=self.extractor.category)

    def handle_queue(self, url, kwdict):
        self._send_manga(kwdict)
        self.chapters += 1
        self._channel.emit("chapter", url=url, **_chapter_fields(kwdict))

    def handle_directory(self, kwdict):
        if self._directory_seen:
            return
        self._directory_seen = True
        self._send_manga(kwdict)
        self.chapters += 1
        self._channel.emit("chapter", url=self._url, **_chapter_fields(kwdict))

    def handle_url(self, url, kwdict):
        """Page URLs are not needed for a chapter list."""


class PagesJob(job.Job):
    """Lists the image URLs of one chapter without downloading them."""

    def __init__(self, extr, channel):
        super().__init__(extr)
        self._channel = channel
        self.pages = 0

    def handle_url(self, url, kwdict):
        self.pages += 1
        self._channel.emit(
            "page_url",
            page=kwdict.get("page") or kwdict.get("num") or self.pages,
            count=kwdict.get("count") or 0,
            url=url,
            headers=_http_headers(self.extractor, kwdict),
        )


class ReportingDownloadJob(job.DownloadJob):
    """A normal gallery-dl download that reports every page it finishes or skips."""

    channel = None

    def __init__(self, extr, parent=None):
        super().__init__(extr, parent)
        self.written = 0
        self.skipped = 0

    def handle_directory(self, kwdict):
        clamp_path_fields(kwdict)
        super().handle_directory(kwdict)
        directory = getattr(self.pathfmt, "realdirectory", None) or self.pathfmt.directory
        # If the chapter folder is missing or empty, ignore stale entries in the download archive
        # so a chapter deleted from Library or storage downloads again cleanly.
        if self.archive is not None and not directory_has_files(directory):
            self.archive = None
        self.channel.emit("directory", path=directory)

    def handle_url(self, url, kwdict):
        clamp_path_fields(kwdict)
        skipped_before = self._skipcnt
        super().handle_url(url, kwdict)
        path = getattr(self.pathfmt, "realpath", None) or self.pathfmt.path
        exists = bool(path) and os.path.exists(path)
        # A page found in the download archive returns before its path is built.
        in_archive = not exists and self.archive is not None and bool(self.archive.check(kwdict))
        skipped = self._skipcnt > skipped_before or in_archive
        if exists:
            self.written += 1
        elif skipped:
            self.skipped += 1
        self.channel.emit(
            "page",
            page=kwdict.get("page") or kwdict.get("num") or 0,
            count=kwdict.get("count") or 0,
            path=path if exists else "",
            skipped=skipped,
            ok=exists or skipped,
        )
