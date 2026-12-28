package com.trangnx.ttsbrowser.data.repo

/** Lower-cased host without a leading `www.`, so `www.site.com` and `site.com` share rules. */
internal fun hostOf(url: String): String? =
    hostRegex.find(url.trim())?.groupValues?.get(1)
        ?.lowercase()
        ?.removePrefix("www.")
        ?.takeIf { it.isNotEmpty() }

// Regex rather than java.net.URI: page URLs may contain characters URI rejects.
private val hostRegex = Regex("^https?://(?:[^/?#@]*@)?(\\[[^\\]]+]|[^/?#:]+)", RegexOption.IGNORE_CASE)
