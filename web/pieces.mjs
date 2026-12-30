// SPDX-License-Identifier: GPL-3.0-or-later
export const esc = s => String(s).replaceAll('&', '&amp;').replaceAll('<', '&lt;')
  .replaceAll('>', '&gt;').replaceAll('"', '&quot;').replaceAll("'", '&#39;')
export const mb = bytes => Math.ceil(bytes / 1_000_000) + ' MB'
export const both = (zh, en) => '<span lang="zh-CN">' + esc(zh) + '</span><span lang="en">' + esc(en) + '</span>'
export const a = (href, label, cls = '') => '<a class="' + cls + '" href="' + esc(href) + '">' + label + '</a>'
export const external = (href, label) => a(href, label + icon('out'), 'text')
const paths = {
  arrow: 'M5 12H19 M13 6L19 12L13 18',
  out: 'M6 18L18 6M7 6H18V17',
  get: 'M12 3V15 M7 10L12 15L17 10 M4 15V19Q4 21 6 21H18Q20 21 20 19V15',
  ok: 'M4.5 12.5L9.5 17.5L19.5 6.5',
  shield: 'M12 2L20 5V11C20 16 17 20 12 22C7 20 4 16 4 11V5Z M9 12L11 14L15.5 9.5',
  voice: 'M3 10V14 M7.5 5V19 M12 9V15 M16.5 3V21 M21 10V14',
  more: 'M6 9L12 15L18 9',
  globe: 'M21 12A9 9 0 1 1 3 12A9 9 0 0 1 21 12 M3 12H21 M12 3C6.5 7 6.5 17 12 21C17.5 17 17.5 7 12 3',
  back: 'M8 5H21V19H8L2 12Z M11 9L17 15 M17 9L11 15',
  up: 'M12 19V5 M5 12L12 5L19 12',
  enter: 'M20 6V14H4 M9 9L4 14L9 19',
  mic: 'M9 5A3 3 0 0 1 15 5V12A3 3 0 0 1 9 12Z M5.5 11A6.5 6.5 0 0 0 18.5 11 M12 18V22'
}
export function icon(key) {
  return '<svg aria-hidden="true" viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.9"><path d="' +
    paths[key] + '"/></svg>'
}
export function keyboard() {
  const letters = row => Array.from(row).map(x => '<i>' + x + '</i>').join('')
  return '<div class="scene" aria-hidden="true"><div class="sample">' +
    '<div class="note">你好，<b>shijie</b><u></u></div><div class="piano">' +
    '<div class="suggest"><strong>世界</strong><span>时节</span><span>视界</span><span>师姐</span>' +
    icon('more') + '</div>' +
    '<div class="row">' + letters('qwertyuiop') + '</div><div class="row">' + letters('asdfghjkl') +
    '</div><div class="row"><i class="fn">' + icon('up') + '</i>' + letters('zxcvbnm') +
    '<i class="fn">' + icon('back') + '</i></div><div class="row space"><i class="fn">123</i>' +
    '<i class="fn">中/英</i><i>，</i><i class="wide">' + icon('mic') + '中文</i><i>。</i><i>、</i>' +
    '<i class="enter">' + icon('enter') + '</i></div></div></div></div>'
}
export function panel(zh, en, body, id, isOpen = false) {
  return '<details id="' + id + '"' + (isOpen ? ' open' : '') + '><summary>' + both(zh, en) + icon('more') +
    '</summary><div class="inside">' + body + '</div></details>'
}
export function how(i, zh, en, desc) {
  return '<li><em>' + i + '</em><div><h3>' + both(zh, en) + '</h3><p>' + desc + '</p></div></li>'
}
export const packNames = {
  speech: ['离线语音', 'Offline dictation'],
  'mixed-speech': ['中英混说增强', 'Chinese and English speech'],
  grammar: ['万象长句排序', 'Wanxiang sentence ranking'],
  'english-next': ['英文上下文联想', 'English next words'],
  'mandarin-review': ['普通话语境核对', 'Mandarin context review'],
  'precision-english': ['英语精准听写', 'Precision English dictation'],
  'number-review': ['公式数字复核', 'Formula number review'],
  translate: ['离线翻译', 'Offline translation'],
}
