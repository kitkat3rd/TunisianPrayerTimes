# Google Play Developer API helpers, sourced by the Release and Promote workflows' steps (bash -e -o pipefail).
#
# play_sign_in  Signs in as the service account in PLAY_SERVICE_ACCOUNT_JSON. Sets PLAY_EMAIL and PLAY_TOKEN (an
#               access token for about an hour, masked in the log). The private key is signed from memory and
#               never written to disk.
# play_call     curl with PLAY_TOKEN; prints the answer's body. On an HTTP error it prints Google's own message
#               (no permission, API disabled, unknown app) and returns 1.
# play_edit_*   An edit is Play's draft of changes to the app: opening one and deleting it changes nothing.

PLAY_API="https://androidpublisher.googleapis.com/androidpublisher/v3/applications"

play_call() {
  local response status
  response=$(curl -sS -w '\n%{http_code}' "$@")
  status=${response##*$'\n'}
  response=${response%$'\n'*}
  if [[ "$status" != 2* ]]; then
    echo "::error::HTTP $status from ${*: -1}: $(jq -c '.error // .' <<< "$response" 2> /dev/null || echo "$response")" >&2
    return 1
  fi
  printf '%s' "$response"
}

play_sign_in() {
  local account=$PLAY_SERVICE_ACCOUNT_JSON header claims signature now answer
  if ! jq -e '.type == "service_account" and (.client_email | length > 0) and (.private_key | length > 0)' \
      <<< "$account" > /dev/null; then
    echo "::error::PLAY_SERVICE_ACCOUNT_JSON is not a service account's JSON key" >&2
    return 1
  fi
  PLAY_EMAIL=$(jq -r '.client_email' <<< "$account")
  b64url() { openssl base64 -A | tr '+/' '-_' | tr -d '='; }
  now=$(date +%s)
  header=$(printf '{"alg":"RS256","typ":"JWT"}' | b64url)
  claims=$(jq -cn --arg iss "$PLAY_EMAIL" --argjson iat "$now" '{iss: $iss, iat: $iat, exp: ($iat + 600),
    scope: "https://www.googleapis.com/auth/androidpublisher", aud: "https://oauth2.googleapis.com/token"}' | b64url)
  signature=$(printf '%s.%s' "$header" "$claims" |
    openssl dgst -sha256 -sign <(jq -r '.private_key' <<< "$account") | b64url)
  answer=$(play_call https://oauth2.googleapis.com/token \
    --data-urlencode grant_type=urn:ietf:params:oauth:grant-type:jwt-bearer \
    --data-urlencode "assertion=$header.$claims.$signature")
  PLAY_TOKEN=$(jq -r '.access_token // empty' <<< "$answer")
  if [ -z "$PLAY_TOKEN" ]; then
    echo "::error::Google gave no access token to $PLAY_EMAIL" >&2
    return 1
  fi
  echo "::add-mask::$PLAY_TOKEN"
}

# play_edit_open PACKAGE: prints the new edit's id.
play_edit_open() {
  play_call -X POST -H "Authorization: Bearer $PLAY_TOKEN" -H 'Content-Length: 0' "$PLAY_API/$1/edits" | jq -r '.id'
}

# play_edit_get PACKAGE EDIT PATH: prints the JSON at edits/EDIT/PATH, for example "tracks" or "tracks/production".
play_edit_get() {
  play_call -H "Authorization: Bearer $PLAY_TOKEN" "$PLAY_API/$1/edits/$2/$3"
}

# play_edit_delete PACKAGE EDIT
play_edit_delete() {
  play_call -X DELETE -H "Authorization: Bearer $PLAY_TOKEN" "$PLAY_API/$1/edits/$2" > /dev/null
}
