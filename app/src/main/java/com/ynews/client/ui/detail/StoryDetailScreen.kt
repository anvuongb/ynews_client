package com.ynews.client.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ynews.client.data.model.Story
import com.ynews.client.domain.FlattenedComment
import com.ynews.client.domain.HnHtmlParser
import com.ynews.client.domain.HnHtmlStyle
import com.ynews.client.domain.TimeFormatter
import com.ynews.client.ui.theme.LocalContentTypography
import com.ynews.client.ui.theme.LocalYNewsExtraColors

private const val MAX_VISUAL_INDENT_DEPTH = 6

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryDetailScreen(
    storyId: Long,
    uiState: StoryDetailUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onOpenAppearance: () -> Unit,
    onToggleCollapse: (Long) -> Unit,
    onCollapseAll: () -> Unit,
    onExpandAll: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onShare: (title: String, url: String) -> Unit,
) {
    val hnDiscussionUrl = "https://news.ycombinator.com/item?id=$storyId"
    var menuExpanded by remember { mutableStateOf(false) }

    val extraColors = LocalYNewsExtraColors.current
    val linkColor = MaterialTheme.colorScheme.primary
    val codeTextColor = MaterialTheme.colorScheme.onSurface
    val htmlStyle = remember(linkColor, extraColors.quoteText, extraColors.codeBackground, codeTextColor) {
        HnHtmlStyle(
            linkColor = linkColor,
            quoteColor = extraColors.quoteText,
            codeBackground = extraColors.codeBackground,
            codeTextColor = codeTextColor,
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                            )
                        }
                    },
                    title = {
                        Text(
                            text = uiState.story?.domain ?: "Discussion",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Medium,
                        )
                    },
                    actions = {
                        IconButton(onClick = onOpenAppearance) {
                            Icon(
                                imageVector = Icons.Rounded.TextFields,
                                contentDescription = "Appearance and text size",
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More options",
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Share discussion") },
                                    onClick = {
                                        menuExpanded = false
                                        onShare(uiState.story?.title ?: "Hacker News", hnDiscussionUrl)
                                    },
                                )
                                val articleUrl = uiState.story?.url
                                if (!articleUrl.isNullOrBlank()) {
                                    DropdownMenuItem(
                                        text = { Text("Share article") },
                                        onClick = {
                                            menuExpanded = false
                                            onShare(uiState.story.title, articleUrl)
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Open on HN") },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenUrl(hnDiscussionUrl)
                                    },
                                )
                                if (uiState.flattenedComments.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Collapse all threads") },
                                        onClick = {
                                            menuExpanded = false
                                            onCollapseAll()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Expand all threads") },
                                        onClick = {
                                            menuExpanded = false
                                            onExpandAll()
                                        },
                                    )
                                }
                            }
                        }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
            ) {
                val story = uiState.story
                if (story != null) {
                    item(key = "story_header") {
                        StoryHeader(
                            story = story,
                            htmlStyle = htmlStyle,
                            onOpenUrl = onOpenUrl,
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            thickness = 1.dp,
                        )
                    }
                }

                when {
                    uiState.isLoading && uiState.flattenedComments.isEmpty() -> {
                        item(key = "loading_comments") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    uiState.errorMessage != null && uiState.flattenedComments.isEmpty() -> {
                        item(key = "comments_error") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = uiState.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(onClick = onRetry) {
                                    Text("Retry")
                                }
                            }
                        }
                    }

                    uiState.flattenedComments.isEmpty() -> {
                        item(key = "empty_comments") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No comments yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    else -> {
                        items(
                            items = uiState.flattenedComments,
                            key = { it.comment.id },
                        ) { row ->
                            CommentItem(
                                row = row,
                                storyAuthor = uiState.story?.author,
                                htmlStyle = htmlStyle,
                                onToggleCollapse = { onToggleCollapse(row.comment.id) },
                                onOpenUrl = onOpenUrl,
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                        }

                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(32.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryHeader(
    story: Story,
    htmlStyle: HnHtmlStyle,
    onOpenUrl: (String) -> Unit,
) {
    val contentTypography = LocalContentTypography.current
    val relativeTime = remember(story.timeSeconds) {
        TimeFormatter.formatRelativeTime(story.timeSeconds)
    }
    val parsedText = remember(story.textHtml, htmlStyle) {
        HnHtmlParser.parse(
            html = story.textHtml,
            style = htmlStyle,
            onLinkClick = onOpenUrl,
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = story.title,
            style = contentTypography.storyTitle.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (!story.domain.isNullOrBlank()) {
            Text(
                text = story.domain,
                style = contentTypography.storyDomain,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        val metaParts = buildList {
            add("${story.score} pts")
            if (story.author.isNotBlank()) add(story.author)
            if (relativeTime.isNotEmpty()) add(relativeTime)
            add("${story.commentCount} comments")
        }
        Text(
            text = metaParts.joinToString(" · "),
            style = contentTypography.storyMeta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val articleUrl = story.url
        if (!articleUrl.isNullOrBlank()) {
            FilledTonalButton(
                onClick = { onOpenUrl(articleUrl) },
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open Article")
            }
        }

        if (parsedText.text.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = parsedText,
                style = contentTypography.commentBody,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun CommentItem(
    row: FlattenedComment,
    storyAuthor: String?,
    htmlStyle: HnHtmlStyle,
    onToggleCollapse: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val contentTypography = LocalContentTypography.current
    val extraColors = LocalYNewsExtraColors.current
    val comment = row.comment
    val isDeleted = comment.deleted || (comment.author.isNullOrBlank() && comment.textHtml.isNullOrBlank())
    val isOp = !storyAuthor.isNullOrBlank() && comment.author == storyAuthor
    val relativeTime = remember(comment.timeSeconds) {
        TimeFormatter.formatRelativeTime(comment.timeSeconds)
    }
    val visualDepth = minOf(row.depth, MAX_VISUAL_INDENT_DEPTH)
    val railColor = if (row.depth > 0) {
        extraColors.depthRails[(row.depth - 1) % extraColors.depthRails.size]
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    val parsedBody = remember(comment.textHtml, htmlStyle, isDeleted) {
        if (isDeleted || comment.textHtml.isNullOrBlank()) {
            null
        } else {
            HnHtmlParser.parse(
                html = comment.textHtml,
                style = htmlStyle,
                onLinkClick = onOpenUrl,
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(onClick = onToggleCollapse)
            .padding(start = 12.dp + (visualDepth * 12).dp, end = 14.dp),
    ) {
        if (row.depth > 0) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(railColor),
            )
            Spacer(modifier = Modifier.width(10.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (isDeleted) "[deleted]" else (comment.author ?: "unknown"),
                    style = contentTypography.commentAuthor,
                    color = if (isDeleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else if (isOp) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    fontStyle = if (isDeleted) FontStyle.Italic else FontStyle.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (isOp && !isDeleted) {
                    Surface(
                        color = extraColors.opBadgeBackground,
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text(
                            text = "OP",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = extraColors.opBadgeText,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }

                if (relativeTime.isNotEmpty()) {
                    Text(
                        text = relativeTime,
                        style = contentTypography.commentMeta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }

                if (row.depth > MAX_VISUAL_INDENT_DEPTH) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text(
                            text = "L${row.depth}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (row.isCollapsed) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = "[+${row.hiddenCount}]",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            if (!row.isCollapsed && parsedBody != null && parsedBody.text.isNotEmpty()) {
                Text(
                    text = parsedBody,
                    style = contentTypography.commentBody,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
