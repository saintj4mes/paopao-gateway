# PaoPao Gateway

PaoPao Gateway is based on TextBee revision `5f339bed9379f9c896505860bacd8cb7f4d30214`. The source for this gateway and Android app is available under the terms in [LICENSE](LICENSE). Upstream copyright and project history remain in this repository.

- Build the NestJS API with `docker build -f api/Dockerfile api`.
- Build the gateway companion dashboard with `docker build -f web/Dockerfile.paopao web`. Configure its PaoPao Connect, source and signed APK HTTPS URLs at runtime.
- Use the PaoPao Connect operations runbook for Dokploy, MongoDB, Redis, Firebase and pilot setup.
- Build and sign the Android APK using [the Android build instructions](android/BUILD_VARIANTS_SETUP.md). The signing key and Firebase service account must never be included in this source repository.

The managed gateway accepts backend traffic from PaoPao Connect. Owners approve a phone through the SMS Gateway settings in Branch Studio. SMS delivery through that device depends on its network, selected SIM and carrier service.

## Gateway Android development builds

Push source to GitHub. Dokploy runs the build under PaoPao App Builds in
a separate Gateway Android service using `./compose.android.yaml`. The build
runs the dev-direct unit tests, assembles a debug APK and checks its signature
and package ID. Download `/output/paopao-gateway-dev.apk` and `/output/SHA256SUMS`
through Dokploy during the one-hour retrieval window. Redeploy to reopen it.

This build uses `ph.paopao.gateway.dev`, the sample Firebase client and an
isolated debug key. The Dokploy build points to gateway.invalid for offline UI testing. Do not distribute it as an update,
use it for store SMS, or supply the PaoPOS signing identity. Production requires
the original Gateway signing key and the production Firebase Android client.

## Gateway Android production

The separate Dokploy Compose service uses `./compose.android-production.yaml`
with automatic deployment off. Set `GATEWAY_FIREBASE_ANDROID_CONFIG_B64` to
the base64-encoded Android client JSON for `ph.paopao.gateway`. The default
check mode compiles the production variant and runs unit tests and release lint.

Version 1.4.0 (29) starts a new signing identity. Uninstall 1.3.0 and pair
the phone again. Keep an independent secure backup of the Gateway PKCS#12
store and password. The builder pins the new certificate before and after signing.

Set `GATEWAY_ANDROID_KEYSTORE_B64` to the encrypted store (alias `gateway`),
set `GATEWAY_CHECK_ONLY=false` and deploy the reviewed revision manually.
For a new signing volume, retrieve the container's `/run/signing/transport.pub`
through the authenticated Dokploy file browser. Encrypt the password with
`openssl pkeyutl -encrypt -pubin -inkey transport.pub -pkeyopt rsa_padding_mode:oaep -pkeyopt rsa_oaep_md:sha256 -in gateway.pass | base64 -w0 > transport.b64`.
Upload only the resulting ciphertext to `/run/signing/transport.b64` within
20 minutes. The private signing volume retains the verified password. Protect
access to this volume, the service environment, and changes to the source.

Check container logs for Gradle success and the final checksum. Compose startup
alone does not confirm success. Retrieve `/output/paopao-gateway.apk` within
one hour and compare with `/output/SHA256SUMS`. The builder does not publish.
