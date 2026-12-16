#!/bin/sh
# Runs before nginx starts (nginx image's /docker-entrypoint.d): the app reads config.json before it boots.
set -eu

json() { printf '%s' "$1" | sed 's/\\/\\\\/g; s/"/\\"/g'; }

cat > /usr/share/nginx/html/config.json <<JSON
{
  "apiUrl": "$(json "$API_URL")",
  "issuer": "$(json "$OIDC_ISSUER")",
  "clientId": "$(json "$OIDC_CLIENT_ID")"
}
JSON
echo "config.json: API $API_URL, issuer $OIDC_ISSUER, client $OIDC_CLIENT_ID"
