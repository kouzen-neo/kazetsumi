/*
 * Kazetsumi engine launcher.
 *
 * Android ships no Python executable. This is the smallest possible one: it links against
 * the official CPython for Android (libpython3.14.so) and hands control to Python's own
 * main. It is packaged as libkzpy.so so that Android extracts it into the app's native
 * library directory, the only place an app may execute files from.
 *
 * SPDX-License-Identifier: GPL-2.0-only
 */
#include <Python.h>

int main(int argc, char **argv) {
    return Py_BytesMain(argc, argv);
}
