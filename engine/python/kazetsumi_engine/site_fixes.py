# Small runtime fixes for gallery-dl extractors that broke after a site changed, applied before
# any extractor runs. gallery-dl's own files stay unchanged. Each fix keeps gallery-dl's result
# when it has one, so a fixed upstream release takes over by itself; remove a fix once the
# bundled gallery-dl has it.
#
# SPDX-License-Identifier: GPL-2.0-only

import logging

log = logging.getLogger("kazetsumi.fixes")

# Functions that each patch one extractor; empty while gallery-dl needs no fix.
FIXES = ()


def apply():
    """Applies every fix; a fix that no longer fits the installed gallery-dl is skipped."""
    for fix in FIXES:
        try:
            fix()
        except (ImportError, AttributeError) as e:
            log.warning("skipped %s: %s", fix.__name__, e)
