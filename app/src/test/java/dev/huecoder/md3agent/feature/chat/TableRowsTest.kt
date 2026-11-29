package dev.huecoder.md3agent.feature.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TableRowsTest {
    /** Mirror of Compose's bitsNeedForSizeUnchecked (androidx Constraints.kt). */
    private fun bits(size: Int): Int = when {
        size < 0x1FFF -> 13
        size < 0x7FFF -> 15
        size < 0xFFFF -> 16
        size < 0x3FFFF -> 18
        else -> 255
    }

    /** Mirror of the guard in createConstraints: widthBits + heightBits > 31 throws. */
    private fun representable(width: Int, height: Int) = bits(width) + bits(height) <= 31

    @Test
    fun `a normal row keeps the exact fixed height`() {
        val plan = TableRows.plan(listOf(40, 80, 60))
        assertTrue(plan.fixed)
        // Every cell stretches to the tallest one, exactly as the original grid did.
        assertEquals(listOf(80, 80, 80), plan.heights)
    }

    @Test
    fun `an empty row is fixed with no heights`() {
        val plan = TableRows.plan(emptyList())
        assertTrue(plan.fixed)
        assertTrue(plan.heights.isEmpty())
    }

    @Test
    fun `a pathologically tall row falls back to natural heights`() {
        val natural = listOf(300_000, 40, 25)
        val plan = TableRows.plan(natural)
        assertFalse(plan.fixed)
        // Untouched: nothing is truncated, the full text still renders.
        assertEquals(natural, plan.heights)
    }

    @Test
    fun `the limit is exactly the boundary between representable and not`() {
        assertTrue(TableRows.plan(listOf(TableRows.MAX_ROW_HEIGHT)).fixed)
        assertFalse(TableRows.plan(listOf(TableRows.MAX_ROW_HEIGHT + 1)).fixed)
    }

    @Test
    fun `every fixed height is representable at any realistic column width`() {
        // Column widths are capped at 200 dp; verify the invariant up to a very wide table.
        for (width in listOf(525, 800, 1_080, 2_000, 4_000, 8_000)) {
            assertTrue("width $width", representable(width, TableRows.MAX_ROW_HEIGHT))
        }
    }

    @Test
    fun `a row height Compose cannot represent is the one that used to crash`() {
        // The crash came from a dimension of 0x3FFFF (262 143) px or more, which needs 255 bits.
        assertFalse(representable(525, 262_143))
        assertTrue(representable(525, 262_142))
        // So any row at or below the limit is safe at that width.
        assertTrue(representable(525, TableRows.MAX_ROW_HEIGHT))
    }

    @Test
    fun `the observed worst cell stays fixed, so the layout is unchanged`() {
        // Measured on-device: the largest single markdown table cell in the owner's database is
        // 810 characters, which measures to a few hundred pixels — far below the limit.
        val plan = TableRows.plan(listOf(600, 480, 320))
        assertTrue(plan.fixed)
    }
}
