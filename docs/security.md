# Security
- Tokens are encrypted with AES-256-GCM; the key is not stored in the database.
- `/api/**` needs an API key. Bind the port to `127.0.0.1` unless it sits behind HTTPS.
- Login `state` is random, single use and expires in 10 minutes.
- Publishing is never retried automatically.
- A `mediaUrl` must be public HTTPS; redirects and internal network addresses are refused. The address is checked before the request, so a hostile DNS server could still change it in between.
- Login codes go straight from the platform to the app, over HTTPS.
