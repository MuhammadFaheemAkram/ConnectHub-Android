# Phase 8B Summary: Photos, Push, Notifications, Settings and Real-Time Chat

## Goal

Finish the app on the real ConnectHub API. Four parts:

- **Photo uploads** from the gallery or the camera, for posts and the avatar. This replaces the "image URL" fields left over from the fake era.
- **Push with Firebase Cloud Messaging**, with production token handling.
- **Server notifications and settings**, with a live unread badge.
- **Socket.IO chat** following the agreed delivery rules.

## What Was Implemented

| Area | Pieces |
| --- | --- |
| Photos | `PhotoPickerButtons` (system Photo Picker + camera via `TakePicture` and a `FileProvider`, no permissions needed); `AndroidImagePreparer` (EXIF rotation, at most 2048 px, JPEG 85); `MediaRepositoryImpl` (sign → multipart upload → complete → wait for READY); create post sends `mediaId`, edit profile sends `avatarMediaId` / removes the avatar |
| Push | Firebase BoM 34 + `firebase-messaging`; `PushRegistrar` (`PUT /me/devices/{installationId}` after login, on every start, on `onNewToken`); `ConnectHubMessagingService`; six notification channels; Android 13 permission asked once; tapping opens the chat or the Activity tab (`DeepLinkBus`) |
| Notifications | `GET /notifications` (grouped, sentence written by the app), avatar + kind badge, open the post or the person, mark read / read all **up to the newest seen** (the server's own timestamp), **live unread badge** (REST + socket `notification:new`) |
| Settings | Dark mode / dynamic color stay on the device; language and **per-kind push switches** on the server (`PATCH /settings`, one field per change, optimistic with rollback) |
| Chat | `SocketIoChatSocket` (socket.io-client-java 2.1.1, WebSocket only, auth token, backoff); `ChatConnection` (connected only in the foreground and logged in; token refresh on UNAUTHORIZED; account disabled → logout); `ChatRepositoryImpl` (Room outbox, socket then REST, exactly once by `clientMessageId`, catch-up by seq, receipts, typing that fades, banners unless open or muted) |
| Chat UI | header with avatar and mute, time + ✓ / ✓✓ / Seen / Sending / "Tap to retry", "Load earlier messages", "Maya is typing...", auto-scroll; chat list with avatars and "You: ..."; unread badge on **Chats** in the drawer; **Message** button on profiles |
| Room v6 | `conversations` (seq positions, muted, receipts), `messages` (seq, `clientMessageId` UNIQUE, status = the outbox), `notifications` (actor, the server's `updatedAt` string); `MIGRATION_5_6` + MigrationTest 4 → 5 → 6 |
| Tests | **106 unit** (20 new: upload pipeline, chat rules, settings PATCH, view models) + **25 instrumented**, all passing |

## The Flows

```text
PHOTO   pick (gallery / camera) -> preview at once -> prepare on the phone (upright, 2048 px, JPEG)
        -> POST /media/uploads -> multipart/form-data to the storage (fields, then "file")
        -> POST /media/{id}/complete -> GET /media/{id} until READY (resized, EXIF/GPS removed)
        -> Post: POST /posts {content, mediaId}  |  Save profile: PATCH /me/profile {avatarMediaId}
        The responses carry the image URLs (imageUrl / thumbnailUrl / avatarUrl). No base64, no bytes in any database.

PUSH    login / app start / onNewToken -> PUT /me/devices/{installationId} {pushToken, ...}
        logout -> the server removes this installation's token (no more pushes)
        background: Android shows the push (its channel, replacing the same tag)
        foreground: the app shows it, except a chat message for the chat that is open

CHAT    foreground + logged in -> socket connected  |  background -> disconnected (the server pushes instead)
        send: Room SENDING -> socket ack (or REST) -> SENT ✓ ; no network: stays SENDING, resent on connect
        receive: store -> message:delivered (no push needed) -> open chat: read, no banner | else banner
        reconnect: resend the outbox, refresh the list, catch up the open chat after its newest seq
```

## Decisions (and why)

- **Uploads go straight to object storage, signed by the API.** The phone sends one multipart/form-data upload to the storage server (RustFS in development; S3 or Cloudflare R2 in production), at a URL the API signed for that one file: this key, JPEG, at most N bytes, 15 minutes. The bytes travel once, and no API worker is tied up by a slow mobile upload. The API stays in charge: it signs, checks, processes, and serves the URLs. The database keeps only storage keys, and responses never contain base64.
- **The photo is prepared on the phone too.** A 4,000 px HEIC photo becomes a 2048 px JPEG of a few hundred KB, rotated upright (re-encoding drops the EXIF rotation tag, so it's applied first). The server still validates and processes everything: the phone's work is for speed, not trust.
- **Upload while typing.** Picking a photo starts its upload, so "Post" is usually instant. Post is disabled only while the upload is still running.
- **`AvatarChange` (Keep / Remove / NewPhoto).** "Send only what changed": no avatar field keeps the current avatar, `avatarUrl: null` removes it, and `avatarMediaId` sets the new one. Built as a JSON object so "absent" and "null" stay different.
- **The socket only in the foreground.** That's the agreed rule. A background socket would need a foreground service, which drains the battery and is restricted by Android. Push is the platform's way to reach a sleeping app.
- **Room is the outbox.** A message is on screen the moment you tap Send, survives the app being killed, and is resent with the same `clientMessageId`. The server answers a resend with the stored message, so there are never duplicates. A network failure keeps it "Sending" and it's resent automatically. A refusal (blocked, rate limited) shows "Tap to retry".
- **Delivered at once, read when seen.** The phone confirms every message it stores (`message:delivered`). That's what tells the server not to send the fallback push. "Read" is sent only while the chat is really on screen (`LifecycleStartEffect`, not just "the screen exists").
- **Read is reported once per position.** Found by a test: a message arriving in an open chat never raised the local unread count, so the old "nothing unread, skip" check never told the server. The other person would never have seen "Seen".
- **`google-services.json` stays out of git** (a public repository). The Google Services plugin is applied only when the file exists. Without it the app builds and runs with push off, so CI and other machines still build.
- **Notifications are data; the app writes the sentence.** "Maya Chen and 12 others liked your post" is written from `{kind, actors, actorCount}` when caching. "Mark all read" sends the server's own `updatedAt` string, unchanged, because millisecond rounding would leave the newest one unread.

## Verified

| Check | Result |
| --- | --- |
| Unit tests | **110 pass**: upload pipeline (order of multipart parts, no token to storage, FAILED reason), chat (ack replaces local copy, REST fallback without socket-only fields, offline outbox resent with the same id, refusal → retry, delivered/read, banners, muted, my other device, catch-up by `afterSeq`, receipts, typing fade, unknown chat fetched first), settings (one field per PATCH, rollback), view models |
| Instrumented (Pixel 10 Pro emulator) | **25 pass**: Room v6 chat DAO (exactly once, outbox order, preview only forward, no cascade on upsert), notifications DAO, **migrations 4 → 5, 5 → 6, 4 → 6** against the exported schemas, Compose screens |
| App start | Firebase initializes (`FirebaseApp initialization successful`), login screen, no crash |
| Live flows | Chat with Maya's bot, banners, notifications, photos, settings (your check); with iOS: see below |

Found and fixed while building:
- `5.json` had been overwritten when the notification entity changed before the version was raised to 6. It was restored from the 8A commit; MigrationTest caught it.
- The device's locale was sent as `toLanguageTag()`. With Android 14+ regional preferences that's `en-US-u-fw-mon-mu-celsius`; the server's pattern refuses the `-u-` part, so the whole push registration failed (422, no token stored). Found by the iOS live check (a region override gave `en-US-u-rg-pkzzzz` there). Both apps now send language and region only (`en-US`); `LocaleTagTest`.
- The server refuses unknown fields, and `null` optional fields (`conversationId` in a REST body, `userId` in typing) would have been sent. They're now left out (`@EncodeDefault(NEVER)`).

## Cross-Platform Check (Android ↔ iOS, live)

`demo` on the iPhone simulator, `omar` on the Android emulator, both on the same local API.

| Check | Result |
| --- | --- |
| Device registration | Omar's Android device stored with a real FCM token, `ANDROID`, `en-US` |
| iOS → Android, chat open | Delivered over the socket at once; ✓✓ then "Seen" on iOS |
| Android → iOS, chat open | "Omar Malik is typing…" shown on iOS, then the reply appeared live and was read at once |
| iOS off the chat | In-app banner on iOS; receipts correct (delivered 3, read 2) |
| Android off the chat (app open) | In-app heads-up banner; tapping it opened the right conversation |
| Android in the background | Socket off → the server's fallback sent 1 FCM push (`HTTP 200`, `last_pushed_seq=4`) → Android showed "Demo User: Background push check from iOS" on the `messages` channel, tag `chat:<id>` → tapping it opened that conversation with the message in place |

Found and fixed during this check (Android):
- **Read receipts were never sent and the chat was never "open"** (so banners showed even while looking at the chat). Compose runs `LifecycleStartEffect` BEFORE `LaunchedEffect`, so `onVisible()` ran while the conversation id was still empty and did nothing. `onVisible(conversationId)` / `onHidden(conversationId)` now receive the id and load it themselves (idempotent). New test: "visible BEFORE load (the real Compose order) still opens the chat and marks it read". 110 unit tests.

Emulator note: the first background push was accepted by FCM but sat undelivered until the emulator's network was toggled (`adb shell svc wifi disable/enable`): the emulator's Google Play connection had gone stale after hours of uptime. That is an emulator issue, not an app one; on a real phone Google Play keeps that connection alive.

## How to Try It

1. Log in as `demo@connecthub.app`. Allow notifications when asked.
2. **Edit profile** → Gallery or Camera → Save. The avatar is the uploaded photo (served from storage).
3. **Create post** → Gallery → type → Post. The post shows the processed image.
4. Open Maya's profile → **Message**. Write to her: the bot confirms delivery (✓✓), reads (Seen), shows "typing", and replies.
5. Send Maya a message and go straight back to the feed: her reply (about a second later) arrives as an in-app banner. Send another while staying on her chat: no banner, it's on screen.
6. Put the app in the **background** and have another account message demo (Maya via Swagger, or ask Claude to send one): the socket is off, so the server pushes through **FCM** and Android shows it. Tap it: the chat opens.
7. Settings → turn "Likes" off: the server stops pushing likes to every device of this account.

Emulator setup: `adb reverse tcp:9000 tcp:9000` (images and uploads at `localhost:9000`). The API is reached at `10.0.2.2:8006`.

## Next

Done: iOS 8A / 8B and the cross-platform check. Left on iOS only: the Firebase package and a push test (needs a paid APNs key).
