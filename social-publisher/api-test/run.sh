#!/bin/sh
# Runs the API tests against the image on H2, PostgreSQL or MySQL, using throwaway containers.
# Usage: api-test/run.sh [h2|postgres|mysql]   (from social-publisher/, after building social-publisher:local)
set -eu
db=${1:-h2}
net=sp-api-test
cleanup() { docker rm -f sp-api-test-app sp-api-test-db >/dev/null 2>&1 || true; docker network rm $net >/dev/null 2>&1 || true; }
trap cleanup EXIT
cleanup
docker network create $net >/dev/null
env_db=""
case $db in
  postgres)
    docker run -d --name sp-api-test-db --network $net -e POSTGRES_PASSWORD=test -e POSTGRES_DB=publisher postgres:17 >/dev/null
    until docker exec sp-api-test-db pg_isready -h 127.0.0.1 -q; do sleep 1; done
    env_db="-e DB_URL=jdbc:postgresql://sp-api-test-db/publisher -e DB_USER=postgres -e DB_PASSWORD=test" ;;
  mysql)
    docker run -d --name sp-api-test-db --network $net -e MYSQL_ROOT_PASSWORD=test -e MYSQL_DATABASE=publisher mysql:8 >/dev/null
    until docker exec sp-api-test-db mysqladmin ping -h 127.0.0.1 -ptest --silent >/dev/null 2>&1; do sleep 2; done
    env_db="-e DB_URL=jdbc:mysql://sp-api-test-db/publisher -e DB_USER=root -e DB_PASSWORD=test" ;;
esac
mock=http://host.docker.internal:9099
platform_env=""
for p in YOUTUBE LINKEDIN INSTAGRAM; do
  for u in AUTHORIZE TOKEN API; do platform_env="$platform_env -e APP_${p}_${u}_URL=$mock"; done
done
# shellcheck disable=SC2086
docker run -d --name sp-api-test-app --network $net --add-host host.docker.internal:host-gateway -p 127.0.0.1:8081:8080 \
  -e APP_API_KEY=api-test-key -e APP_ENCRYPTION_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA= \
  -e OAUTH_REDIRECT_BASE=https://test.invalid/social-publisher $env_db $platform_env social-publisher:local >/dev/null
i=0
until curl -fs http://localhost:8081/social-publisher/actuator/health >/dev/null 2>&1; do
  i=$((i+1)); [ $i -lt 90 ] || { docker logs sp-api-test-app | tail -40; exit 1; }; sleep 2
done
gradle :api-test:test -PbaseUrl=http://localhost:8081/social-publisher
