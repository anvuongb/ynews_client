package com.ynews.client.domain

import com.ynews.client.data.model.CommentNode

data class FlattenedComment(
    val comment: CommentNode,
    val depth: Int,
    val isCollapsed: Boolean,
    val hiddenCount: Int,
)

object CommentTreeFlattener {

    fun flatten(
        roots: List<CommentNode>,
        collapsedIds: Set<Long>,
    ): List<FlattenedComment> {
        val result = ArrayList<FlattenedComment>()
        for (root in roots) {
            appendNode(node = root, depth = 0, collapsedIds = collapsedIds, out = result)
        }
        return result
    }

    private fun appendNode(
        node: CommentNode,
        depth: Int,
        collapsedIds: Set<Long>,
        out: MutableList<FlattenedComment>,
    ): Boolean {
        if (node.dead) return false

        val isEmptyOrDeleted = node.deleted || (node.author.isNullOrBlank() && node.textHtml.isNullOrBlank())
        val isCollapsed = node.id in collapsedIds

        if (isEmptyOrDeleted) {
            val visibleDescendants = countVisibleDescendants(node)
            if (visibleDescendants == 0) {
                return false
            }
            out.add(
                FlattenedComment(
                    comment = node,
                    depth = depth,
                    isCollapsed = isCollapsed,
                    hiddenCount = if (isCollapsed) visibleDescendants else 0,
                ),
            )
            if (!isCollapsed) {
                for (child in node.children) {
                    appendNode(child, depth + 1, collapsedIds, out)
                }
            }
            return true
        }

        val hiddenCount = if (isCollapsed) countVisibleDescendants(node) else 0
        out.add(
            FlattenedComment(
                comment = node,
                depth = depth,
                isCollapsed = isCollapsed,
                hiddenCount = hiddenCount,
            ),
        )
        if (!isCollapsed) {
            for (child in node.children) {
                appendNode(child, depth + 1, collapsedIds, out)
            }
        }
        return true
    }

    fun countVisibleDescendants(node: CommentNode): Int {
        var total = 0
        for (child in node.children) {
            total += countSubtreeVisible(child)
        }
        return total
    }

    private fun countSubtreeVisible(node: CommentNode): Int {
        if (node.dead) return 0
        val descendants = countVisibleDescendants(node)
        val isEmptyOrDeleted = node.deleted || (node.author.isNullOrBlank() && node.textHtml.isNullOrBlank())
        return if (isEmptyOrDeleted) {
            if (descendants > 0) 1 + descendants else 0
        } else {
            1 + descendants
        }
    }
}
