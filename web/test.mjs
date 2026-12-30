// SPDX-License-Identifier: GPL-3.0-or-later
// Offline checks for the source Worker or a locally built copy. No network or browser needed.
import { strict as assert } from 'node:assert'
import test from 'node:test'
import { pathToFileURL } from 'node:url'
import { readFile } from 'node:fs/promises'
import { compare, client } from './interaction.mjs'

const subject = process.argv[2] ? pathToFileURL(process.argv[2]) : new URL('./worker.mjs', import.meta.url)
const { default: worker } = await import(subject)
const catalog = async name => JSON.parse(await readFile(new URL('../downloads/' + name, import.meta.url), 'utf8'))
const index = await catalog('catalog-v1.json')
const app = 'https://chenlinjun.com/input/'
const releases = 'https://github.com/Linjun-Chen/chen-linjun-input/releases/download/'
const release = releases + index.tag + '/'
const bundles = await catalog('packs-v1.json')
const get = (path, method = 'GET', lang = 'zh-CN') => worker.fetch(new Request(new URL(path, app), {
  method, headers: { 'Accept-Language': lang }
}))
for (const [path, track] of [['', 'daily'], ['test/', 'test']]) {
  const current = index.channels[track]
  const other = index.channels[track === 'daily' ? 'test' : 'daily']
  test(track + ' assets and offline packs', async () => {
    const html = await (await get(path)).text()
    assert(html.includes('data-track="' + track + '"'))
    assert(!html.includes(other.file))
    assert.equal(html.includes(index.starter.file), track === 'daily')
    assert(html.includes(release + current.file))
    assert(html.includes('id="install" hidden'))
    assert(html.includes('<details id="practice"'))
    assert(html.includes('class="demo" id="demo" hidden'))
    for (const key of ['character','choice-one','choice-two','undo']) {
      assert(html.includes('<button type="button" id="' + key + '"'))
    }
    assert(!/<(?:video|audio|form|iframe|textarea|input)\b/i.test(html))
    assert(html.includes('/downloads/resume.md') && html.includes('/downloads/resume.en.md'))
    assert.equal(new Set([...html.matchAll(/\sid="([^"]+)"/g)].map(m => m[1])).size, [...html.matchAll(/\sid="/g)].length)
    for (const pack of Object.values(bundles.assets)) {
      assert.equal(html.split(releases + bundles.tag + '/' + pack.file).length, 2)
    }
    const link = await get(path + 'download.apk')
    assert.equal(link.status, 302)
    assert.equal(link.headers.get('Location'), release + current.file)
    const version = await (await get(path + 'version.json')).json()
    assert.deepEqual(version, await catalog(track === 'daily' ? 'version.json' : 'test-version.json'))
    for (const k of ['package', 'versionCode', 'size', 'sha256', 'file', 'signer']) assert.equal(version[k], current[k])
  })
  test(track + ' update profile matches exactly one installer', async () => {
    const html = await (await get(path)).text()
    const profile = await catalog('obtainium-' + track + '.json')
    assert.deepEqual(await (await get(path + 'obtainium.json')).json(), profile)
    const link = html.match(/href="obtainium:\/\/app\/([^"]+)"/)
    assert(link)
    assert.deepEqual(JSON.parse(decodeURIComponent(link[1])), profile[0])
    const config = JSON.parse(profile[0].additionalSettings)
    const filter = new RegExp(config.apkFilterRegEx)
    assert.deepEqual([index.starter, ...Object.values(index.channels)].filter(x => filter.test(x.file)), [current])
    assert.equal(profile[0].id, current.package)
    assert.equal(profile[0].allowIdChange, false)
    assert.equal(new RegExp(config.versionExtractionRegEx).exec(index.tag)?.[0], (await (await get(path + 'version.json')).json()).versionName)
  })
}
test('local version check handles invalid, old, same and newer clients', () => {
  const v = index.channels.daily.versionCode
  for (const text of ['', '#help', '#lang=en', '#updates']) assert.equal(compare(text, v), 'first')
  for (const text of ['#v=7', '#v=0&update=1', '#v=34&v=48&update=1', '#v=43&update=1&update=1',
    '#update=1', '#v=&update=1', '#v=2e3&update=1', '#v=2147483648&update=1', '#v=001&update=1',
    '#v=1&update=0', '#v=%3Ca%3E&update=1', '#update=1&v=-1']) assert.equal(compare(text, v), 'unknown')
  for (const [delta, verdict] of [[-1, 'new'], [0, 'same'], [1, 'ahead']]) {
    assert.equal(compare('#v=' + (v + delta) + '&lang=en&update=1', v), verdict)
  }
})
test('browser script is self-contained and is identical after bundling', async () => {
  const js = await (await get('app.js')).text()
  assert.equal(js, client)
  assert.doesNotMatch(js, /\b(?:__name|eval|fetch|localStorage|sessionStorage|sendBeacon|XMLHttpRequest)\b/)
  assert.match(await (await get('main.css')).text(), /prefers-color-scheme:\s*dark/)
})
test('manual editions, canonical redirects and bilingual pages', async () => {
  assert.equal((await get('starter.apk')).headers.get('Location'), release + index.starter.file)
  for (const path of ['', 'test/', 'help/']) {
    assert.match(await (await get(path, 'GET', 'en-US')).text(), /<html lang="en">/)
    assert.match(await (await get(path + '?lang=en')).text(), /<html lang="en">/)
    assert.match(await (await get(path + '?lang=zh', 'GET', 'en-GB')).text(), /<html lang="zh-CN">/)
    const res = await get('/input' + (path ? '/' + path.slice(0, -1) : '') + '?lang=en&extra=123')
    assert.equal(res.status, 308)
    assert.equal(res.headers.get('Location'), app + path + '?lang=en')
  }
  const alias = await get('https://www.chenlinjun.com/input/?lang=zh&target=ignored')
  assert.equal(alias.headers.get('Location'), app + '?lang=zh')
  assert.equal((await get('http://chenlinjun.com/input/')).headers.get('Location'), app)
})
test('read-only route scope, no tracking, no external execution', async () => {
  for (const value of ['/', '/input.xyz', '/input/..', '/input/other', '/input/%2Ftest/', 'https://invalid.invalid/input/', '/input/__proto__', 'test/starter.apk']) {
    assert.equal((await get(value)).status, 404)
  }
  for (const m of ['POST', 'DELETE', 'OPTIONS', 'PUT']) assert.equal((await get('', m)).status, 405)
  for (const p of ['', 'test/', 'help/', 'mark.svg', 'main.css', 'app.js', 'version.json', 'test/version.json',
    'download.apk', 'test/download.apk', 'starter.apk', 'obtainium.json', 'test/obtainium.json']) {
    const r = await get(p)
    const head = await get(p, 'HEAD')
    assert.equal(head.status, r.status)
    assert.equal(head.body, null)
    assert.match(r.headers.get('Content-Security-Policy'), /connect-src 'none'/)
    assert.match(r.headers.get('Cache-Control'), /no-store/)
    assert.equal(r.headers.get('Referrer-Policy'), 'no-referrer')
    assert(!r.headers.has('Set-Cookie'))
  }
})
