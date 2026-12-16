FROM node:24-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM caddy:2-alpine
LABEL org.opencontainers.image.title="social-publisher-ui" \
      org.opencontainers.image.description="Web UI for social-publisher; serves HTTPS and proxies the API." \
      org.opencontainers.image.source="https://github.com/ravi115/social-publisher"
COPY Caddyfile /etc/caddy/Caddyfile
COPY --from=build /app/dist /srv
EXPOSE 80 443
