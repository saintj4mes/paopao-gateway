#!/bin/bash
set -euo pipefail
umask 077
client=app/src/prod/google-services.json
export PAOPAO_GATEWAY_KEYSTORE_PATH=/run/signing/gateway.keystore
cleanup() { rm -f "$client" "$PAOPAO_GATEWAY_KEYSTORE_PATH"; }
trap cleanup EXIT
printf '%s' "$GATEWAY_FIREBASE_ANDROID_CONFIG_B64" | base64 -d >"$client"
unset GATEWAY_FIREBASE_ANDROID_CONFIG_B64
node -e '
const p = require("./app/src/prod/google-services.json");
if (p.project_info.project_id !== "paopao-gateway" ||
    !p.client.some(c => c.client_info.android_client_info.package_name === "ph.paopao.gateway")) {
  throw Error("Wrong Firebase project or Android client");
}'
certificate=4dce3f5452ac95760aaf39ba561290a24114374bc6f81e50ca938fb4afe6a541
gradle=(bash gradlew --no-daemon --max-workers=3 --console=plain :app:testProdDirectDebugUnitTest :app:lintProdDirectRelease :app:compileProdDirectReleaseJavaWithJavac)
case "$GATEWAY_CHECK_ONLY" in
  true)
    unset GATEWAY_ANDROID_KEYSTORE_B64 PAOPAO_GATEWAY_KEYSTORE_PASSWORD PAOPAO_GATEWAY_KEY_ALIAS PAOPAO_GATEWAY_KEY_PASSWORD
    "${gradle[@]}"
    echo 'Production checks passed. No signing requested.'
    exit 0 ;;
  false) ;;
  *) echo 'Expected true or false for GATEWAY_CHECK_ONLY' >&2; exit 1 ;;
esac
: "${GATEWAY_ANDROID_KEYSTORE_B64:?Missing Gateway keystore}" "${PAOPAO_GATEWAY_KEYSTORE_PASSWORD:?}" "${PAOPAO_GATEWAY_KEY_ALIAS:?}" "${PAOPAO_GATEWAY_KEY_PASSWORD:?}"
printf '%s' "$GATEWAY_ANDROID_KEYSTORE_B64" | base64 -d >"$PAOPAO_GATEWAY_KEYSTORE_PATH"
unset GATEWAY_ANDROID_KEYSTORE_B64
actual=$(keytool -exportcert -keystore "$PAOPAO_GATEWAY_KEYSTORE_PATH" -storepass:env PAOPAO_GATEWAY_KEYSTORE_PASSWORD -alias "$PAOPAO_GATEWAY_KEY_ALIAS" | sha256sum)
[[ ${actual%% *} == "$certificate" ]] || { echo "Gateway signing certificate mismatch" >&2; exit 1; }
"${gradle[@]}" :app:assembleProdDirectRelease
cleanup
unset PAOPAO_GATEWAY_KEYSTORE_PASSWORD PAOPAO_GATEWAY_KEY_PASSWORD PAOPAO_GATEWAY_KEY_ALIAS
apk=$(find app/build/outputs/apk/prodDirect/release -name '*.apk' -type f)
apksigner verify --print-certs "$apk" | grep -F "certificate SHA-256 digest: $certificate"
aapt dump badging "$apk" | grep "^package: name='ph.paopao.gateway' versionCode='[0-9]*'"
mkdir -p /output
cp "$apk" /output/paopao-gateway.apk
cd /output
sha256sum paopao-gateway.apk | tee SHA256SUMS
# Dokploy's readContainerFile returns at most 512 KiB.
split -b 480K -d -a 4 paopao-gateway.apk part-
sleep 3600
