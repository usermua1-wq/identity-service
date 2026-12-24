# Production image: Caddy with the built frontend. Its Caddyfile is mounted from deploy/; see docs/DEPLOY.md.
FROM node:24-slim AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM caddy:2-alpine
COPY --from=build /src/dist /srv
