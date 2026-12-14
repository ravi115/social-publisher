# social-publisher
Publish to YouTube, LinkedIn and Instagram through one API, from your own machine.

> Early version: tested with a faked YouTube, not yet against any real platform.

## Install
Needs JDK 25, Gradle 9.8 and Docker (the build's tests use it).

```bash
git clone https://github.com/ravi115/social-publisher.git && cd social-publisher/social-publisher   # the Gradle project
gradle build
docker build -t social-publisher:local .
export APP_API_KEY=$(openssl rand -hex 24) APP_ENCRYPTION_KEY=$(openssl rand -base64 32)
echo "Save these:" && env | grep ^APP_
export OAUTH_REDIRECT_BASE=https://publisher.example.com/social-publisher   # your own address
docker run -d -p 127.0.0.1:8080:8080 -v social-publisher-data:/data \
  -e APP_API_KEY -e APP_ENCRYPTION_KEY -e OAUTH_REDIRECT_BASE social-publisher:local
```
Then add your platform client IDs and secrets as described in [docs/docker.md](docs/docker.md) put your HTTPS proxy in front of port 8080, and open `<your address>/swagger-ui.html`.

## Docs
[Requirements](docs/prd.md) · [Architecture](docs/architecture.md) · [Low level design](docs/lld.md) · [Database](docs/database.md) · [Docker](docs/docker.md) · [API](docs/api.md) · [Security](docs/security.md)

## License
[MIT](LICENSE). Each platform's own API terms apply to what you publish.
