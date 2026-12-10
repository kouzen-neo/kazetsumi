package com.kazetsumi.app.browser

/**
 * The parts of AdGuard / Adblock Plus filter syntax a WebView can apply without a content
 * blocker engine: whole-host network rules (`||host^`), their exceptions (`@@||host^`) and
 * element hiding (`##selector`, `example.com##selector`). Rules limited to some sites
 * (`$domain=`), rewriting rules, scriptlets and extended selectors are skipped, so a rule is
 * either applied as written or not at all.
 */
class FilterRules(
    private val blockedHosts: Set<String>,
    private val allowedHosts: Set<String>,
    private val siteSelectors: Map<String, List<String>>,
    private val genericSelectors: List<String>,
) {
    val hostRuleCount get() = blockedHosts.size
    val hidingRuleCount get() = genericSelectors.size + siteSelectors.values.sumOf { it.size }

    fun isBlockedHost(host: String): Boolean = !matches(host, allowedHosts) && matches(host, blockedHosts)

    /** CSS hiding every matching element on [host]; one rule per selector, so a selector the
     * WebView does not understand only drops itself. */
    fun hidingCss(host: String): String {
        val selectors = genericSelectors + suffixes(host).flatMap { siteSelectors[it].orEmpty() }
        return selectors.joinToString("\n") { "$it{display:none!important}" }
    }

    private fun matches(
        host: String,
        set: Set<String>,
    ) = suffixes(host).any { it in set }

    /** "a.b.example.com" -> itself, "b.example.com", "example.com", "com". */
    private fun suffixes(host: String): Sequence<String> =
        generateSequence(host.lowercase()) { current -> current.substringAfter('.', "").takeIf { it.isNotEmpty() } }

    class Builder {
        private val blocked = HashSet<String>()
        private val allowed = HashSet<String>()
        private val site = HashMap<String, MutableList<String>>()
        private val generic = LinkedHashSet<String>()

        fun addHosts(hosts: Iterable<String>) = apply { blocked += hosts }

        fun addLines(lines: Sequence<String>) =
            apply {
                for (raw in lines) addLine(raw.trim())
            }

        private fun addLine(line: String) {
            if (line.isEmpty() || line[0] == '!' || line[0] == '[') return
            val hiding = HIDING.matchEntire(line)
            if (hiding != null) {
                val (domains, selector) = hiding.destructured
                if (!usableSelector(selector)) return
                if (domains.isEmpty()) {
                    generic += selector
                } else if ('~' !in domains) {
                    domains
                        .split(
                            ',',
                        ).filter { it.isNotEmpty() && '*' !in it }
                        .forEach { site.getOrPut(it) { mutableListOf() } += selector }
                }
                return
            }
            val network = NETWORK.matchEntire(line) ?: return
            val (exception, host, options) = network.destructured
            if (options.split(',').any { it.isNotEmpty() && it !in PLAIN_OPTIONS }) return
            if (exception.isEmpty()) blocked += host else allowed += host
        }

        fun build() = FilterRules(blocked, allowed, site, generic.toList())

        private fun usableSelector(selector: String) =
            selector.isNotBlank() && EXTENDED.none { it in selector } && '{' !in selector && '}' !in selector
    }

    companion object {
        private val NETWORK = Regex("""^(@@)?\|\|([a-z0-9][a-z0-9.-]*\.[a-z0-9-]+)\^(?:\$(.*))?$""")
        private val HIDING = Regex("""^([a-z0-9.,~*-]*)##(.+)$""")

        /** Options that only narrow which requests a host rule applies to, never whether the host is an ad host. */
        private val PLAIN_OPTIONS =
            setOf(
                "third-party",
                "3p",
                "script",
                "image",
                "stylesheet",
                "subdocument",
                "frame",
                "xmlhttprequest",
                "xhr",
                "media",
                "font",
                "object",
                "ping",
                "websocket",
                "other",
                "popup",
                "all",
                "document",
                "important",
            )

        /** Procedural or AdGuard-only selector syntax CSS cannot express. */
        private val EXTENDED =
            listOf(
                ":-abp-",
                ":has-text",
                ":contains",
                ":xpath",
                ":style",
                ":remove",
                ":matches-",
                ":upward",
                ":min-text-length",
                ":watch-attr",
                ":nth-ancestor",
                ":others",
                ":if",
                "+js(",
            )
    }
}
