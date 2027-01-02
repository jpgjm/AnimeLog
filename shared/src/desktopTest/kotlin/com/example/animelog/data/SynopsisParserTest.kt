package com.example.animelog.data

import com.example.animelog.data.annict.SynopsisParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Pages built with the same markup as annict.com/works/2108 on 2026-12-30 (works/show.html.erb),
 * with dummy text. Annict's Japanese labels are written as escapes.
 */
class SynopsisParserTest {
    private val synopsisJa = "\u3042\u3089\u3059\u3058"
    private val sourceJa = "\u5f15\u7528\u5143"

    private fun record(text: String) = """
  <div class="container mt-5"><h2 class="fw-bold h3 mb-3">Records</h2></div>
  <div class="card u-card-flat"><div class="card-body"><div class="c-body " data-controller="body" data-body-height="150"><div class="c-body__content" data-body-target="content"><p>$text</p></div></div></div></div>"""

    private fun synopsis(heading: String, body: String, source: String?) = """
  <div class="container mt-5">
    <h2 class="fw-bold h3 mb-3">
      $heading
    </h2>
  </div>

  <div class="container u-container-flat">
    <div class="card u-card-flat">
      <div class="card-body">
        <div class="c-body " data-controller="body" data-body-height="150"><div class="c-body__content" data-body-target="content">$body</div><div class="c-body__read-more-background d-none w-100" data-body-target="readMoreBackground"></div><div class="c-body__read-more-button d-none text-center w-100" data-body-target="readMoreButton" data-action="click-&gt;body#readMore"><div class="c-body__read-more-content small u-fake-link w-100"><i class="fa-solid fa-chevron-down me-1"></i>Read more (button)</div></div></div>
${source?.let { "\n        <div class=\"text-end text-muted u-very-small\">\n          $it\n        </div>" } ?: ""}
      </div>
    </div>
  </div>"""

    private fun page(vararg parts: String) = "<!DOCTYPE html><html><body>${parts.joinToString("")}</body></html>"

    @Test
    fun readsTextKeepsLineBreaksDropsReadMoreAndStripsSourceLabel() {
        val html = page(synopsis(synopsisJa, "<p>Line one.\n<br />Line two.\n<br />Line three.</p>", "$sourceJa: https://example.com/story"), record("Review text"))
        val s = SynopsisParser.parse(html)!!
        assertEquals("Line one.\nLine two.\nLine three.", s.text)
        assertEquals("https://example.com/story", s.source)
    }

    @Test
    fun recordsAboveTheSynopsisAreNotPicked() {
        val html = page(record("Review text"), synopsis(synopsisJa, "<p>The story.</p>", null))
        assertEquals("The story.", SynopsisParser.parse(html)!!.text)
    }

    @Test
    fun pageWithRecordsButNoSynopsisIsNull() {
        assertNull(SynopsisParser.parse(page(record("Review text"))))
    }

    @Test
    fun englishHeadingAndSourceLabel() {
        val s = SynopsisParser.parse(page(synopsis("Synopsis (ja)", "<p>Text.</p>", "Source: https://example.com")))!!
        assertEquals("Text.", s.text)
        assertEquals("https://example.com", s.source)
    }

    @Test
    fun paragraphsAreSeparatedByABlankLine() {
        val s = SynopsisParser.parse(page(synopsis(synopsisJa, "<p>First.</p><p>Second.</p>", null)))!!
        assertEquals("First.\n\nSecond.", s.text)
        assertNull(s.source)
    }

    @Test
    fun emptySynopsisIsNull() {
        assertNull(SynopsisParser.parse(page(synopsis(synopsisJa, "<p>  </p>", null))))
        assertNull(SynopsisParser.parse("<html></html>"))
    }

    @Test
    fun nonAsciiTextIsKept() {
        assertEquals("R\u00f6bin's Canci\u00f3n.", SynopsisParser.parse(page(synopsis(synopsisJa, "<p>R&ouml;bin's Canci\u00f3n.</p>", null)))!!.text)
    }
}
