package co.bitfuse.connecthub.domain.model

/**
 * Who is logged in (step 8A). The TOKENS are no longer here: they live only in
 * the encrypted TokenStore (core/auth) and never reach the UI layer.
 */
data class AuthSession(
    val userId: String,
    val user: User,
)
