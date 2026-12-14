# API

Live, interactive reference: `http://localhost:8080/swagger-ui.html` (spec at `/v3/api-docs`). Click **Authorize** and paste `APP_API_KEY`.

| Method | Path | Purpose |
|--------|------|---------|
| GET | `/connect/{platform}` | Start login (open in the browser) |
| GET | `/callback/{platform}` | OAuth return |
| GET | `/api/accounts` | List accounts |
| PUT | `/api/accounts/{platform}/token` | Connect with a pasted token |
| DELETE | `/api/accounts/{id}` | Disconnect and delete history |
| POST | `/api/posts` | Publish (multipart) |
| GET | `/api/posts` | Last 100 posts |
| GET | `/api/posts/{id}` | One post |

```bash
curl -H "X-API-Key: $APP_API_KEY" -H "Idempotency-Key: demo-1" \
  -F accountId=<id> -F title="My video" -F privacy=private -F file=@video.mp4 \
  http://localhost:8080/api/posts
```

With `mediaUrl` (Instagram), also send `mediaType`, for example `video/mp4`.
