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
