package dev.huecoder.md3agent.feature.chat

/**
 * Row-height policy for [ChatTable]'s grid.
 *
 * Compose packs a [androidx.compose.ui.unit.Constraints] into a Long: a dimension of `0x3FFFF`
 * (262 143) px or more needs 255 bits, so `widthBits + heightBits > 31` and `createConstraints`
 * throws `IllegalArgumentException: Can't represent a width of … and height of …`. The table
 * measures each cell with `Constraints.fixed(width, rowHeight)`, where `rowHeight` comes from
 * `minIntrinsicHeight` — a single huge cell (a table cell holding hundreds of thousands of
 * characters) would therefore crash the layout pass.
 *
 * The policy: while every row height is representable, keep measuring with the exact fixed
 * height, so cells stretch and rules line up exactly as before — no visual change. Only when a
 * row would be unrepresentable do we fall back to each cell's natural height, which renders the
 * full text without any crash instead of killing the app.
 */
internal object TableRows {
    /**
     * Largest height accepted by `Constraints.fixed` next to a column width. Column widths are
     * capped at 200 dp (~525 px at 2.625 density), i.e. 13 bits, so heights may use 18 bits —
     * anything below 262 143 px. The margin keeps the invariant true for any density and font scale.
     */
    const val MAX_ROW_HEIGHT = 200_000

    data class RowPlan(val fixed: Boolean, val heights: List<Int>)

    /**
     * Valid for any column width below 8 191 px: 13 bits for the width plus 18 bits for the
     * height is the 31 bits a Constraints can hold, and a column is capped at 200 dp (~525 px).
     *
     * @param natural per-cell measured heights of one row, as produced by `minIntrinsicHeight`.
     * @return [RowPlan] with `fixed = true` when the row height is representable and every cell
     *         should be measured at exactly that height; `fixed = false` with the untouched
     *         natural heights when the row is too tall to represent.
     */
    fun plan(natural: List<Int>, limit: Int = MAX_ROW_HEIGHT): RowPlan {
        val height = natural.maxOrNull() ?: 0
        return if (height <= limit) RowPlan(fixed = true, heights = List(natural.size) { height }) else RowPlan(fixed = false, heights = natural)
    }
}
