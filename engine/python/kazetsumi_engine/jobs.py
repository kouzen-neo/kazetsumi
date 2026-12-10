# gallery-dl jobs that report to the app instead of printing.
#
# SPDX-License-Identifier: GPL-2.0-only

import os

from gallery_dl import job

CHAPTER_FIELDS = ("chapter", "chapter_minor", "title", "lang", "volume", "count")


def _chapter_fields(kwdict):
    return {key: kwdict[key] for key in CHAPTER_FIELDS if kwdict.get(key) not in (None, "")}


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


class ReportingDownloadJob(job.DownloadJob):
    """A normal gallery-dl download that reports every page it finishes or skips."""

    channel = None

    def handle_directory(self, kwdict):
        super().handle_directory(kwdict)
        directory = getattr(self.pathfmt, "realdirectory", None) or self.pathfmt.directory
        self.channel.emit("directory", path=directory)

    def handle_url(self, url, kwdict):
        skipped_before = self._skipcnt
        super().handle_url(url, kwdict)
        path = getattr(self.pathfmt, "realpath", None) or self.pathfmt.path
        exists = bool(path) and os.path.exists(path)
        # A page found in the download archive returns before its path is built.
        in_archive = not exists and self.archive is not None and bool(self.archive.check(kwdict))
        skipped = self._skipcnt > skipped_before or in_archive
        self.channel.emit(
            "page",
            page=kwdict.get("page") or kwdict.get("num") or 0,
            count=kwdict.get("count") or 0,
            path=path if exists else "",
            skipped=skipped,
            ok=exists or skipped,
        )
