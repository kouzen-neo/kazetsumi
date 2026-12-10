# Small runtime fixes for gallery-dl extractors that broke after a site changed, applied before
# any extractor runs. gallery-dl's own files stay unchanged. Each fix keeps gallery-dl's result
# when it has one, so a fixed upstream release takes over by itself; remove a fix once the
# bundled gallery-dl has it.
#
# SPDX-License-Identifier: GPL-2.0-only

import logging
import re

log = logging.getLogger("kazetsumi.fixes")

# Rawkuma (December 2026): reader images are now written as <img src="..." alt="" />, while
# gallery-dl 1.32.22 only looks for <img src='...'>, so every chapter came back empty.
_RAWKUMA_IMG = re.compile(r"""<img src=["'](https?://[^"']+)["']""")


def rawkuma_images(page):
    """Reader image URLs of a Rawkuma chapter page, with either quote style."""
    return [(url, None) for url in dict.fromkeys(_RAWKUMA_IMG.findall(page))]


def _patch_rawkuma():
    from gallery_dl.extractor import rawkuma

    original = rawkuma.RawkumaChapterExtractor.images

    def images(self, page):
        found = original(self, page)
        if found:
            return found
        fixed = rawkuma_images(page)
        if fixed:
            log.info("rawkuma: %d images found by Kazetsumi's fix", len(fixed))
        return fixed

    rawkuma.RawkumaChapterExtractor.images = images


def apply():
    """Applies every fix; a fix that no longer fits the installed gallery-dl is skipped."""
    for fix in (_patch_rawkuma,):
        try:
            fix()
        except (ImportError, AttributeError) as e:
            log.warning("skipped %s: %s", fix.__name__, e)
