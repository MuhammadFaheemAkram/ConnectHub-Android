package co.bitfuse.connecthub.domain.model

/**
 * A person. Step 8A added what the API knows about the viewer's relation to
 * them: handle, postsCount and the flags. The defaults keep the screens that
 * still run on fakes until 8B (chat, notifications) compiling unchanged.
 */
data class User(
    val id: String,
    val name: String,
    /** "" = no avatar: the UI draws the initials. */
    val avatarUrl: String,
    val bio: String,
    val followersCount: Int,
    val followingCount: Int,
    /** "maya_chen" (shown as @maya_chen). Unique, used in mentions and links. */
    val handle: String = "",
    val postsCount: Int = 0,
    /** This is the logged-in account (show "Edit profile", not "Follow"). */
    val isMe: Boolean = false,
    /** I follow them. */
    val isFollowing: Boolean = false,
    /** They follow me ("Follows you", "Follow back"). */
    val followsYou: Boolean = false,
)
