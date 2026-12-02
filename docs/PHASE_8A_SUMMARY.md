# Phase 8A Summary: The App on the Real API

## Goal

Replace the fake auth, feed, post, comment, profile and search services with the ConnectHub API, the way a production app does it: encrypted tokens and silent refresh, a Room cache as the single source of truth for the screens, cursors instead of page numbers, optimistic actions that the server corrects, and contract tests against recorded server JSON. Chat, notifications, push, image uploads and settings follow in 8B.

## What Was Implemented

| Area | Pieces |
| --- | --- |
| Build | Retrofit 3, OkHttp 4.12 (+ logging, MockWebServer), kotlinx.serialization 1.9, core library desugaring (java.time on minSdk 24), `BuildConfig.API_BASE_URL` (`-PconnecthubApiBaseUrl`), cleartext only for `10.0.2.2` / `localhost`, exported Room schemas |
| Network | `core/network`: `ConnectHubApi`, `AuthApi`, DTOs matching the API (camelCase, snake_case tokens), `apiCall` + `ApiException` / `NetworkException`, `orThrow()` for 204 endpoints, `RedactingHttpLogger`, `IsoTime` |
| Auth | `core/auth` ported from Momentum Android: `TokenCipher` (Keystore AES/GCM), `EncryptedTokenStore`, `AuthInterceptor`, `TokenAuthenticator`; new `InstallationIdStore` (`X-Installation-ID` at login, for 8B's push tokens) |
| Session | `AuthSession` without a token; `SessionLocalDataSource` keeps who I am (the fake era's plain-text token is removed); `LocalCache` wipes Room at login and logout; the session gate in `ConnectHubNavHost` |
| Room v5 | `posts` (author @handle, `isMine`), **`feed_items`** (scope, postId, position), `comments` (`canDelete`), `profiles` (counts + flags), `@Upsert` everywhere; `MIGRATION_4_5` drops the fake-era cache and keeps recent searches, chats and notifications |
| Feed | `FeedScope` (For you / Following), refresh replaces, load more appends by cursor, tabs in `FeedScreen` |
| Actions | like, bookmark, follow: optimistic, `PUT` on / `DELETE` off, server answer wins, rollback on error; create post and comments with `clientId` |
| Profiles | my profile from `GET /me` with posts / followers / following; **`UserProfileScreen`** (new) with Follow / Following / Follow back and "Follows you"; edit via `PATCH /me/profile` |
| Search | people + posts from the server in parallel; results open profiles and posts |
| UI | avatars show the real picture (initials underneath), the post author row opens their profile, @handle as the headline |
| Tests | 81 unit tests (27 new) + 21 instrumented (DAOs, **MigrationTest**, Compose), all passing on the emulator |

## Decisions (and why)

- **Room is the source of truth for the screens.** ViewModels observe Room; refresh and actions only write into it. The last feed shows instantly and offline, and a like in the feed is already a like on the post detail.
- **Feeds are a separate table (`feed_items`).** The same post can be in "For you", "Following", a profile and bookmarks. The fake era stored a page number on the post and sorted by date, which breaks with two feeds and the server's own order.
- **`@Upsert`, never `@Insert(REPLACE)`.** SQLite's REPLACE deletes and re-inserts, and the delete fires `ON DELETE CASCADE`: refreshing one post would remove it from every feed and drop its comments. An instrumented test guards this.
- **Cursors, kept in memory.** After the app is killed, "load more" waits for a refresh instead of guessing a position.
- **Optimistic actions with rollback.** A heart turns red at once. The server's answer replaces the guess (others may have liked it meanwhile), and a failure puts the old state back and shows the message.
- **PUT/DELETE for toggles, a `clientId` for creates.** A retried request can never double a like, a follow, a post or a comment.
- **The cache is wiped at every login and logout.** `isLiked`, `isFollowing` and bookmarks belong to one account. The next person on the phone must not see them.
- **The server decides permissions.** The delete button follows `canDelete` (your comment, or any comment on your post), not an id comparison in the app.
- **Dates:** the API sends ISO-8601 UTC, and the app stores epoch milliseconds and formats them in the device's own time zone.
- **The migration drops the fake-era cache.** `post-001` and `user-alex` mean nothing to the server, and the columns changed. It's a cache, refilled by the next refresh. The CREATE statements are copied from Room's exported schema, and `MigrationTest` validates the result against `5.json`. `4.json` was generated from `master` for the test.

## Verified

| Check | Result |
| --- | --- |
| Unit tests | **81 pass** (feed repository against MockWebServer, contract tests on recorded API JSON, login/logout flow, token refresh race, ViewModels) |
| Instrumented tests (Pixel 10 Pro emulator) | **21 pass**: v5 DAOs (server order, no cascade on upsert, bookmarks), **4 → 5 migration** against the exported schemas, Compose screens |
| App start against the dev API | opens on the login screen (no tokens yet), no crash |
| Logged-in flows on the emulator | **waiting for you**: the password isn't typed by automation |

## What to Try After Logging In

1. **For you** shows everyone's posts; **Following** shows people demo follows. Pull to refresh, and "Load more" at the bottom.
2. Like and bookmark a post, then open Bookmarks: it's there (also after reinstalling, because bookmarks are on the server).
3. Tap an author's name: their profile, "Follows you" where true, then Follow / Following (the counts change).
4. Search "nadya": Nadia Khan is found (typo-tolerant). Tap her.
5. Comment on a post, then delete it. On your own post, you can delete other people's comments too.
6. Edit your profile: the name changes on your posts too.
7. Log out, then log in as `maya@connecthub.app`: nothing of demo's remains (likes, bookmarks).

## Tests

| File | What |
| --- | --- |
| `core/network/ApiContractTest.kt` | DTOs against `resources/contract/*.json` recorded from the real API (re-record after backend changes) |
| `feed/FeedRepositoryImplTest.kt` | refresh/load more paths and cursors, separate feeds, PUT vs DELETE, server count wins, rollback |
| `data/repository/AuthRepositoryImplTest.kt` | login form + installation id, `ACCOUNT_SUSPENDED`, no half session, sign up, logout offline |
| `core/auth/TokenAuthenticatorTest.kt` | silent refresh, refused refresh logs out, parallel 401s refresh once |
| `feature/userprofile/UserProfileViewModelTest.kt` | route id, follow updates button and count |
| `androidTest/.../PostDaoTest.kt`, `MigrationTest.kt` | Room v5 behaviour and the 4 → 5 migration |

## Still on Fakes (8B)

Chat (Socket.IO), notifications and the bottom-bar badge, push (FCM with `google-services.json`), image uploads, and server-synced settings.
