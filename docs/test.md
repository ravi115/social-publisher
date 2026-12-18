# Test

**Status: built.**

| Level | Tests | Tool | Runs |
|---|---|---|---|
| API (main) | Every endpoint of the running Docker image | [Karate](https://docs.karatelabs.io) 2 (`karate-junit6` 2.1.4) | `api-test/run.sh h2`, `postgres` or `mysql` |
| Unit | Classes on their own: [cases in the LLD](lld.md#unit-tests) | JUnit, Mockito, AssertJ | `gradle build` |
| Manual | Real sign-in and the page | A browser | Before a release |

**Why Karate:** tests are readable request and response files, it checks JSON shapes without Java classes, and it includes a mock server. Selenium drives browsers, so it does not test an API.

## How the API tests run
```mermaid
flowchart LR
  K[Karate tests] -->|REST| S[social-publisher<br>Docker image]
  S --> D[(H2, PostgreSQL or MySQL)]
  S -->|platform URLs set to the mock| M[Karate mock:<br>fake YouTube, LinkedIn, Instagram]
```

- The tests live in the module `social-publisher/api-test` and call the image as a client would.
- No real platform is called. The platform URLs are [configuration](lld.md#platform-clients), pointed at the mock.
- A sign-in is tested end to end: connect, take `state` and the cookie, call the callback with a test code.
- `api-test/run.sh <database>` starts throwaway containers, runs the suite and removes them. Run it once for each of H2, PostgreSQL and MySQL.
- Each scenario removes what it creates.

## API test cases

### Authorization
| Case | Expected |
|---|---|
| Every `/api/**` endpoint without a key | `401` with the problem body |
| Every `/api/**` endpoint with a wrong key | `401` |
| Swagger UI, spec, health, page without a key | `200` |

### Platform registration
| Case | Expected |
|---|---|
| Register each platform | `201`; `callback_url` correct; no `client_secret` |
| Name in lower or mixed case | Accepted, returned in capitals |
| Unknown platform name | `400` |
| Each required `app_config` key left out, one at a time | `400` |
| Register the same platform twice | `409` |
| Supported list before and after registering | Three platforms; `registered`, keys, `post_types`, `operations` as in [api](api.md) |
| List, get one | `200`, same object |
| Get, update or delete an unregistered platform | `404` |
| Update `app_config` | `200`; new values; `updated_at` changed |
| Disable with a message, and without one | `200`; given or default message |
| Enable again | `enabled` true; no `message` |
| Delete without accounts | `204`, then `404` |
| Delete with an account | `409` |

### Sign-in
| Case | Expected |
|---|---|
| Connect, for each platform | `200`; authorization URL has the client ID, `state` and callback URL; cookie set |
| Connect an unregistered platform | `404` |
| Connect a disabled platform | `503` with its message |
| Successful callback | `302 ?connected=...`; account listed |
| Same account signs in again | One account, updated |
| Instagram sign-in with two accounts on different result pages, and a Page with none | Two accounts |
| Instagram sign-in when no Page has an Instagram account | `?error=platform`; nothing saved |
| User cancelled | `?error=cancelled` |
| Unknown, reused or missing `state`; cookie missing or different | `?error=expired` |
| A required permission not granted | `?error=permissions`; nothing saved |
| Mock returns an error | `?error=platform`; nothing saved |
| Platform disabled between connect and callback | `?error=unavailable` |

### Accounts
| Case | Expected |
|---|---|
| List all, and by platform | `200`; no tokens in the response |
| Get one | `200` |
| Token past its expiry, no refresh token | `status` `EXPIRED` |
| Disconnect | `204`, then `404` |

## Manual checks
These need the public HTTPS address and real developer apps.

- For each platform: **Connect**, sign in, and see the account listed.
- Cancel a sign-in and see the message on the page.
- Disable a platform and see its message and the greyed out button.
