package co.bitfuse.connecthub.core.network.dto

import kotlinx.serialization.Serializable

/** GET / PATCH /settings (step 8B): the ACCOUNT's language and push choices (the same on every phone). */
@Serializable
data class SettingsDto(
    val language: String,
    val pushEnabled: Boolean,
    val pushLikes: Boolean,
    val pushComments: Boolean,
    val pushFollows: Boolean,
    val pushMentions: Boolean,
    val pushNewPosts: Boolean,
    val pushMessages: Boolean,
)
