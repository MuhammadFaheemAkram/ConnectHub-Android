# Backend Integration

ConnectHub talks to the **ConnectHub API** (async FastAPI + PostgreSQL + Redis, in `~/BitFuse/Python/connecthub-api`, port 8006). This work lives on the `feature/api-binding` branch; `master` keeps the fake-API app.

| Step | What | Status |
| --- | --- | --- |
| 8A | Login, sign-up and logout against the API; encrypted tokens + silent refresh; session gate; Room v5 (feeds by server order, `@Upsert`); feeds **For you / Following** with cursors; likes, bookmarks, comments, create post; **other people's profiles** with Follow; edit profile; server search | ✅ Done (review), [summary](PHASE_8A_SUMMARY.md) |
| 8B | **Photo uploads** (gallery / camera, multipart to object storage), **FCM push** with installation tokens, server notifications with a live badge, settings on the server, **Socket.IO chat** (foreground only, outbox, receipts, typing, banners) | ✅ Done (review), [summary](PHASE_8B_SUMMARY.md) |

## How the pieces fit

```text
ViewModel -> UseCase -> Repository ── reads: Room Flows (never the network)
                           └── refresh / actions: ConnectHubApi (Retrofit) -> Room

ConnectHubApi -> @AuthenticatedClient OkHttp
                     AuthInterceptor      "Authorization: Bearer <access token>"
                     TokenAuthenticator   401 -> POST /auth/refresh (once, synchronized) -> retry
                                          refresh refused (401/403) -> TokenStore cleared
AuthApi       -> @PublicClient OkHttp (login, register, refresh, logout)

TokenStore: DataStore + AES/GCM with an Android Keystore key (EncryptedTokenStore)
SessionLocalDataSource: who is logged in (GET /me), no secrets
SessionViewModel.isLoggedIn -> ConnectHubNavHost: false while in the app -> login screen
```

## What changed, screen by screen

| Screen | Before (fake API) | Now |
| --- | --- | --- |
| Login / Sign up | any email worked; a fake token in plain DataStore | `POST /auth/login` (+ `X-Installation-ID`), `POST /auth/register`; server messages shown (wrong password, `ACCOUNT_SUSPENDED`, rate limit) |
| Feed | one fake feed, sorted by `createdAt`, page numbers | **For you / Following** tabs, the server's order, cursor paging, pull to refresh |
| Like / bookmark | toggled locally against a fake | optimistic, `PUT`/`DELETE`, the server's count wins, rolled back on failure |
| Post detail, comments | fake comments; delete only your own | `GET /posts/{id}/comments`; delete when the server says `canDelete` (also on your own posts) |
| Create post | added locally | `POST /posts` with a `clientId` (no double posts on retry); on top of both feeds |
| Bookmarks | only on this phone | `GET /me/bookmarks`: they follow the account |
| Profile | hard-coded "Alex Morgan" | `GET /me`, posts / followers / following counts, @handle |
| Other people | none | **new** profile screen: `GET /users/{id}`, Follow / Following / Follow back, "Follows you" |
| Edit profile | Room only | `PATCH /me/profile` |
| Search | cached posts + 4 hard-coded people | `GET /search/people` (typo-tolerant) + `GET /search/posts`; tap a person or an author |
| Create post / edit profile photos | an image URL field | Gallery or Camera → uploaded → `mediaId` / `avatarMediaId` (8B) |
| Notifications | fakes, static badge "3" | `GET /notifications`, live unread badge, push (8B) |
| Chat | fake replies | Socket.IO + REST fallback, outbox, ✓ ✓✓ Seen, typing, banners, Message button (8B) |
| Settings | local only | language and push switches on the server, theme on the device (8B) |

## Run it

```bash
cd ~/BitFuse/Python/connecthub-api && uvicorn app.main:app --port 8006   # + `arq app.jobs.worker.WorkerSettings`
```

For photos, also run `adb reverse tcp:9000 tcp:9000` (the storage, RustFS, on `localhost:9000`); for push, copy `google-services.json` into `app/` (not committed). Then run the app on the emulator (it calls `http://10.0.2.2:8006/api/v1/`) and log in as `demo@connecthub.app` (password: `DEMO_USER_PASSWORD` in the API's `.env`), or any seeded account (`maya@`, `omar@`, `nadia@` ... `@connecthub.app`). On a physical phone: `./gradlew installDebug -PconnecthubApiBaseUrl=http://<mac-ip>:8006/api/v1/`.
