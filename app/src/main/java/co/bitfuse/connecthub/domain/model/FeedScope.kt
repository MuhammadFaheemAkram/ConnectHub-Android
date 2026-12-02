package co.bitfuse.connecthub.domain.model

/** The two home feeds (step 8A): GET /feed?scope=everyone|following. */
enum class FeedScope(val apiValue: String, val label: String) {
    /** Everyone's posts, newest first (blocked and muted people hidden). */
    Everyone("everyone", "For you"),

    /** People you follow, and your own posts. */
    Following("following", "Following"),
}
