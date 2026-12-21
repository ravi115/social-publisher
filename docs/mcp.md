# MCP

**Status: built and tested.**

An MCP server lets an AI client (Claude Code, Claude Desktop) upload and manage posts through tools. It is the same service as the REST API, with the same rules and the same payloads.

## What it is
| | |
|---|---|
| Library | None: a small handler of the protocol (JSON-RPC over `POST`) in the module; the Spring AI starter serves one fixed list of tools, and ours depends on the registered platforms and on the endpoint |
| Transport | Streamable HTTP, **stateless**: no session and no stream (`GET` and `DELETE` are `405`), so any replica can answer any call; protocol versions 2025-11-25, 2025-06-18, 2025-03-26 and 2024-11-05 |
| Endpoint | `https://<your domain>/social-publisher/mcp` lists the tools of every registered platform; `/social-publisher/mcp/{platform}` (`instagram`, `youtube`, `linkedin`) lists only that platform's tools. Caddy already passes `/social-publisher/*` |
| Module | `mcp`, package `com.socialpublisher.cloud.mcp`; it calls the service interfaces of `api`, never HTTP, and reuses the REST mappers and the one error mapper (`ProblemMapper`) so the payloads and errors are the same |

## Sign-in
- Every call to `/mcp` needs the header `X-API-Key`, the same key as the REST API (`APP_API_KEY`); without it the answer is `401` before any tool runs.
- The existing `AuthFilter` covers `/mcp` as well as `/api/**`; nothing else is added.
- Later the key is replaced by OAuth 2.1 on the same endpoint; the tools do not change.

**Claude Code** reads the key from an environment variable, so the file holds no secret:
```bash
export SOCIAL_PUBLISHER_API_KEY=<the key>
claude mcp add --transport http social-publisher https://localhost/social-publisher/mcp \
  --header "X-API-Key: ${SOCIAL_PUBLISHER_API_KEY}"
```
or in `.mcp.json`:
```json
{ "mcpServers": { "social-publisher": { "type": "http", "url": "https://localhost/social-publisher/mcp",
  "headers": { "X-API-Key": "${SOCIAL_PUBLISHER_API_KEY}" } } } }
```
Locally Caddy uses its own certificate; if the client refuses it, use `http://localhost:8080/social-publisher/mcp`.

## What is exposed
Only what is needed to upload and manage posts on the three platforms: 24 tools.

**Which tools a client sees** is decided by the endpoint it connects to:
| Endpoint | `tools/list` |
|---|---|
| `/mcp` | The common tools and the tools of **every registered platform**; a platform that is not registered or is disabled has no tools |
| `/mcp/{platform}` | The common tools and the tools of that platform only, for a client that uploads to one platform and wants a short list |

The common tools are `list_accounts`, `get_upload` and `list_uploads`. Both endpoints are stateless and take the same `X-API-Key`; an unknown or unregistered platform in the path is `404`.

| Not exposed | Why |
|---|---|
| Register, change, disable, delete a platform | Admin work with secrets |
| Start a sign-in, callback, disconnect | A browser flow; disconnect deletes data |
| Health, Swagger, the UI | Not operations |

## How the tools behave
- **One tool per REST call**, named `<platform>_<action>`. The fields are the **platform's own**, unchanged, flat, plus `account_id` and our file links (`video_url`, `image_url`, ...).
- **`extra`** (object, optional) on every upload and change tool: any other field the platform's API takes, passed unchanged. It cannot replace a field we set.
- **Uploads are asynchronous.** A post tool answers `{upload_id, status}` at once; call `get_upload` until `PUBLISHED` or `FAILED` (a reel takes about a minute, a long video longer).
- **Posting twice posts twice.** There is no duplicate check; do not repeat a post tool after an answer.
- **Files are public HTTPS links** that answer a plain `GET` and give the file's size.
- **Errors** are a tool result with `isError: true` and the REST error body (`source`, `status`, `detail`, `platform_error`); nothing is hidden or reworded.
- **Annotations** tell the client what is safe: `readOnlyHint` on get and list, `destructiveHint` on delete, `idempotentHint` on change.
- **The descriptions are for the model**: what it does, what is required, the platform's limits in one line, and the safe way to use it.

## Tools

### Accounts and uploads
| Tool | Description (what the model reads) | Fields |
|---|---|---|
| `list_accounts` | Lists the connected accounts with their `account_id`, platform, name and status (`CONNECTED` or `EXPIRED`). Call it first: every other tool needs an `account_id`. An `EXPIRED` account must be reconnected in the UI. | `platform` (optional filter) |
| `get_upload` | Status of one upload: `ACCEPTED`, `PROCESSING`, `PUBLISHING`, `PUBLISHED` or `FAILED`. When `PUBLISHED` it has `post_id` and `permalink`; when `FAILED` it has `error`. Poll every few seconds. | `account_id`, `upload_id` |
| `list_uploads` | Lists an account's uploads, newest first. Use it to find an upload whose `upload_id` was lost. | `account_id`, `status`, `platform`, `post_type`, `page`, `size` (at most 200) |

### Instagram
| Tool | Description (what the model reads) |
|---|---|
| `instagram_post_reel` | Posts a reel from a public video link. Needs `video_url` (MP4 or MOV, 3 s to 15 min, 300 MB, 9:16 best). Cannot be changed or deleted afterwards. |
| `instagram_post_image` | Posts a picture from a public link. Needs `image_url` (JPEG only, 8 MB, shape 4:5 to 1.91:1). |
| `instagram_post_story` | Posts a story that disappears after 24 hours. Needs exactly one of `image_url` or `video_url`. A story has no caption or text: put text in the picture. |
| `instagram_post_carousel` | Posts 2 to 20 pictures and videos as one post. Needs `items`, each with exactly one of `image_url` or `video_url`. |
| `instagram_list_posts` | Lists the account's posts, newest first, with `id`, `caption`, `permalink`, `media_type`. Use it to find a `post_id`. Pass `after` from the last answer for the next page. |
| `instagram_get_post` | Gets one post by `post_id`: `permalink`, `media_type`, `timestamp`. |

**Reel fields.** `account_id` and `video_url` are required.
| Field | Meaning |
|---|---|
| `caption` | Text under the post; at most 2,200 characters, 30 hashtags, 20 mentions |
| `cover_url` | Cover picture (JPEG, 8 MB); wins over `thumb_offset` |
| `thumb_offset` | Take the cover from this millisecond of the video |
| `share_to_feed` | `true` also shows the reel in the profile grid; `false` only in the Reels tab |
| `audio_name` | Renames the audio track; allowed once |
| `user_tags` | People to tag: `[{username}]` |
| `collaborators` | Up to 3 usernames invited as co-authors |
| `location_id` | The place's ID |
| `is_ai_generated` | Labels the post as made with AI |
| `trial_params` | Makes it a trial reel, shown to non-followers first |

**Image fields.** `image_url` is required; `caption`, `alt_text` (screen-reader text, 1,000 characters), `user_tags` (each `{username, x, y}`, `x` and `y` between 0 and 1), `collaborators`, `location_id`, `is_ai_generated` as for a reel.
**Story fields.** One of `image_url` or `video_url` (video: 3 to 60 s, 100 MB); optional `user_tags`.
**Carousel fields.** `items` (2 to 20; each item `image_url` or `video_url`, optional `alt_text`, `user_tags`); optional `caption`, `collaborators`, `location_id`, `is_ai_generated`.

### YouTube
| Tool | Description (what the model reads) |
|---|---|
| `youtube_upload_video` | Uploads a video or a Short from a public link (a vertical or square video up to 3 minutes becomes a Short by itself). **Always send `status.privacyStatus`: if it is left out the video is public at once.** Recommended: upload as `unlisted` (or `private`), check it with `youtube_get_video`, then make it public with `youtube_update_video`. |
| `youtube_list_videos` | Lists the channel's videos, newest first, with `videoId`, title and `privacyStatus`. Pass `pageToken` from the last answer for the next page. |
| `youtube_get_video` | Gets one video: `snippet`, `status`, `processingDetails`. Use it before a change and to see whether YouTube has finished processing. |
| `youtube_update_video` | Changes a video. **Every part you send replaces the old part**: send the whole `snippet` (with `title` and `categoryId`) or the whole `status`, copied from `youtube_get_video` with only your change, or the rest is emptied. To publish an unlisted video, resend its `status` with `privacyStatus` `public`. |
| `youtube_delete_video` | Deletes a video for good. It cannot be undone. Ask the user first. |

**Upload fields.** `account_id` and `video_url` are required; the rest is YouTube's own body.
| Field | Meaning |
|---|---|
| `thumbnail_url` | Cover picture; set after YouTube has processed the video |
| `snippet.title` | Up to 100 characters, no `<` or `>` |
| `snippet.description` | The description |
| `snippet.tags` | Up to 500 characters in all |
| `snippet.categoryId` | Category number, for example `22` (People and Blogs) |
| `status.privacyStatus` | `private`, `unlisted` or `public`; left out means public |
| `status.publishAt` | Go public at this time (ISO 8601); only with `private` |
| `status.selfDeclaredMadeForKids` | `true` if made for children |
| `notifySubscribers` | `false` stops the new-video notification; default `true` |

`PUBLISHED` means the file has arrived and the video exists; YouTube may still be processing it.

### LinkedIn
| Tool | Description (what the model reads) |
|---|---|
| `linkedin_post_text` | Posts text. Needs `commentary`. |
| `linkedin_post_images` | Posts 1 to 20 pictures (JPG, PNG, GIF). Needs `images`, each with `image_url` and optional `altText`. |
| `linkedin_post_video` | Posts a video (MP4, 3 s to 30 min, up to 500 MB). Needs `video_url`; optional `title`, `thumbnail_url`, `captions_url` (SRT, English). |
| `linkedin_post_document` | Posts a document (PDF, PPT, PPTX, DOC, DOCX; 100 MB, 300 pages). Needs `document_url` and `title`. |
| `linkedin_post_article` | Posts a link with a card. Needs `article.source`; LinkedIn does not read the page, so send `title`, `description` and `thumbnail_url` yourself. |
| `linkedin_post_poll` | Posts a poll: a question of up to 140 characters and 2 to 4 options of up to 30. A poll cannot be edited later. |
| `linkedin_post_reshare` | Shares another post. Needs `reshareContext.parent`, the post's URN. |
| `linkedin_get_post` | Gets a post by URN. LinkedIn allows this only for approved apps; if it refuses, its refusal is returned. |
| `linkedin_update_post` | Changes only the text (`commentary`), the button label and its link. Media and polls cannot be changed. |
| `linkedin_delete_post` | Deletes a post. It cannot be undone. Ask the user first. |

**Fields every post takes** (LinkedIn's own, all optional except where said above):
| Field | Meaning |
|---|---|
| `commentary` | The text. Put a backslash before each of `\ \| { } @ [ ] ( ) < > # * _ ~`; a hashtag is `{hashtag\|\#\|Name}` |
| `visibility` | `PUBLIC`, `CONNECTIONS` or `LOGGED_IN` |
| `distribution.feedDistribution` | `MAIN_FEED` shows it in feeds; `NONE` does not |
| `isReshareDisabledByAuthor` | `true` stops others from resharing |
| `contentCallToActionLabel` | Button: `APPLY`, `DOWNLOAD`, `LEARN_MORE`, `SIGN_UP`, `SUBSCRIBE`, `REGISTER`, `JOIN`, `ATTEND`, `REQUEST_DEMO`, `SEE_MORE`, `BUY_NOW`, `SHOP_NOW`, `VIEW_QUOTE` |
| `contentLandingPage` | Where the button goes |

We set `author` and `lifecycleState`; the caller never sends them. `post_id` is the URN (`urn:li:share:123`).

## Where the text lives
- Each tool's description is in `mcp/src/main/resources/mcp-tool-descriptions.json`, written from the platform's own documentation ([knowledgebase](../knowledgebase/curl/)), shortened, and kept in this file in the same words; a unit test fails if they differ. The field descriptions are in `ToolCatalog` and follow the tables above.
- If the text of a tool changes, this file changes with it, as `api.md` and `social-publisher.yaml` do.

## Tests
- **Unit:** each tool maps its fields to the same body the REST call builds and calls the same service; the descriptions are present and none is empty.
- **API (Karate, real image):** `tools/list` returns the 24 tools on `/mcp`, only one platform's and the common ones on `/mcp/{platform}`, with their annotations; a call without the key is `401`; one post tool per platform reaches `PUBLISHED` on the mock; an `EXPIRED` account and a bad field give `isError: true`.
