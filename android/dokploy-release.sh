#!/bin/bash
set -euo pipefail
umask 077
client=app/src/prod/google-services.json
export PAOPAO_GATEWAY_KEYSTORE_PATH=/run/signing/gateway.keystore
cleanup() { rm -f "$client" "$PAOPAO_GATEWAY_KEYSTORE_PATH" /run/signing/transport.*; }
trap cleanup EXIT
printf '%s' "$GATEWAY_FIREBASE_ANDROID_CONFIG_B64" | base64 -d >"$client"
unset GATEWAY_FIREBASE_ANDROID_CONFIG_B64
node -e '
const p = require("./app/src/prod/google-services.json");
if (p.project_info.project_id !== "paopao-gateway" ||
    !p.client.some(c => c.client_info.android_client_info.package_name === "ph.paopao.gateway")) {
  throw Error("Wrong Firebase project or Android client");
}'
certificate=ce93d47f799dfe4bcf341d4ccc17e1f3823bd3c9bd627e643a4bdc5e4e38b9aa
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
# The password travels separately from the encrypted PKCS#12 store.
# Provision only an empty signing volume. Rebuilds reuse the verified password.
secret=/var/lib/gateway-signing/password
chmod 700 /var/lib/gateway-signing
if [[ ! -s "$secret" ]]; then
    openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out /run/signing/transport.key 2>/dev/null
    openssl pkey -in /run/signing/transport.key -pubout -out /run/signing/transport.pub
    echo 'Waiting for encrypted signing password in /run/signing/transport.b64'
    timeout 1200 bash -c 'until [[ -s /run/signing/transport.b64 ]]; do sleep 3; done'
    base64 -d /run/signing/transport.b64 | openssl pkeyutl -decrypt -inkey /run/signing/transport.key \
        -pkeyopt rsa_padding_mode:oaep -pkeyopt rsa_oaep_md:sha256 -out /run/signing/transport.pass
    password_file=/run/signing/transport.pass
else
    password_file=$secret
fi
export PAOPAO_GATEWAY_KEY_ALIAS=gateway
PAOPAO_GATEWAY_KEYSTORE_PASSWORD=$(cat "$password_file")
export PAOPAO_GATEWAY_KEYSTORE_PASSWORD
export PAOPAO_GATEWAY_KEY_PASSWORD="$PAOPAO_GATEWAY_KEYSTORE_PASSWORD"
: "${GATEWAY_ANDROID_KEYSTORE_B64:?Missing Gateway keystore}" "${PAOPAO_GATEWAY_KEYSTORE_PASSWORD:?}"
printf '%s' "$GATEWAY_ANDROID_KEYSTORE_B64" | base64 -d >"$PAOPAO_GATEWAY_KEYSTORE_PATH"
unset GATEWAY_ANDROID_KEYSTORE_B64
actual=$(keytool -exportcert -keystore "$PAOPAO_GATEWAY_KEYSTORE_PATH" -storepass:env PAOPAO_GATEWAY_KEYSTORE_PASSWORD -alias "$PAOPAO_GATEWAY_KEY_ALIAS" | sha256sum)
[[ ${actual%% *} == "$certificate" ]] || { echo "Gateway signing certificate mismatch" >&2; exit 1; }
if [[ "$password_file" != "$secret" ]]; then
    install -m 600 "$password_file" "$secret"
    rm -f /run/signing/transport.*
fi
"${gradle[@]}" :app:assembleProdDirectRelease
cleanup
unset PAOPAO_GATEWAY_KEYSTORE_PASSWORD PAOPAO_GATEWAY_KEY_PASSWORD PAOPAO_GATEWAY_KEY_ALIAS
apk=$(find app/build/outputs/apk/prodDirect/release -name '*.apk' -type f)
apksigner verify --print-certs "$apk" | grep -F "certificate SHA-256 digest: $certificate"
aapt dump badging "$apk" | grep "^package: name='ph.paopao.gateway' versionCode='29' versionName='1.4.0'"
mkdir -p /output
cp "$apk" /output/paopao-gateway.apk
cd /output
sha256sum paopao-gateway.apk | tee SHA256SUMS
# Dokploy's readContainerFile returns at most 512 KiB.
split -b 480K -d -a 4 paopao-gateway.apk part-
sleep 3600
