import { readFileSync } from 'node:fs'
import { createServer } from 'node:http'

const escape = (value) => value.replace(/[&<>"']/g, (character) => ({
  '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
})[character])

function url(name, fallback = '') {
  try {
    const parsed = new URL(process.env[name] || fallback)
    return parsed.protocol === 'https:' && !parsed.username && !parsed.password ? parsed : null
  } catch {
    return null
  }
}

const connect = url('PAOPAO_CONNECT_URL', 'https://paopao.ph')
const source = url('PAOPAO_GATEWAY_SOURCE_URL', 'https://github.com/icsjamesd/paopao-gateway')
const apk = url('PAOPAO_GATEWAY_APK_URL')
if (!connect || !source) throw new Error('Set valid HTTPS Connect and source URLs.')

const settings = new URL('/staff/settings?section=gateway', connect)
const css = readFileSync(new URL('./gateway.css', import.meta.url))
const mark = readFileSync(new URL('./paopao-connect-mark.webp', import.meta.url))
const version = apk?.pathname.match(/^\/downloads\/paopao-gateway-(\d+\.\d+\.\d+)\.apk$/)?.[1]
const download = apk
  ? `<a class="download" href="${escape(apk.href)}">Download APK${version ? ' v' + version : ''}</a>`
  : '<p>Request the APK from your PaoPao administrator.</p>'

const page = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>PaoPao Gateway</title>
  <link rel="icon" href="/paopao-connect-mark.webp">
  <link rel="stylesheet" href="/gateway.css">
</head>
<body>
  <main>
    <header>
      <img src="/paopao-connect-mark.webp" alt="" width="36" height="36">
      <h1>PaoPao Gateway</h1>
    </header>
    <section aria-labelledby="setup">
      <h2 id="setup">Phone setup</h2>
      <ol>
        <li>
          <div class="install">
            <h3>Install Android app</h3>
            ${download}
            ${version === '1.4.0' ? '<p>Using 1.3.0 or earlier? Uninstall Gateway, then install 1.4.0 and pair again. Uninstalling clears local app data.</p>' : ''}
          </div>
        </li>
        <li>
          <div>
            <h3>Pair phone</h3>
            <p>In Branch Studio → Notifications, scan the phone’s QR or enter its 8-character code.</p>
          </div>
        </li>
        <li>
          <div>
            <h3>Test SMS</h3>
            <p>Allow SMS access, select your SIM, then send a test to your own number.</p>
          </div>
        </li>
      </ol>
      <a class="primary" href="${escape(settings.href)}">Open Branch Studio</a>
    </section>
    <footer>
      <span>Powered by PaoPao</span>
      <span>Based on TextBee · <a href="${escape(source.href)}">Source and license (AGPL-3.0)</a></span>
    </footer>
  </main>
</body>
</html>`

createServer((req, res) => {
  res.setHeader('Content-Security-Policy', "default-src 'none'; style-src 'self'; img-src 'self'; base-uri 'none'; frame-ancestors 'none'")
  res.setHeader('X-Content-Type-Options', 'nosniff')
  res.setHeader('Referrer-Policy', 'no-referrer')
  res.setHeader('Cache-Control', 'no-store')
  const path = req.url?.split('?')[0]
  if (req.method !== 'GET' && req.method !== 'HEAD') return res.writeHead(405).end()
  let body = ''
  if (path === '/source') return res.writeHead(302, { Location: source.href }).end()
  if (path === '/health') {
    res.setHeader('Content-Type', 'application/json')
    body = '{"status":"ok"}'
  } else if (path === '/paopao-connect-mark.webp') {
    res.setHeader('Content-Type', 'image/webp')
    body = mark
  } else if (path === '/gateway.css') {
    res.setHeader('Content-Type', 'text/css; charset=utf-8')
    body = css
  } else if (path === '/' || path === '/link-device') {
    res.setHeader('Content-Type', 'text/html; charset=utf-8')
    body = page
  } else {
    return res.writeHead(404).end()
  }
  res.end(req.method === 'HEAD' ? undefined : body)
}).listen(3000, '0.0.0.0')
