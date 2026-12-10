#!/usr/bin/env python3
"""Build the engine's Python archives for the APK.

    build_engine_zips.py stdlib <python prefix lib dir> <out.zip> <sysconfigdata dir>...
    build_engine_zips.py site <out.zip> <engine package dir> <wheel>...

Every module is stored with an unchecked-hash .pyc next to its source, so the device never
compiles at start-up. The .pyc files need the same Python minor version as the bundled
CPython; the script refuses to run otherwise.
"""

import importlib.util
import io
import logging
import py_compile
import sys
import tempfile
import zipfile
from pathlib import Path

PYTHON_MINOR = (3, 14)
# Not needed by gallery-dl and large: tests, GUI, IDE, packaging tools.
STDLIB_SKIP_DIRS = {
    "test", "idlelib", "tkinter", "turtledemo", "ensurepip", "lib-dynload",
    "site-packages", "__pycache__", "venv", "pydoc_data", "config-3.14-x86_64-linux-android",
    "config-3.14-aarch64-linux-android",
}
SKIP_SUFFIXES = {".pyc", ".exe", ".a"}

log = logging.getLogger("build_engine_zips")


def _pyc_bytes(source_path, archive_name):
    with tempfile.TemporaryDirectory() as tmp:
        target = Path(tmp) / "module.pyc"
        py_compile.compile(
            str(source_path), cfile=str(target), dfile=archive_name, doraise=True,
            invalidation_mode=py_compile.PycInvalidationMode.UNCHECKED_HASH,
        )
        return target.read_bytes()


def _add_tree(archive, root, prefix, skip_dirs=frozenset()):
    for path in sorted(root.rglob("*")):
        relative = path.relative_to(root)
        if any(part in skip_dirs for part in relative.parts) or path.is_dir():
            continue
        if path.suffix in SKIP_SUFFIXES:
            continue
        name = f"{prefix}{relative.as_posix()}"
        archive.write(path, name)
        if path.suffix == ".py":
            pyc_name = name[:-3] + ".pyc"
            try:
                archive.writestr(pyc_name, _pyc_bytes(path, name))
            except py_compile.PyCompileError as exc:
                # A few stdlib files are only valid on other platforms; keep their source.
                log.warning("not compiled: %s (%s)", name, exc.msg.splitlines()[-1])


def build_stdlib(lib_dir, out_zip, sysconfig_dirs):
    with zipfile.ZipFile(out_zip, "w", zipfile.ZIP_DEFLATED) as archive:
        _add_tree(archive, Path(lib_dir), "", STDLIB_SKIP_DIRS)
        # The sysconfig data module is named per architecture; ship every ABI's copy.
        names = set(archive.namelist())
        for directory in sysconfig_dirs:
            for path in Path(directory).glob("_sysconfigdata_*.py"):
                if path.name not in names:
                    archive.write(path, path.name)
                    archive.writestr(path.stem + ".pyc", _pyc_bytes(path, path.name))


def build_site(out_zip, package_dir, wheels):
    with tempfile.TemporaryDirectory() as tmp:
        staging = Path(tmp)
        for wheel in wheels:
            with zipfile.ZipFile(wheel) as source:
                source.extractall(staging)
        package = Path(package_dir)
        with zipfile.ZipFile(out_zip, "w", zipfile.ZIP_DEFLATED) as archive:
            _add_tree(archive, staging, "")
            _add_tree(archive, package, f"{package.name}/", {"__pycache__"})


def main(argv):
    logging.basicConfig(level=logging.INFO, format="%(name)s: %(message)s")
    if sys.version_info[:2] != PYTHON_MINOR:
        log.error("needs Python %d.%d to match the bundled CPython, found %s",
                  *PYTHON_MINOR, sys.version.split()[0])
        return 1
    if len(argv) >= 3 and argv[0] == "stdlib":
        build_stdlib(argv[1], argv[2], argv[3:])
    elif len(argv) >= 3 and argv[0] == "site":
        build_site(argv[1], argv[2], argv[3:])
    else:
        log.error(__doc__)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
