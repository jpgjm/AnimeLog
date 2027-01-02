package com.example.animelog.data.annict

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.nodes.Node
import com.fleeksoft.ksoup.nodes.TextNode

/**
 * Reads the synopsis from an Annict work page (https://annict.com/works/<annictId>).
 * The API has no synopsis field, and API terms section 8 allows reading work information the API lacks
 * from the website (robots.txt and the rate limit apply).
 *
 * Page structure (rails/app/views/works/show.html.erb, checked on 2026-12-30):
 *   <div class="container"><h2>SYNOPSIS_JA</h2></div>    heading ("Synopsis (ja)" on en.annict.com)
 *   <div class="container"><div class="card"><div class="card-body">
 *     <div class="c-body"><div class="c-body__content"><p>...<br />...</p></div> ... "read more" button ... </div>
 *     <div class="text-end text-muted">SOURCE_JA: <source></div>
 * Records further down use .c-body__content too, so the heading is the anchor.
 */
object SynopsisParser {
    /** Annict's Japanese labels, written as escapes to keep the source ASCII: "synopsis" and "source". */
    private const val SYNOPSIS_JA = "\u3042\u3089\u3059\u3058"
    private const val SOURCE_JA = "\u5f15\u7528\u5143"
    private val headings = setOf(SYNOPSIS_JA)
    private val sourcePrefix = Regex("^($SOURCE_JA|Source)\\s*[:\uff1a]\\s*")

    fun parse(html: String): Synopsis? = parse(Ksoup.parse(html))

    fun parse(doc: com.fleeksoft.ksoup.nodes.Document): Synopsis? {
        val heading = doc.select("h2").firstOrNull { h ->
            val t = h.text().trim()
            t in headings || t.startsWith("Synopsis")
        } ?: return null
        val card = heading.parent()?.nextElementSibling() ?: return null
        val content = card.selectFirst(".c-body__content") ?: return null
        val text = plainText(content).trim()
        if (text.isEmpty()) return null
        val source = card.selectFirst(".text-end.text-muted")?.text()?.trim()
            ?.replace(sourcePrefix, "")?.takeIf { it.isNotEmpty() }
        return Synopsis(text, source)
    }

    /** Keeps <br> as line breaks and separates paragraphs; drops the source's own newlines. */
    private fun plainText(root: Element): String {
        val sb = StringBuilder()
        fun walk(node: Node) {
            when (node) {
                is TextNode -> sb.append(node.getWholeText().replace("\n", ""))
                is Element -> {
                    when (node.tagName()) {
                        "br" -> { sb.append('\n'); return }
                        "p" -> if (sb.isNotEmpty()) sb.append("\n\n")
                    }
                    node.childNodes().forEach { walk(it) }
                }
                else -> Unit
            }
        }
        root.childNodes().forEach { walk(it) }
        return sb.toString()
    }
}
