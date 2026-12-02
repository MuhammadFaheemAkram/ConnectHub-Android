package co.bitfuse.connecthub.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import co.bitfuse.connecthub.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WHO is logged in (step 8A): the account from GET /me, so the app knows "me"
 * instantly at start, even offline.
 *
 * NOT the tokens: those are secrets and live only in the encrypted
 * TokenStore (core/auth). The fake era kept a plain-text "auth_token" here;
 * it's removed on the next save or clear.
 */
@Singleton
class SessionLocalDataSource @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val currentUser: Flow<User?> = dataStore.data.map { preferences ->
        val userId = preferences[Keys.userId].orEmpty()
        if (userId.isBlank()) {
            null
        } else {
            User(
                id = userId,
                name = preferences[Keys.name].orEmpty(),
                avatarUrl = preferences[Keys.avatarUrl].orEmpty(),
                bio = preferences[Keys.bio].orEmpty(),
                followersCount = preferences[Keys.followersCount] ?: 0,
                followingCount = preferences[Keys.followingCount] ?: 0,
                handle = preferences[Keys.handle].orEmpty(),
                postsCount = preferences[Keys.postsCount] ?: 0,
                isMe = true,
            )
        }
    }

    suspend fun saveUser(user: User) {
        dataStore.edit { preferences ->
            preferences.remove(Keys.legacyToken)
            preferences[Keys.userId] = user.id
            preferences[Keys.name] = user.name
            preferences[Keys.handle] = user.handle
            preferences[Keys.avatarUrl] = user.avatarUrl
            preferences[Keys.bio] = user.bio
            preferences[Keys.followersCount] = user.followersCount
            preferences[Keys.followingCount] = user.followingCount
            preferences[Keys.postsCount] = user.postsCount
            preferences[Keys.firstLaunch] = false
        }
    }

    suspend fun clear() {
        dataStore.edit { preferences ->
            preferences.remove(Keys.legacyToken)
            preferences.remove(Keys.userId)
            preferences.remove(Keys.name)
            preferences.remove(Keys.handle)
            preferences.remove(Keys.avatarUrl)
            preferences.remove(Keys.bio)
            preferences.remove(Keys.followersCount)
            preferences.remove(Keys.followingCount)
            preferences.remove(Keys.postsCount)
        }
    }

    private object Keys {
        /** The fake era's plain-text token: only ever removed now. */
        val legacyToken = stringPreferencesKey("auth_token")
        val userId = stringPreferencesKey("current_user_id")
        val name = stringPreferencesKey("current_user_name")
        val handle = stringPreferencesKey("current_user_handle")
        val avatarUrl = stringPreferencesKey("current_user_avatar_url")
        val bio = stringPreferencesKey("current_user_bio")
        val followersCount = intPreferencesKey("current_user_followers_count")
        val followingCount = intPreferencesKey("current_user_following_count")
        val postsCount = intPreferencesKey("current_user_posts_count")
        val firstLaunch = booleanPreferencesKey("first_launch")
    }
}
