package com.example.animelog.data

import com.example.animelog.data.annict.AnnictImageParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Markup copied from annict.com/works/16290 and /works/2026-autumn on 2026-12-31 (URLs shortened). */
class AnnictImageParserTest {
    private val img = "https://image.annict.com/sig"

    @Test
    fun workPageOgImageOnlyFromAnnict() {
        assertEquals("$img/s:640:853/plain/a.jpg", AnnictImageParser.workPageImage("""<html><head><meta property="og:image" content="$img/s:640:853/plain/a.jpg"></head></html>"""))
        // a work without an Annict image has the site logo or another host as og:image
        assertNull(AnnictImageParser.workPageImage("""<html><head><meta property="og:image" content="https://annict.com/assets/og.png"></head></html>"""))
        assertNull(AnnictImageParser.workPageImage("<html></html>"))
    }

    private fun card(id: Int, jpeg: String?, src: String) = """
      <div class="c-work-card col-6 col-md-3 col-xl-2">
        <a href="/works/$id">
          <div class="align-items-center c-work-picture d-flex justify-content-center m-auto " style="width: 164px;">
  <picture>
    <source type="image/webp" srcset="$img/s:164:218/plain/w$id.jpg@webp 1x, $img/s:328:437/plain/w$id.jpg@webp 2x">
    ${jpeg?.let { "<source type=\"image/jpeg\" srcset=\"$it\">" } ?: ""}
    <img alt="R&ouml;bin" class="img-thumbnail" loading="lazy" src="$src" >
  </picture>
</div>
</a>  <h2 class="c-work-card__work-title"><a class="text-body" title="R&ouml;bin" href="/works/$id">R&ouml;bin</a></h2>
      </div>"""

    @Test
    fun seasonPageTakesTheJpeg2xAndMatchesById() {
        val html = "<html><body>" +
            card(16290, "$img/s:164:218/plain/a.jpg@jpg 1x, $img/s:328:437/plain/a.jpg@jpg 2x", "$img/s:164:218/plain/a.jpg@jpg") +
            card(15941, null, "$img/s:164:218/plain/b.jpg@jpg") + // no jpeg <source>: the <img>
            card(17053, null, "https://annict.com/assets/no-image.png") + // not an Annict work image: skipped
            "</body></html>"
        val m = AnnictImageParser.seasonPageImages(html)
        assertEquals(mapOf(16290 to "$img/s:328:437/plain/a.jpg@jpg", 15941 to "$img/s:164:218/plain/b.jpg@jpg"), m)
    }
}
