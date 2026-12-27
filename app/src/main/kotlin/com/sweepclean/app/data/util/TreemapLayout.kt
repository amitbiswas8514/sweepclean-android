package com.sweepclean.app.data.util

import androidx.compose.ui.graphics.Color
import com.sweepclean.app.data.model.FileCategory
import com.sweepclean.app.data.model.TreeNode
import com.sweepclean.app.data.model.TreemapItem
import kotlin.math.max
import kotlin.math.min

/**
 * Computes a squarified-like recursive slice-and-dice treemap that balances aspect ratios
 * nicely for touch targets on mobile screens.
 */
object TreemapLayout {

    private val folderPalette = listOf(
        Color(0xFF4F46E5), // Indigo
        Color(0xFF0EA5E9), // Sky
        Color(0xFF10B981), // Emerald
        Color(0xFFA855F7), // Violet
        Color(0xFFF59E0B), // Amber
        Color(0xFFF43F5E), // Rose
        Color(0xFF14B8A6), // Teal
        Color(0xFFF97316), // Orange
        Color(0xFF3B82F6), // Blue
        Color(0xFF64748B)  // Slate
    )

    fun layout(
        nodes: List<TreeNode>,
        width: Float,
        height: Float,
        maxItems: Int = 18
    ): List<TreemapItem> {
        if (nodes.isEmpty() || width <= 0f || height <= 0f) return emptyList()
        val positive = nodes
            .filter { it.sizeBytes > 0L }
            .sortedByDescending { it.sizeBytes }
            .take(maxItems)
        if (positive.isEmpty()) return emptyList()

        val totalSize = positive.sumOf { it.sizeBytes }.toDouble()
        if (totalSize <= 0.0) return emptyList()

        val result = mutableListOf<TreemapItem>()
        layoutRecursive(
            items = positive.mapIndexed { idx, node -> node to pickColor(node, idx) },
            left = 0f,
            top = 0f,
            right = width,
            bottom = height,
            result = result
        )
        return result
    }

    private fun layoutRecursive(
        items: List<Pair<TreeNode, Color>>,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        result: MutableList<TreemapItem>
    ) {
        if (items.isEmpty()) return
        val w = right - left
        val h = bottom - top
        if (w <= 1f || h <= 1f) return

        if (items.size == 1) {
            val (node, color) = items[0]
            result += TreemapItem(node, left, top, right, bottom, color)
            return
        }

        val total = items.sumOf { it.first.sizeBytes }.toDouble()
        if (total <= 0.0) return

        // Split items into two groups roughly balanced around 50% of total area
        var running = 0.0
        var splitIndex = 0
        for (i in items.indices) {
            running += items[i].first.sizeBytes
            if (running >= total * 0.5 || i == items.lastIndex - 1) {
                splitIndex = i + 1
                break
            }
        }
        splitIndex = splitIndex.coerceIn(1, items.lastIndex)

        val firstGroup = items.subList(0, splitIndex)
        val secondGroup = items.subList(splitIndex, items.size)
        val ratio = (firstGroup.sumOf { it.first.sizeBytes }.toDouble() / total).toFloat()

        // Split along the longer axis to keep tiles squarish
        if (w >= h) {
            val midX = left + w * ratio
            layoutRecursive(firstGroup, left, top, min(midX, right), bottom, result)
            layoutRecursive(secondGroup, max(midX, left), top, right, bottom, result)
        } else {
            val midY = top + h * ratio
            layoutRecursive(firstGroup, left, top, right, min(midY, bottom), result)
            layoutRecursive(secondGroup, left, max(midY, top), right, bottom, result)
        }
    }

    private fun pickColor(node: TreeNode, index: Int): Color {
        return if (node.isDirectory) {
            folderPalette[index % folderPalette.size]
        } else {
            val cat = FileCategory.fromFileName(node.name)
            if (cat == FileCategory.OTHER) folderPalette[index % folderPalette.size] else cat.color
        }
    }
}
