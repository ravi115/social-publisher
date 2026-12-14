# Security

| Threat | Control |
|--------|---------|
| Token theft from the database | AES-256-GCM, key outside the database |
| Another web page calling the local API | `X-API-Key` on `/api/**` |
| Forged OAuth callback | Random, single-use `state`, 10 minutes |
| Network access from outside | Port bound to `127.0.0.1` |
| Secrets in git | `.env` ignored, `.env.example` empty |

## Known gaps
- Login codes pass through the Lambda when it is used. Keep its logging of query strings off.
- `/connect/**`, Swagger and health are open to anything on the machine.
- Single user, no key rotation.
