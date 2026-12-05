package com.jigar.me

import com.jigar.me.ui.view.ab.AbFitWidthSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * AbFitToSpace(stretchWidth = true) lays its content out at width / scale and shrinks it to fit the height. Wider content wraps
 * into fewer lines, so it is shorter: the scale has to be found over a few layout passes. It must settle; a scale that keeps
 * flipping between two values redraws the screen every frame (the tutorial's "What's inside" pages blinked in Spanish).
 */
class AbFitWidthSearchTest {

    /** The layout passes as AbFitToSpace runs them: measure at width / laid scale, ask for the next one, apply it if it moved. */
    private fun settle(availW: Int, availH: Int, search: AbFitWidthSearch, height: (width: Int) -> Int): Float {
        var laid = 1f
        repeat(60) {
            val next = search.next(availW, availH, laid, height((availW / laid).roundToInt()))
            if (abs(next - laid) <= 0.002f) return laid
            laid = next
        }
        throw AssertionError("never settled (last laid scale $laid)")
    }

    /** What is drawn: the laid scale, or less if the content laid out at that width is still too tall. */
    private fun shown(availW: Int, availH: Int, laid: Float, height: (Int) -> Int): Float =
        min(laid, availH.toFloat() / height((availW / laid).roundToInt()))

    // text that reflows: twice as wide = half as tall
    private val reflowing = { width: Int -> 120_000 / width }

    @Test fun `content that fits stays at full size`() {
        val laid = settle(1000, 100, AbFitWidthSearch()) { 80 }
        assertEquals(1f, laid, 0f)
    }

    @Test fun `reflowing text settles instead of flipping between two sizes`() {
        val laid = settle(1000, 100, AbFitWidthSearch(), reflowing)
        // fits the height, spans the full width, and is close to the largest size that fits (0.913)
        assertTrue("laid $laid must fit", laid * reflowing((1000 / laid).roundToInt()) <= 100.5f)
        assertEquals(laid, shown(1000, 100, laid, reflowing), 0.001f)
        assertTrue("laid $laid should be near 0.913", laid > 0.905f)
    }

    @Test fun `a jump in height when one line unwraps settles too`() {
        // 120 tall until the row is wide enough for a line to move up, then 95
        val stepped = { width: Int -> if (width < 1150) 120 else 95 }
        val laid = settle(1000, 100, AbFitWidthSearch(), stepped)
        assertTrue("laid $laid must fit", laid * stepped((1000 / laid).roundToInt()) <= 100.5f)
        assertTrue("laid $laid should not shrink more than needed", laid > 0.82f)
    }

    @Test fun `a taller space starts the search again and grows back`() {
        val search = AbFitWidthSearch()
        settle(1000, 100, search, reflowing)
        assertEquals(1f, settle(1000, 200, search, reflowing), 0f)
    }

    @Test fun `new content in the same space starts the search again`() {
        val search = AbFitWidthSearch()
        settle(1000, 100, search, reflowing)      // e.g. the first "What's inside" page
        assertEquals(1f, settle(1000, 100, search) { 70 }, 0f)   // the next page is short enough for full size
    }

    @Test fun `asking twice in one pass gives the same answer`() {
        val search = AbFitWidthSearch()
        val first = search.next(1000, 100, 1f, 120)
        assertEquals(first, search.next(1000, 100, 1f, 120), 0f)
    }
}
