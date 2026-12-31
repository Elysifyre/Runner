package com.elysifyre.runner.domain

/**
 * Pulls the links out of a web page (docs/PLAN.md 12.8 "网页链接探测").
 *
 * The page is fetched by the caller (OkHttp, off the main thread); this is only the jsoup part,
 * kept free of Android so it is unit-tested: [parse] takes the HTML and the page URL and returns
 * the absolute links that appear in the page, in document order, without duplicates.
 */
object WebLinks {
    /** How many links the picker shows at most; a long page can hold hundreds. */
    const val LIMIT: Int = 200

    /** Resolves `href` against [pageUrl], keeps only links aria2 can take (`Links.isSupported`). */
    fun extract(
        html: String,
        pageUrl: String,
    ): List<String> {
        val doc = runCatching { org.jsoup.Jsoup.parse(html, pageUrl) }.getOrNull() ?: return emptyList()
        return doc
            .select("a[href], area[href]")
            // The raw attribute decides whether a link is absolute; a page-relative href is
            // skipped instead of being turned into a URL the user never saw.
            .mapNotNull { element -> Links.fromHref(element.attr("href")) }
            .distinct()
            .take(LIMIT)
    }
}
