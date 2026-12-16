# shop-clerk: built with Node, served by nginx. The image is the same for every environment; the container writes
# config.json (API URL, OpenID issuer, client id) from its environment when it starts (docs/adr/0024).
#
#   docker build -t shop/shop-clerk frontend/shop-clerk
#   docker run -p 3001:8080 -e API_URL=http://localhost:8080 -e OIDC_ISSUER=http://localhost:8180/realms/shop shop/shop-clerk

FROM node:26-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npx ng build --configuration production

FROM nginx:1.29-alpine
COPY docker/nginx.conf /etc/nginx/conf.d/default.conf
COPY docker/40-write-config.sh /docker-entrypoint.d/40-write-config.sh
COPY --from=build /app/dist/shop-clerk/browser /usr/share/nginx/html
ENV API_URL=http://localhost:8080 \
    OIDC_ISSUER=http://localhost:8180/realms/shop \
    OIDC_CLIENT_ID=shop-clerk
EXPOSE 8080
