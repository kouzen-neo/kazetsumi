package com.kazetsumi.app.browser

/**
 * Keeps the in-app browser on the site being read. Manga sites hijack taps and timers to send
 * the whole page to ad sites; a page only moves to another site when the user tapped a real
 * link to it. Everything else is held back so the user can still open it on purpose.
 */
object RedirectGuard {
    /**
     * @param target host the page is about to load
     * @param current host of the page shown now, null before the first page
     * @param tappedLinkHost host of the link under the user's finger, if the navigation came
     *   from tapping a link
     */
    fun allows(
        target: String,
        current: String?,
        tappedLinkHost: String?,
    ): Boolean = current == null || sameSite(target, current) || (tappedLinkHost != null && sameSite(target, tappedLinkHost))

    /** Same site when one host is the other or a subdomain of it, or both share their last two labels. */
    fun sameSite(
        a: String,
        b: String,
    ): Boolean {
        val x = a.lowercase()
        val y = b.lowercase()
        return x == y || x.endsWith(".$y") || y.endsWith(".$x") || lastLabels(x) == lastLabels(y)
    }

    private fun lastLabels(host: String) = host.split('.').takeLast(2).joinToString(".")
}
