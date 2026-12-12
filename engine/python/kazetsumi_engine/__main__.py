# Command line entry point: python -m kazetsumi_engine <command> [options] <url>
#
#   probe     is the URL supported, and by which site
#   list      manga title and chapters behind the URL
#   download  download the URL into --dest, reporting every page
#   pages     image URLs of one chapter without downloading
#   sites     every supported site (no URL needed)
#
# Every command ends with exactly one "result" event: {"ok": true} or
# {"ok": false, "kind": <cause>, "message": <text>}.
#
# SPDX-License-Identifier: GPL-2.0-only

import argparse
import logging
import sys

from . import PROTOCOL_VERSION, errors, protocol

EXIT_OK = 0
EXIT_FAILED = 1


def _parse_args(argv):
    parser = argparse.ArgumentParser(prog="kazetsumi_engine")
    parser.add_argument("command", choices=("probe", "list", "download", "pages", "sites"))
    parser.add_argument("url", nargs="?", default="")
    parser.add_argument("--dest", help="base directory for downloads")
    parser.add_argument("--archive", help="download archive file (SQLite), skips finished pages")
    parser.add_argument("--doh", action="store_true", help="resolve names with DNS-over-HTTPS")
    parser.add_argument("--proxy", help="proxy URL, for example socks5://host:port")
    parser.add_argument("--cookies", help="cookies.txt file (Netscape format)")
    parser.add_argument(
        "--shared-storage",
        action="store_true",
        help="destination is Android shared storage: write files directly (no .part files, "
        "which it refuses) and keep names valid on FAT/Windows",
    )
    args = parser.parse_args(argv)
    if args.command != "sites" and not args.url:
        parser.error(f"{args.command} needs a URL")
    if args.command == "download" and not args.dest:
        parser.error("download needs --dest")
    return args


def _configure(args):
    from gallery_dl import config

    config.clear()
    if args.dest:
        config.set((), "base-directory", args.dest)
    # gallery-dl stamps each file with the server's Last-Modified date (the upload date, often
    # months or years back). File pickers and galleries sort by that date, so a chapter
    # downloaded just now would sink below older files; keep the real download time instead.
    config.set(("downloader",), "mtime", False)
    if args.archive:
        config.set((), "archive", args.archive)
    if args.proxy:
        config.set((), "proxy", args.proxy)
    if args.cookies:
        config.set((), "cookies", args.cookies)
    if args.shared_storage:
        config.set(("downloader",), "part", False)
        config.set(("extractor",), "path-restrict", "windows")


def _list_sites(channel):
    """One "site" event per category, merging its extractor kinds."""
    from gallery_dl import extractor

    sites = {}
    for cls in extractor.extractors():
        if not cls.category:  # shared base classes of site families
            continue
        site = sites.setdefault(cls.category, {"root": "", "kinds": set()})
        site["root"] = site["root"] or (getattr(cls, "root", "") or "")
        site["kinds"].add(cls.subcategory)
    for category in sorted(sites):
        site = sites[category]
        channel.emit("site", site=category, url=site["root"], kinds=sorted(site["kinds"]))


def _run(args, channel, collector):
    from gallery_dl import extractor

    from . import jobs

    if args.command == "sites":
        _list_sites(channel)
        return None

    extr = extractor.find(args.url)
    if extr is None:
        return errors.UNSUPPORTED, f"No site supports {args.url}"
    channel.emit("extractor", site=extr.category, kind=extr.subcategory)
    if args.command == "probe":
        return None

    if args.command == "list":
        list_job = jobs.ListJob(extr, channel)
        status = list_job.run()
        if list_job.chapters == 0 and not collector.messages:
            return errors.NOT_FOUND, "No chapters found"
    elif args.command == "pages":
        pages_job = jobs.PagesJob(extr, channel)
        status = pages_job.run()
        if pages_job.pages == 0 and not collector.messages:
            return errors.NOT_FOUND, "No pages found"
    else:
        jobs.ReportingDownloadJob.channel = channel
        download_job = jobs.ReportingDownloadJob(extr)
        status = download_job.run()
        if download_job.written == 0 and download_job.skipped == 0 and not collector.messages and not status:
            return errors.NOT_FOUND, "No pages found"

    failure = collector.first_error()
    if failure:
        return failure
    if status:
        return errors.UNKNOWN, f"gallery-dl finished with status {status}"
    return None


def main(argv=None):
    channel = protocol.redirect()
    args = _parse_args(sys.argv[1:] if argv is None else argv)
    collector = errors.ErrorCollector()
    logging.basicConfig(level=logging.INFO, stream=sys.stderr,
                        format="%(name)s: %(levelname)s: %(message)s")
    logging.getLogger().addHandler(collector)

    from gallery_dl import __version__ as gallery_dl_version
    channel.emit("hello", protocol=PROTOCOL_VERSION, gallery_dl=gallery_dl_version,
                 python=sys.version.split()[0])

    if args.doh:
        import certifi

        from . import doh
        doh.install(certifi.where())

    from . import site_fixes
    site_fixes.apply()

    _configure(args)
    try:
        failure = _run(args, channel, collector)
    except Exception as exc:  # report, never crash silently: the app needs a result event
        logging.getLogger("kazetsumi").exception("engine failed")
        failure = errors.classify(repr(exc)), repr(exc)

    if failure:
        kind, message = failure
        channel.emit("result", ok=False, kind=kind, message=message)
        return EXIT_FAILED
    channel.emit("result", ok=True)
    return EXIT_OK


if __name__ == "__main__":
    sys.exit(main())
