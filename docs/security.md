# Security
- Tokens are encrypted with AES-256-GCM; the key is not stored in the database.
- `/api/**` needs an API key. Bind the port to `127.0.0.1` unless it sits behind HTTPS.
- Login `state` is random, single use and expires in 10 minutes.
- Publishing is never retried automatically.
- Planned AWS credentials in the container need a narrowly scoped IAM user.
