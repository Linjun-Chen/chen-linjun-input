// SPDX-License-Identifier: GPL-3.0-or-later
// Public download page. This service has no account, file store or API credentials.
import { meta, profiles, mark, packs, client } from './release.mjs'
import { page, css } from './page.mjs'

const host = 'chenlinjun.com'
const base = 'https://' + host
const channels = { '/input/': 'daily', '/input/test/': 'test', '/input/help/': 'help' }
const rules = {
  'X-Content-Type-Options': 'nosniff',
  'X-Frame-Options': 'DENY',
  'Referrer-Policy': 'no-referrer',
  'Content-Security-Policy': "default-src 'none'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'; img-src 'self'; script-src 'self'; style-src 'self'; connect-src 'none'; object-src 'none'; upgrade-insecure-requests",
  'Permissions-Policy': 'microphone=(), camera=(), geolocation=(), payment=(), usb=()',
  'Cross-Origin-Opener-Policy': 'same-origin',
  'Cache-Control': 'no-store, no-transform',
}
const repo = 'https://github.com/Linjun-Chen/chen-linjun-input'
const release = repo + '/releases/download/' + meta.tag + '/'
const never = { 'X-Robots-Tag': 'noindex, nofollow' }

function respond(req) {
  const url = new URL(req.url)
  const path = url.pathname
  const send = (body, type, status = 200, extra = {}) =>
    new Response(req.method === 'HEAD' ? null : body, {
      status,
      headers: { ...rules, 'Content-Type': type + '; charset=utf-8', ...extra },
    })
  const fail = () => send('Not found', 'text/plain', 404, never)
  const go = (location, status = 302) => send('', 'text/plain', status, { ...never, Location: location })
  if (![host, 'www.' + host].includes(url.host) || !['https:', 'http:'].includes(url.protocol) ||
      !(path === '/input' || path.startsWith('/input/'))) return fail()
  if (!['GET', 'HEAD'].includes(req.method)) {
    return send('Read only', 'text/plain', 405, { ...never, Allow: 'GET, HEAD' })
  }
  const lang = url.searchParams.get('lang')
  const suffix = lang === 'en' ? '?lang=en' : lang === 'zh' ? '?lang=zh' : ''
  if (['/input', '/input/test', '/input/help'].includes(path)) return go(base + path + '/' + suffix, 308)
  if (url.origin !== base) return go(base + path + suffix, 308)
  if (Object.hasOwn(channels, path)) {
    const track = channels[path]
    const english = lang === 'en' || (lang !== 'zh' && /^en\b/i.test(req.headers.get('Accept-Language') || ''))
    return send(
      page({ track, english, meta, profiles, packs, repo, release }),
      'text/html', 200, { ...(track === 'daily' ? {} : never), Vary: 'Accept-Language' }
    )
  }
  if (path === '/input/mark.svg') return send(mark, 'image/svg+xml')
  if (path === '/input/main.css') return send(css, 'text/css')
  if (path === '/input/app.js') return send(client, 'text/javascript')
  const direct = /^\/input\/(test\/)?(version\.json|download\.apk|obtainium\.json)$/.exec(path)
  if (direct) {
    const key = direct[1] ? 'test' : 'daily'
    if (direct[2] === 'download.apk') return go(release + meta[key].file)
    if (direct[2] === 'obtainium.json') return send(JSON.stringify([profiles[key]]), 'application/json', 200,
      { ...never, 'Content-Disposition': 'attachment; filename="obtainium-' + key + '.json"' })
    return send(JSON.stringify(meta[key]), 'application/json', 200, never)
  }
  if (path === '/input/starter.apk') return go(release + meta.starter.file)
  return fail()
}
export default { fetch: respond }

