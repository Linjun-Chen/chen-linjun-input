// SPDX-License-Identifier: GPL-3.0-or-later
// The fragment stays in the browser. Do not send it to a server.
export function compare(hash, remote) {
  const p = new URLSearchParams(hash.slice(1))
  if (!p.has('v') && !p.has('update')) return 'first'
  const value = p.get('v') || ''
  if (p.getAll('v').length !== 1 || p.getAll('update').length !== 1 ||
      p.get('update') !== '1' || !/^[1-9][0-9]{0,9}$/.test(value) ||
      Number(value) > 2147483647 || !Number.isSafeInteger(remote) || remote <= 0) return 'unknown'
  return Number(value) === remote ? 'same' : Number(value) < remote ? 'new' : 'ahead'
}

export function setup(compare) {
  const byId = id => document.getElementById(id)
  const root = document.documentElement
  const content = new URLSearchParams(location.hash.slice(1))
  const initial = content.get('lang')
  let en = initial === 'en' || (initial !== 'zh' && root.lang === 'en')
  function render() {
    root.lang = en ? 'en' : 'zh-CN'
    const title = document.querySelector('title')
    title.textContent = en ? title.dataset.en : title.dataset.zh
    byId('lang').href = '?lang=' + (en ? 'zh' : 'en')
    const data = document.body.dataset
    if (data.track === 'help') return
    const result = compare(location.hash, Number(data.version))
    const active = result !== 'first'
    byId('fallback').hidden = true
    byId('install').hidden = active
    byId('start').hidden = active
    byId('comparison').hidden = !active
    byId('update').hidden = result !== 'new'
    if (!active) return
    const msg = {
      unknown: ['没能确认当前版本。请回到输入法，在设置里重新打开检查更新。','Could not confirm your version. Reopen Check for updates in keyboard settings.'],
      same: ['你已经在用最新版本，无需重新安装。','You’re up to date. No reinstall needed.'],
      ahead: ['你的版本比这里更新。请保留当前版本。','You have a newer version. Keep your current installation.'],
      new: ['有新版本。直接覆盖安装，保留已安装的增强包和本机词频。','An update is available. Install over the current app to keep your packs and learned words.'],
    }
    byId('verdict').textContent = msg[result][en ? 1 : 0]
  }
  byId('lang').addEventListener('click', e => {
    if (e.ctrlKey || e.metaKey || e.shiftKey || e.altKey || e.button > 0) return
    e.preventDefault()
    en = !en
    const lang = en ? 'en' : 'zh'
    const hash = new URLSearchParams(location.hash.slice(1))
    if (hash.has('lang')) hash.set('lang', lang)
    const tail = hash.has('lang') ? '#' + hash.toString() : location.hash
    history.replaceState(null, '', location.pathname + '?lang=' + lang + tail)
    render()
  })
  const demo = byId('demo')
  if (demo) {
    const character = byId('character')
    const buttons = [byId('choice-one'), byId('choice-two')]
    let before = ''
    const isOpen = () => !byId('replace').hidden
    const paint = selecting => {
      const value = character.textContent
      byId('try-it').hidden = selecting || !!before
      byId('replace').hidden = !selecting
      byId('revert').hidden = selecting || !before
      byId('change').textContent = before ? before + ' → ' + value : ''
      character.setAttribute('aria-expanded', String(selecting))
      const options = '他她它'.replace(value, '')
      buttons.forEach((button, index) => { button.textContent = options[index] })
    }
    character.addEventListener('click', () => {
      paint(!isOpen())
      byId('feedback').textContent = isOpen() ? (en ? 'Two choices available.' : '有两个字可选。') : ''
    })
    for (const button of buttons) button.addEventListener('click', () => {
      before = character.textContent
      character.textContent = button.textContent
      paint(false)
      byId('feedback').textContent = (en ? 'Changed to ' : '已改成') + character.textContent + '同意了。'
      byId('undo').focus({ preventScroll: true })
    })
    byId('undo').addEventListener('click', () => {
      character.textContent = before
      before = ''
      paint(true)
      byId('feedback').textContent = (en ? 'Restored ' : '已恢复') + character.textContent + '同意了。'
      character.focus({ preventScroll: true })
    })
    demo.addEventListener('keydown', event => {
      if (event.key !== 'Escape' || !isOpen()) return
      event.preventDefault()
      paint(false)
      byId('feedback').textContent = ''
      character.focus({ preventScroll: true })
    })
    demo.hidden = false
    const deepLink = () => {
      if (location.hash !== '#practice') return
      const practice = byId('practice')
      practice.open = true
      practice.scrollIntoView({ block: 'start' })
    }
    window.addEventListener('hashchange', deepLink)
    deepLink()
  }
  const updates = document.querySelector('a[href="#updates"]')
  if (updates) updates.addEventListener('click', e => {
    e.preventDefault()
    byId('updates').open = true
    byId('updates').querySelector('summary').focus()
    byId('updates').scrollIntoView({ block: 'start' })
  })
  window.addEventListener('hashchange', () => {
    render()
  })
  render()
}

// Keep the browser script external for a strict CSP. Build as readable ESM.
export const client = "'use strict'\n;(" + setup.toString() + ")(" + compare.toString() + ")\n"
