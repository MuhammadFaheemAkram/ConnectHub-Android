package co.bitfuse.connecthub.domain.model

/**
 * The app's settings. Step 8B splits them by OWNER:
 *  - the DEVICE: darkMode, dynamicColor (a tablet in dark mode, a phone not);
 *  - the ACCOUNT (on the server, the same on every phone): notificationsEnabled
 *    (= pushEnabled), language (the server writes push texts in it), and which
 *    kinds of push to receive.
 */
data class AppSettings(
    val darkMode: Boolean = false,
    val dynamicColor: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val language: String = "English",
    val push: PushPreferences = PushPreferences(),
)

data class PushPreferences(
    val likes: Boolean = true,
    val comments: Boolean = true,
    val follows: Boolean = true,
    val mentions: Boolean = true,
    val newPosts: Boolean = true,
    val messages: Boolean = true,
) {
    fun isOn(kind: PushKind): Boolean = when (kind) {
        PushKind.Likes -> likes
        PushKind.Comments -> comments
        PushKind.Follows -> follows
        PushKind.Mentions -> mentions
        PushKind.NewPosts -> newPosts
        PushKind.Messages -> messages
    }

    fun with(kind: PushKind, on: Boolean): PushPreferences = when (kind) {
        PushKind.Likes -> copy(likes = on)
        PushKind.Comments -> copy(comments = on)
        PushKind.Follows -> copy(follows = on)
        PushKind.Mentions -> copy(mentions = on)
        PushKind.NewPosts -> copy(newPosts = on)
        PushKind.Messages -> copy(messages = on)
    }
}

/** One switch each (the API's push* fields). */
enum class PushKind(val apiField: String, val label: String) {
    Likes("pushLikes", "Likes"),
    Comments("pushComments", "Comments"),
    Follows("pushFollows", "New followers"),
    Mentions("pushMentions", "Mentions"),
    NewPosts("pushNewPosts", "Posts from people you follow"),
    Messages("pushMessages", "Messages"),
}

/** The languages the API knows (ISO 639-1), as the app shows them. */
enum class AppLanguage(val code: String, val displayName: String) {
    English("en", "English"),
    Spanish("es", "Spanish"),
    French("fr", "French"),
    German("de", "German"),
    ;

    companion object {
        fun fromCode(code: String): AppLanguage = entries.firstOrNull { it.code == code } ?: English

        fun fromDisplayName(name: String): AppLanguage = entries.firstOrNull { it.displayName == name } ?: English
    }
}
