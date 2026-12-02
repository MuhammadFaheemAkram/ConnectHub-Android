# Roadmap

ConnectHub has completed its seven planned implementation phases. Future work should deepen quality rather than expand the app indiscriminately.

## Completed

- Phase 1: project foundation, design system, navigation shell, and placeholders
- Phase 2: fake auth and DataStore session
- Phase 3: feed, fake API, Room cache, likes, and bookmarks
- Phase 4: post detail, comments, and create post
- Phase 5: search, recent searches, bookmarks, profile, and edit profile
- Phase 6: chat, notifications, and persisted settings
- Phase 7: open-source metadata, documentation, CI, and polish
- Step 8A (branch `feature/api-binding`): the real ConnectHub API for auth, feeds, posts, comments, profiles and search; encrypted tokens; Room v5 with exported schemas and a migration test ([summary](PHASE_8A_SUMMARY.md), [integration](BACKEND_INTEGRATION.md))
- Step 8B: photo uploads from gallery / camera, FCM push, server notifications and settings, Socket.IO chat ([summary](PHASE_8B_SUMMARY.md))

## Near-Term Improvements

- Add real screenshot assets to `docs/SCREENSHOTS.md`.
- ~~Export Room schemas and add migration tests~~ (8A: schemas exported from v4, `MigrationTest` for 4 → 5).
- Add Turbine for precise Flow emission assertions.
- Add Compose navigation tests for major user journeys.
- Add accessibility content descriptions, semantics checks, and larger-font testing.
- ~~Make the bottom-bar notification badge real~~ (8B: the server's unread count, live over the socket).

## Data And Sync Improvements

- Add WorkManager for periodic fake notification refresh.
- Add explicit sync metadata and conflict rules for posts/comments.
- Replace the simulated cache-clear timestamp with a cache manager that clears selected Room tables.
- Add Paging 3 and a RemoteMediator-style boundary if the feed becomes larger.

## Production Backend Path

- ~~Add Retrofit/OkHttp implementations~~ (8A).
- Move fake implementations into a demo build variant.
- ~~Add secure token refresh and encrypted credential storage~~ (8A).
- ~~Define API error models~~ (8A: `ApiException` with the server's code and message).
- ~~Real-time chat~~ (8B: Socket.IO).
- ~~Push notifications through Firebase Cloud Messaging~~ (8B).

## Project Scale Improvements

- Split stable boundaries into `core:*` and `feature:*` Gradle modules.
- Add convention plugins for shared Android/Kotlin configuration.
- Add baseline profiles and macrobenchmarks.
- Add dependency update automation and stricter static analysis.
- Add release signing and a tagged release workflow.

## Non-Goals For The Current Demo

- Real authentication or production account security
- Production messaging infrastructure
- Payment, advertising, or analytics SDKs
- A real social graph backend

These are intentionally excluded so the repository stays focused on Android architecture and testable UI/data patterns.
