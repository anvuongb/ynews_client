package com.ynews.client.domain

import com.ynews.client.data.model.CommentNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentTreeFlattenerTest {

    private fun comment(
        id: Long,
        author: String? = "user$id",
        text: String? = "text $id",
        deleted: Boolean = false,
        dead: Boolean = false,
        children: List<CommentNode> = emptyList(),
    ) = CommentNode(
        id = id,
        author = author,
        textHtml = text,
        timeSeconds = 1_700_000_000L,
        deleted = deleted,
        dead = dead,
        children = children,
    )

    @Test
    fun `flattens nested tree with accurate depths`() {
        val tree = listOf(
            comment(
                id = 1,
                children = listOf(
                    comment(
                        id = 2,
                        children = listOf(comment(id = 3)),
                    ),
                    comment(id = 4),
                ),
            ),
            comment(id = 5),
        )

        val flat = CommentTreeFlattener.flatten(tree, emptySet())
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), flat.map { it.comment.id })
        assertEquals(listOf(0, 1, 2, 1, 0), flat.map { it.depth })
        assertTrue(flat.all { !it.isCollapsed && it.hiddenCount == 0 })
    }

    @Test
    fun `collapsing a node hides subtree and reports exact hidden count`() {
        val tree = listOf(
            comment(
                id = 1,
                children = listOf(
                    comment(
                        id = 2,
                        children = listOf(comment(id = 3)),
                    ),
                    comment(id = 4),
                ),
            ),
            comment(id = 5),
        )

        val flat = CommentTreeFlattener.flatten(tree, setOf(1L))
        assertEquals(listOf(1L, 5L), flat.map { it.comment.id })
        assertTrue(flat[0].isCollapsed)
        assertEquals(3, flat[0].hiddenCount)
        assertFalse(flat[1].isCollapsed)
        assertEquals(0, flat[1].hiddenCount)
    }

    @Test
    fun `skips dead comments and empty deleted leaves while keeping deleted parents with live replies`() {
        val tree = listOf(
            comment(id = 1, dead = true, children = listOf(comment(id = 2))),
            comment(id = 3, author = null, text = null, deleted = true),
            comment(
                id = 4,
                author = null,
                text = null,
                deleted = true,
                children = listOf(comment(id = 5)),
            ),
        )

        val flat = CommentTreeFlattener.flatten(tree, emptySet())
        assertEquals(listOf(4L, 5L), flat.map { it.comment.id })
        assertEquals(listOf(0, 1), flat.map { it.depth })
    }

    @Test
    fun `hidden count excludes dead comments and deleted leaves`() {
        val tree = listOf(
            comment(
                id = 1,
                children = listOf(
                    comment(id = 2, dead = true),
                    comment(id = 3, author = null, text = null, deleted = true),
                    comment(id = 4),
                ),
            ),
        )

        val flat = CommentTreeFlattener.flatten(tree, setOf(1L))
        assertEquals(1, flat.size)
        assertEquals(1, flat[0].hiddenCount)
    }
}
