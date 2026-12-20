package com.ynews.client.ui.navigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ynews.client.di.AppContainer
import com.ynews.client.ui.components.CustomTabsHelper
import com.ynews.client.ui.detail.StoryDetailScreen
import com.ynews.client.ui.detail.StoryDetailViewModel
import com.ynews.client.ui.feed.FeedScreen
import com.ynews.client.ui.feed.FeedViewModel

private object Routes {
    const val FEED = "feed"
    const val STORY = "story/{storyId}"
    const val ARG_STORY_ID = "storyId"

    fun story(storyId: Long): String = "story/$storyId"
}

@Composable
fun YNewsNavGraph(
    container: AppContainer,
    isDarkTheme: Boolean,
    onOpenAppearance: () -> Unit,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val toolbarColorArgb = MaterialTheme.colorScheme.surface.toArgb()

    NavHost(
        navController = navController,
        startDestination = Routes.FEED,
    ) {
        composable(route = Routes.FEED) {
            val viewModel: FeedViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return FeedViewModel(container.repository) as T
                    }
                },
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            FeedScreen(
                uiState = uiState,
                onSelectFeed = viewModel::selectFeed,
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onLoadMore = viewModel::loadNextPage,
                onOpenAppearance = onOpenAppearance,
                onOpenArticle = { story ->
                    val url = story.url
                    if (!url.isNullOrBlank()) {
                        CustomTabsHelper.openUrl(
                            context = context,
                            url = url,
                            isDarkTheme = isDarkTheme,
                            toolbarColorArgb = toolbarColorArgb,
                        )
                    } else {
                        navController.navigate(Routes.story(story.id))
                    }
                },
                onOpenComments = { storyId ->
                    navController.navigate(Routes.story(storyId))
                },
            )
        }

        composable(
            route = Routes.STORY,
            arguments = listOf(
                navArgument(Routes.ARG_STORY_ID) { type = NavType.LongType },
            ),
        ) { backStackEntry ->
            val storyId = backStackEntry.arguments?.getLong(Routes.ARG_STORY_ID) ?: return@composable
            val viewModel: StoryDetailViewModel = viewModel(
                key = "story_$storyId",
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return StoryDetailViewModel(
                            storyId = storyId,
                            repository = container.repository,
                        ) as T
                    }
                },
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            StoryDetailScreen(
                storyId = storyId,
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onRefresh = viewModel::refresh,
                onRetry = viewModel::retry,
                onOpenAppearance = onOpenAppearance,
                onToggleCollapse = viewModel::toggleCollapse,
                onCollapseAll = viewModel::collapseAllTopLevel,
                onExpandAll = viewModel::expandAll,
                onOpenUrl = { url ->
                    CustomTabsHelper.openUrl(
                        context = context,
                        url = url,
                        isDarkTheme = isDarkTheme,
                        toolbarColorArgb = toolbarColorArgb,
                    )
                },
                onShare = { title, url ->
                    CustomTabsHelper.shareUrl(
                        context = context,
                        title = title,
                        url = url,
                    )
                },
            )
        }
    }
}
