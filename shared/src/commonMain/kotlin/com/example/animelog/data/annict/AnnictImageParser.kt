package com.example.animelog.data.annict

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Document

/**
 * Work images hosted by Annict itself (image.annict.com, resized copies of the images Annict keeps for
 * each work). The API's `recommendedImageUrl` is a URL saved by an old task from the official site's
 * og:image or the Twitter avatar (rails/lib/tasks/work_image.rake, Deprecated::SnsImageService), which is
 * empty or no longer loads for most works; the website shows these copies instead.
 */
object AnnictImageParser {
    private const val HOST = "https://image.annict.com/"

    /** The work page's og:image (640x853 on 2026-12-31), or null when the page has no Annict image. */
    fun workPageImage(doc: Document): String? =
        doc.selectFirst("meta[property=og:image]")?.attr("content")?.takeIf { it.startsWith(HOST) }

    fun workPageImage(html: String): String? = workPageImage(Ksoup.parse(html))

    /**
     * annictId -> image URL from a season page (https://annict.com/works/<season>?page=<n>, 30 cards).
     * Each card is `.c-work-card` with `<a href="/works/<id>">` and a `<picture>`; the JPEG `<source>`'s
     * 2x entry (328x437) is taken, else the `<img src>` (164x218).
     */
    fun seasonPageImages(html: String): Map<Int, String> {
        val out = mutableMapOf<Int, String>()
        for (card in Ksoup.parse(html).select(".c-work-card")) {
            val id = card.selectFirst("a[href^=/works/]")?.attr("href")?.removePrefix("/works/")?.toIntOrNull() ?: continue
            val srcset = card.selectFirst("source[type=image/jpeg]")?.attr("srcset").orEmpty()
            val twoX = srcset.split(",").map { it.trim() }.firstOrNull { it.endsWith(" 2x") }?.removeSuffix(" 2x")?.trim()
            val url = (twoX ?: card.selectFirst("img")?.attr("src"))?.takeIf { it.startsWith(HOST) } ?: continue
            out[id] = url
        }
        return out
    }
}
