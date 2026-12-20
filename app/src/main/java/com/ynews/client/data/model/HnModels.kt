package com.ynews.client.data.model

import com.ynews.client.domain.TimeFormatter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class FeedType(val label: String, val firebasePath: String) {
    TOP("Top", "topstories"),
    NEW("New", "newstories"),
    BEST("Best", "beststories"),
    ASK("Ask", "askstories"),
    SHOW("Show", "showstories"),
    JOBS("Jobs", "jobstories"),
}

@Serializable
data class Story(
    val id: Long,
    val title: String,
    val url: String?,
    val domain: String?,
    val author: String,
    val score: Int,
    val timeSeconds: Long,
    val commentCount: Int,
    val textHtml: String?,
    val kidIds: List<Long>,
    val type: String,
)

@Serializable
data class CommentNode(
    val id: Long,
    val author: String?,
    val textHtml: String?,
    val timeSeconds: Long,
    val deleted: Boolean,
    val dead: Boolean,
    val children: List<CommentNode>,
)

@Serializable
data class StoryThread(
    val story: Story,
    val comments: List<CommentNode>,
)

@Serializable
data class FirebaseItemDto(
    val id: Long = 0L,
    val type: String = "",
    val by: String? = null,
    val time: Long = 0L,
    val text: String? = null,
    val dead: Boolean = false,
    val deleted: Boolean = false,
    val kids: List<Long> = emptyList(),
    val url: String? = null,
    val score: Int = 0,
    val title: String? = null,
    val descendants: Int = 0,
)

@Serializable
data class AlgoliaItemDto(
    val id: Long = 0L,
    @SerialName("created_at_i")
    val createdAtI: Long = 0L,
    val type: String = "",
    val author: String? = null,
    val title: String? = null,
    val url: String? = null,
    val text: String? = null,
    val points: Int? = null,
    val children: List<AlgoliaItemDto> = emptyList(),
)

fun FirebaseItemDto.toStory(): Story? {
    if (deleted || dead) return null
    val resolvedTitle = title?.trim().orEmpty()
    if (resolvedTitle.isEmpty()) return null
    val resolvedUrl = url?.trim()?.ifEmpty { null }
    return Story(
        id = id,
        title = resolvedTitle,
        url = resolvedUrl,
        domain = TimeFormatter.extractDomain(resolvedUrl),
        author = by?.trim().orEmpty().ifEmpty { "unknown" },
        score = score,
        timeSeconds = time,
        commentCount = descendants,
        textHtml = text?.ifBlank { null },
        kidIds = kids,
        type = type.ifEmpty { "story" },
    )
}

fun AlgoliaItemDto.toCommentNode(): CommentNode {
    val isDeleted = author.isNullOrBlank() && text.isNullOrBlank()
    return CommentNode(
        id = id,
        author = author?.trim()?.ifEmpty { null },
        textHtml = text?.ifBlank { null },
        timeSeconds = createdAtI,
        deleted = isDeleted,
        dead = false,
        children = children
            .filter { it.type.isEmpty() || it.type == "comment" }
            .map { it.toCommentNode() },
    )
}

fun AlgoliaItemDto.toStory(fallback: Story? = null): Story {
    val resolvedUrl = url?.trim()?.ifEmpty { null } ?: fallback?.url
    val totalComments = countAlgoliaDescendants(this)
    return Story(
        id = if (id > 0L) id else (fallback?.id ?: 0L),
        title = title?.trim()?.ifEmpty { null } ?: fallback?.title.orEmpty(),
        url = resolvedUrl,
        domain = TimeFormatter.extractDomain(resolvedUrl) ?: fallback?.domain,
        author = author?.trim()?.ifEmpty { null } ?: fallback?.author ?: "unknown",
        score = points ?: fallback?.score ?: 0,
        timeSeconds = if (createdAtI > 0L) createdAtI else (fallback?.timeSeconds ?: 0L),
        commentCount = maxOf(totalComments, fallback?.commentCount ?: 0),
        textHtml = text?.ifBlank { null } ?: fallback?.textHtml,
        kidIds = fallback?.kidIds ?: children.map { it.id },
        type = type.ifEmpty { fallback?.type ?: "story" },
    )
}

private fun countAlgoliaDescendants(item: AlgoliaItemDto): Int {
    var count = 0
    for (child in item.children) {
        if (child.type.isEmpty() || child.type == "comment") {
            if (!child.author.isNullOrBlank() || !child.text.isNullOrBlank()) {
                count++
            }
            count += countAlgoliaDescendants(child)
        }
    }
    return count
}
