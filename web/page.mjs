// SPDX-License-Identifier: GPL-3.0-or-later
import { a, both as t, esc, external, how, icon, keyboard, mb, packNames, panel } from './pieces.mjs'
export { css } from './theme.mjs'

const title = (en, test, help) => en
  ? 'Chen Linjun Input' + (test ? ' · Test' : help ? ' · Help' : ' · Android')
  : '陈林君输入法' + (test ? ' · 测试版' : help ? ' · 下载帮助' : ' · 安卓版')

function shell({ track, english, repo }, body, code) {
  const test = track === 'test', help = track === 'help'
  const zh = title(false, test, help), en = title(true, test, help)
  return `<!doctype html>
<html lang="${english ? 'en' : 'zh-CN'}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="color-scheme" content="light dark">
<meta name="description" content="陈林君输入法安卓版。中英混输、离线听写、长句输入。Chinese and English typing with offline dictation for Android.">
<title data-en="${en}" data-zh="${zh}">${english ? en : zh}</title>
<link rel="icon" type="image/svg+xml" href="/input/mark.svg">
<link rel="stylesheet" href="/input/main.css">
<script defer src="/input/app.js"></script>
</head>
<body data-version="${code}" data-track="${track}">
<div class="wrap">
<header>
  ${a('/', '<b>LC</b><span>Linjun Chen</span>', 'home')}
  <nav>${external(repo, 'GitHub')}
    <a id="lang" class="lang" href="?lang=${english ? 'zh' : 'en'}">${icon('globe')}${t('English','中文')}</a>
  </nav>
</header>
<main>${body}</main>
<footer><span>${t('陈林君输入法','Chen Linjun Input')}</span>${external(repo + '/blob/main/LICENSE','GPL-3.0')}${external(repo, t('源代码','Source code'))}</footer>
</div>
</body></html>`
}

function helpPage(p) {
  return shell(p, `<section class="help">
    <img width="68" height="68" src="/input/mark.svg" alt="">
    <h1>${t('确认你的版本','Find your edition')}</h1>
    <p>${t('先在手机设置的应用列表中查看输入法名称。带「测试版」字样的应用只能用测试包更新。','Check the app name in Android settings. If it says “Test”, only use test updates.')}</p>
    <div class="links">${a('/input/', t('日用版','Daily edition') + icon('arrow'), 'button')}${a('/input/test/', t('测试版','Test edition') + icon('arrow'), 'text')}</div>
    <p>${t('如果你的应用来自其他开发者，请先向原开发者确认。请保留原应用和学习记录。','If you use another build, check with its developer first. Keep the app and your learned words.')}</p>
  </section>`, 0)
}

const download = (url, text, size, id) =>
  `<a class="button" id="${id}" href="${esc(url)}">${icon('get')}<span>${text}</span><small>${mb(size)}</small></a>`

function hero(p, current, test) {
  const { meta, release } = p
  const first = test ? current : meta.starter
  return `<section class="hero">
    <div class="intro">
      <div class="byline"><img width="62" height="62" src="/input/mark.svg" alt="">
        <div><strong>${test ? t('测试版','Test edition') : t('安卓日用版','Daily for Android')}</strong>
        <small>${esc(current.versionName)} · ARM64</small></div>
      </div>
      <h1>${t('陈林君输入法','Chen Linjun Input')}</h1>
      <div id="fallback">
        <p class="lede">${t('若未显示下载按钮，请从 GitHub 选择适用的安装包。','If the download button does not appear, choose an installer on GitHub.')}</p>
        <div class="links">${external(p.repo + '/blob/main/downloads/' + p.track + '.md', '中文')}
          ${external(p.repo + '/blob/main/downloads/' + p.track + '.en.md', 'English')}</div>
        <noscript><div class="links">${a(release + first.file, test ? t('测试版', 'Test APK') : t('首次安装', 'First install'), 'button')}
          ${test ? '' : a(release + current.file, t('更新日用版', 'Update daily edition'), 'text')}</div></noscript>
      </div>
      <div id="install" hidden>
        <p class="lede">${test ?
          t('独立试用新功能，学习记录与日用版分开。语音和长句增强可在下方单独下载。','Try features with a separate learning history. Download voice and sentence packs below.') :
          t('中英混输、离线听写和长句联想。第一次安装，下载一个整包就够了。','Chinese and English typing, offline dictation and sentence suggestions. Get all three in one install.')}</p>
        ${download(release + first.file, test ? t('下载测试版','Download test APK') : t('下载完整安装包','Get full APK'), first.size, 'primary')}
        ${test ? '' : `<div class="smaller">${a(release + current.file, t('已经安装？只下更新包','Already installed? Get the update') + ' · ' + mb(current.size) + icon('arrow'), 'text')}</div>`}
      </div>
      <div id="comparison" role="status" hidden>
        <p class="lede" id="verdict"></p>
        ${download(release + current.file, test ? t('更新测试版','Update test APK') : t('下载更新包','Get update'), current.size, 'update')}
        <div class="smaller">${a('#updates', t('如何自动检查更新','How to check automatically') + icon('more'), 'text')}</div>
      </div>
      <p class="platform">${icon('shield')} Android 8.0+ · ${t('无需注册','No sign-in')}</p>
    </div>
    ${keyboard()}
  </section>`
}
function installGuide(test) {
  return `<section class="start" id="start">
    <h2>${t('开始使用','Get started')}</h2>
    <ol>
      ${how(1, '安装并打开', 'Install and open', test ?
        t('打开下载好的 APK。看到「测试版」后确认安装。', 'Open the APK. Check for the Test label and confirm installation.') :
        t('打开下载的 APK，按系统提示安装。首次打开请等离线包准备好。','Open the APK and confirm installation. Allow time for offline setup on first launch.'))}
      ${how(2, '启用并选中键盘', 'Select your keyboard', test ?
        t('按引导启用键盘，再在系统列表选择「陈林君输入法 · 测试版」。','Follow setup, then select Chen Linjun Input (Test) in the keyboard picker.') :
        t('跟着引导启用键盘，再在系统列表里选「陈林君输入法」。','Follow setup, then select Chen Linjun Input in the keyboard picker.'))}
      ${how(3, '试试第一句话', 'Type a greeting', test ?
        t('在试打框输入 nihao，点「你好」。想试语音时再安装离线语音包。','Type nihao and tap 你好. Install the offline dictation pack when you need it.') :
        t('输入 nihao 选「你好」。长按空格说短句，点麦克风听写长段。','Type nihao and tap 你好. Hold Space for a phrase or tap the mic for longer dictation.'))}
    </ol>
  </section>`
}

// A fixed example. Never request a recording, typed text or clipboard contents.
function practicePanel() {
  const copy = t('在手机上打开「键盘 → 试打 → 选练习 → 听写改字」，点「打开例稿」。在预览里点「编辑」后，就能点字替换。', 'In the app, open Keyboard → Try → Exercises → Edit a draft. Choose Open sample, then Edit in the preview. Tap a character to change it.')
  return panel('听写的「他」怎么换成「她」？','How do I change 他 to 她?',
    `<p>${copy}</p>
     <div class="demo" id="demo" hidden>
       <p>${t('在这里试试 · 不用开麦','Practice here · No mic needed')}</p>
       <div class="sentence" lang="zh-Hans">
         <button type="button" id="character" aria-controls="replace" aria-expanded="false">他</button>同意了。
       </div>
       <div id="choices">
         <span id="try-it">${t('点蓝色的字','Tap the blue character')}</span>
         <div id="replace" hidden>
           <span>${t('换成','Change to')}</span>
           <button type="button" id="choice-one" lang="zh-Hans">她</button>
           <button type="button" id="choice-two" lang="zh-Hans">它</button>
         </div>
         <div id="revert" hidden>
           <span id="change"></span>
           <button type="button" id="undo">${t('撤销','Undo')}</button>
         </div>
       </div>
       <span class="sr" role="status" id="feedback"></span>
     </div>
     <p>${t('真正听写时，先核对草稿，再点「插入」。由你决定何时发送。','When dictating, review the draft, make your changes and tap Insert. You decide when to send.')}</p>`, 'practice')
}

function extras(p, test, current) {
  const { meta, packs, repo, profiles, track, release } = p
  const packURL = repo + '/releases/download/' + meta.packTag + '/'
  const url = test ? '/input/test/' : '/input/'
  const app = 'obtainium://app/' + encodeURIComponent(JSON.stringify(profiles[track]))
  const group = Object.entries(packNames).map(([key, labels]) => {
    const included = !test && meta.included.includes(key)
    return `<li>
      <div id="pack-${key}">${t(...labels)}${included ? '<small>' + icon('ok') + t('整包已含', 'In full APK') + '</small>' : ''}</div>
      <a class="text" id="file-${key}" aria-labelledby="pack-${key} file-${key}" href="${esc(packURL + packs[key].file)}">${mb(packs[key].size)}${icon('get')}</a>
    </li>`
  }).join('')
  return `<section class="faq">
    <div><h2>${t('更新与帮助','Updates & help')}</h2><p>${t('换新版本前，保留手机上已有的输入法。','Keep your installed keyboard when updating.')}</p></div>
    <div>
      ${panel('怎样自动检查更新？','Can I check for updates automatically?',
        `<p>${t('先安装上面的键盘。想自动检查新版，可以另装开源工具 Obtainium，添加当前版本后打开后台检查。安卓可能要求你确认安装。','Install the keyboard first. For background checks, install Obtainium, add this edition and enable background checks. Android may still ask you to confirm installation.')}</p>
          <div class="links">${external('https://obtainium.imranr.dev/', t('获取 Obtainium','Get Obtainium'))}
          ${a(app, t('添加到 Obtainium','Add to Obtainium') + icon('out'), 'text')}</div>
          <p>${t('打不开？下载下面的配置文件，在 Obtainium 的「导入 / 导出」里导入。请核对包名。','If the link fails, download this profile and use Import/Export in Obtainium. Check the package ID.')} <code>${esc(current.package)}</code></p>
          ${a(url + 'obtainium.json',t('下载更新配置','Download profile') + icon('get'), 'text')}
          <p>${t('手动更新时直接覆盖安装同一版本分支。请保留原应用，已安装的增强包和本机词频会继续使用。','For manual updates, install over the same edition. Keep the existing app to retain packs and learned words.')}</p>`,'updates')}
      ${practicePanel()}
      ${panel('我还需要哪些增强包？','Which extra packs do I need?',
        `<p>${t('只下常用的。保留 ZIP 原样，在输入法的增强包页面选择文件，可一次导入多个。','Choose the features you use. Keep the ZIP files intact and select one or more on the keyboard’s packs screen.')}</p>
        <ul class="packs">${group}</ul>`,'packs', test)}
      ${panel('装不上，或键盘没出现？','Trouble installing or finding the keyboard?',
        `<p>${t('确认手机是 64 位 ARM 架构、系统至少为安卓 8，且有足够空间。若安卓提示限制来源，只对当前用于安装的浏览器或文件管理器临时放行，完成后关闭。','Use a 64-bit ARM phone with Android 8 or later and enough free space. If prompted, allow installation for this browser or file manager temporarily, then turn it off.')}</p>
          <p>${t('签名冲突时请保留原应用，先核对下载版本。键盘已启用但没出现时，在输入框点系统的键盘切换按钮，重新选择。','If signatures conflict, keep your installed app and check your edition. If the keyboard is enabled but missing, use the keyboard switcher in a text field.')}</p>
          <p>${t('网络不稳定时，可在电脑上分段下载并校验，再用 USB 传到手机。','On a slow connection, resume and verify the download on a computer, then copy it to your phone over USB.')}</p>
          <div class="links">
             <span lang="zh-CN">${external(repo + '/blob/main/downloads/resume.md','断点续传指南')}</span>
             <span lang="en">${external(repo + '/blob/main/downloads/resume.en.md','Resume a download')}</span>
          </div>
          <div class="links">${a('/input/help/',t('核对日用版和测试版','Check edition') + icon('arrow'),'text')}${external(repo + '/releases/tag/' + meta.tag,t('查看版本说明','Release notes'))}</div>`,'help')}
      ${panel('隐私与文件校验','Privacy and verification',
        `<p>${t('这个网页不读取输入内容和个人词频。下载由 GitHub 提供。键盘本地处理输入，使用语音才需要麦克风权限。','This page cannot read your text or learned words. GitHub hosts the downloads. The keyboard processes input locally and only needs microphone access for speech.')}</p>
         ${[...(test ? [] : [meta.starter]), current].map(x => '<p>' + esc(x.file) + '<code class="hash">SHA-256 · ' + esc(x.sha256) + '</code></p>').join('')}
         ${external(release + 'SHA256SUMS.txt',t('所有文件校验值','All checksums'))}`,'privacy')}
    </div>
  </section>`
}

export function page(p) {
  if (p.track === 'help') return helpPage(p)
  const test = p.track === 'test'
  const current = p.meta[p.track]
  return shell(p, hero(p, current, test) + installGuide(test) + extras(p, test, current), current.versionCode)
}
