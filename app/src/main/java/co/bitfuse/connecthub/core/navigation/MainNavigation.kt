package co.bitfuse.connecthub.core.navigation

import co.bitfuse.connecthub.feature.userprofile.UserProfileRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import co.bitfuse.connecthub.feature.bookmarks.BookmarksRoute
import co.bitfuse.connecthub.feature.chatdetail.ChatDetailRoute
import co.bitfuse.connecthub.feature.chatlist.ChatListRoute
import co.bitfuse.connecthub.feature.comments.CommentsScreen
import co.bitfuse.connecthub.feature.createpost.CreatePostScreen
import co.bitfuse.connecthub.feature.feed.FeedRoute
import co.bitfuse.connecthub.feature.notifications.NotificationsRoute
import co.bitfuse.connecthub.feature.postdetail.PostDetailScreen
import co.bitfuse.connecthub.feature.profile.EditProfileRoute
import co.bitfuse.connecthub.feature.profile.ProfileRoute
import co.bitfuse.connecthub.feature.search.SearchRoute
import co.bitfuse.connecthub.feature.settings.AboutScreen
import co.bitfuse.connecthub.feature.settings.SettingsRoute

fun NavGraphBuilder.mainGraph(
    navController: NavHostController,
    onLogout: () -> Unit,
) {
    composable(MainRoute.Feed.route) {
        FeedRoute(
            onOpenCreatePost = { navController.navigate(MainRoute.CreatePost.route) },
            onOpenPost = { postId -> navController.navigate(MainRoute.PostDetail.createRoute(postId)) },
            onOpenComments = { postId -> navController.navigate(MainRoute.Comments.createRoute(postId)) },
            onOpenUser = { userId -> navController.navigate(MainRoute.UserProfile.createRoute(userId)) },
        )
    }
    composable(MainRoute.Search.route) {
        SearchRoute(
            onOpenPost = { postId -> navController.navigate(MainRoute.PostDetail.createRoute(postId)) },
            onOpenUser = { userId -> navController.navigate(MainRoute.UserProfile.createRoute(userId)) },
        )
    }
    composable(MainRoute.Bookmarks.route) {
        BookmarksRoute(
            onOpenPost = { postId -> navController.navigate(MainRoute.PostDetail.createRoute(postId)) },
        )
    }
    composable(MainRoute.Notifications.route) {
        NotificationsRoute(
            onOpenPost = { postId -> navController.navigate(MainRoute.PostDetail.createRoute(postId)) },
            onOpenUser = { userId -> navController.navigate(MainRoute.UserProfile.createRoute(userId)) },
        )
    }
    composable(MainRoute.Profile.route) {
        ProfileRoute(
            onEditProfile = { navController.navigate(MainRoute.EditProfile.route) },
            onOpenPost = { postId -> navController.navigate(MainRoute.PostDetail.createRoute(postId)) },
            onLogout = onLogout,
        )
    }
    composable(MainRoute.ChatList.route) {
        ChatListRoute(
            onOpenConversation = { conversationId -> navController.navigate(MainRoute.ChatDetail.createRoute(conversationId)) },
        )
    }
    composable(
        route = MainRoute.ChatDetail.route,
        arguments = listOf(navArgument(MainRoute.ChatDetail.conversationIdArg) { type = NavType.StringType }),
    ) { backStackEntry ->
        ChatDetailRoute(
            conversationId = backStackEntry.arguments?.getString(MainRoute.ChatDetail.conversationIdArg).orEmpty(),
            onOpenUser = { userId -> navController.navigate(MainRoute.UserProfile.createRoute(userId)) },
        )
    }
    composable(MainRoute.Settings.route) {
        SettingsRoute(onLogout = onLogout)
    }
    composable(MainRoute.About.route) {
        AboutScreen()
    }
    composable(MainRoute.CreatePost.route) {
        CreatePostScreen(
            onPostCreated = {
                navController.popBackStack()
            },
        )
    }
    composable(
        route = MainRoute.PostDetail.route,
        arguments = listOf(navArgument(MainRoute.PostDetail.postIdArg) { type = NavType.StringType }),
    ) { backStackEntry ->
        val postId = backStackEntry.arguments?.getString(MainRoute.PostDetail.postIdArg).orEmpty()
        PostDetailScreen(
            postId = postId,
            onOpenComments = { navController.navigate(MainRoute.Comments.createRoute(postId)) },
            onOpenUser = { userId -> navController.navigate(MainRoute.UserProfile.createRoute(userId)) },
        )
    }
    composable(
        route = MainRoute.Comments.route,
        arguments = listOf(navArgument(MainRoute.Comments.postIdArg) { type = NavType.StringType }),
    ) { backStackEntry ->
        CommentsScreen(
            postId = backStackEntry.arguments?.getString(MainRoute.Comments.postIdArg).orEmpty(),
        )
    }
    composable(
        route = MainRoute.UserProfile.route,
        arguments = listOf(navArgument(MainRoute.UserProfile.userIdArg) { type = NavType.StringType }),
    ) {
        UserProfileRoute(
            onOpenChat = { conversationId -> navController.navigate(MainRoute.ChatDetail.createRoute(conversationId)) },
            onOpenPost = { postId -> navController.navigate(MainRoute.PostDetail.createRoute(postId)) },
            onOpenComments = { postId -> navController.navigate(MainRoute.Comments.createRoute(postId)) },
            onEditProfile = { navController.navigate(MainRoute.EditProfile.route) },
        )
    }
    composable(MainRoute.EditProfile.route) {
        EditProfileRoute(
            onSaved = { navController.popBackStack() },
        )
    }
}
