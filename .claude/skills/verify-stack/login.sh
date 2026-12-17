#!/usr/bin/env bash
# login.sh <client> <port> <user>: signs in like a browser (authorization code + PKCE through Keycloak's login form)
# and prints the access token. The password is the user name (dev realm).
#   REDIRECT=http://shop.localhost:9090/ login.sh shop-web 0 alice   # redirect URI other than http://localhost:<port>/
# Prints the token on stdout only; capture it with TOKEN=$(login.sh … 2>/dev/null).
set -euo pipefail
client=$1 port=$2 user=$3
kc=${KEYCLOAK:-http://localhost:8180}/realms/shop/protocol/openid-connect
redirect=${REDIRECT:-"http://localhost:$port/"}
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT

verifier=$(head -c 48 /dev/urandom | base64 | tr -d '=+/\n' | cut -c1-64)
challenge=$(printf '%s' "$verifier" | openssl dgst -sha256 -binary | base64 | tr '+/' '-_' | tr -d '=')

page=$(curl -s -c "$work/jar" -b "$work/jar" \
  "$kc/auth?client_id=$client&response_type=code&scope=openid&redirect_uri=$redirect&code_challenge=$challenge&code_challenge_method=S256&state=s1")
action=$(printf '%s' "$page" | grep -o 'action="[^"]*"' | head -1 | sed 's/action="//; s/"$//; s/&amp;/\&/g')
[ -n "$action" ] || { echo "no login form for $client (unknown client or redirect URI?)" >&2; exit 1; }

location=$(curl -s -o /dev/null -w '%{redirect_url}' -c "$work/jar" -b "$work/jar" \
  --data-urlencode "username=$user" --data-urlencode "password=$user" "$action")
code=$(printf '%s' "$location" | sed -n 's/.*[?&]code=\([^&]*\).*/\1/p')
[ -n "$code" ] || { echo "no code for $client/$user, redirected to: $location" >&2; exit 1; }

curl -s -H "Origin: ${redirect%/}" -D "$work/headers" -d grant_type=authorization_code -d "client_id=$client" \
  -d "code=$code" -d "redirect_uri=$redirect" -d "code_verifier=$verifier" "$kc/token" | jq -r .access_token
grep -i '^access-control-allow-origin' "$work/headers" >&2 || echo "token endpoint: no CORS header for ${redirect%/}" >&2
