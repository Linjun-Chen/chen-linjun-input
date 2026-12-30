// SPDX-License-Identifier: GPL-3.0-or-later
export const css = `
:root {
  color-scheme: light dark;
  --page:#fbfcff; --text:#121832; --copy:#4c5771; --secondary:#5a6580;
  --line:#dce2ed; --pale:#e7efff; --accent:#2354d8; --blue:#164adb; --on-blue:#fff;
  --surface:#fff; --board:#ecf1fe; --key:#fff; --modifier:#d4e0fe; --key-text:#101a32;
  --key-edge:#182b5717; --halo:#225ae42b;
}
* { box-sizing:border-box }
body { margin:0; background:var(--page); color:var(--text);
  font: 1rem/1.65 system-ui,-apple-system,"Segoe UI","PingFang SC","Microsoft YaHei",sans-serif;
  -webkit-font-smoothing:antialiased; text-rendering:optimizeLegibility; }
html[lang=en] [lang=zh-CN], html[lang=zh-CN] [lang=en], [hidden] { display:none!important }
.wrap { width:min(1120px, 90%); margin:auto; padding-bottom: max(16px,env(safe-area-inset-bottom)) }
header,footer,nav,.links,.home,a,.byline,.platform,.suggest,.row,.byline div,.packs li,.packs small,
  .start li,.row i,em,summary,.home b { display:flex; align-items:center }
h1,h2,h3,p,ul,ol { margin:0 }
h1,h2,h3,summary,a { overflow-wrap:anywhere }
.start li>div,.byline>div,.faq>div,.packs li>div { min-width:0 }
h1,h2,h3 { line-height:1.2; letter-spacing:-.03em; text-wrap:balance }
h1 { font-size:clamp(2.1rem,4.3vw,3.68rem); font-weight:750; margin:.48em 0 .33em }
h2 { font-size:clamp(1.45rem,2.4vw,2rem); font-weight:710 }
h3 { font-size:1.12rem; margin:.25em 0 .55em; letter-spacing:-.015em }
p { color:var(--copy); overflow-wrap:anywhere }
svg { flex-shrink:0 }
a { display:inline-flex; justify-content:center; color:inherit; gap:.4em; min-height:44px; text-decoration:none }
a:focus-visible,summary:focus-visible,.demo button:focus-visible { outline:3px solid var(--accent); outline-offset:5px; border-radius:8px }
.text { color:var(--accent); font-weight:600; font-size:.945rem }
.text svg { width:1.1em }
.text:hover,footer a:hover { text-decoration:underline; text-underline-offset:.26em }
header { justify-content:space-between; padding:21px 0; font-size:1rem; gap:16px }
nav { gap:4px 30px; flex-wrap:wrap; justify-content:flex-end }
nav .text,footer .text { color:var(--copy) }
.home { font-weight:730; letter-spacing:-.035em; gap:11px }
.home b { width:34px; height:34px; background:var(--text); color:var(--page); border-radius:12px; justify-content:center; font-weight:760; letter-spacing:-.07em; font-size:15px }
.lang { border-radius:28px; padding:0 16px; font-weight:560; font-size:.92rem; background:var(--pale) }
.lang:hover { color:var(--accent) }
.lang svg { width:18px }
#fallback { animation:reveal 0s 1.8s backwards }
@keyframes reveal { from { visibility:hidden } to { visibility:visible } }
.hero { display:grid; grid-template-columns: minmax(0,.95fr) minmax(0,1.12fr); gap:4.6%; align-items:center; padding:46px 0 78px }
.byline { gap:13px }
.byline div { flex-direction:column; align-items:start }
.byline strong { font-weight:670; font-size:.96rem; color:var(--accent) }
.byline small { color:var(--secondary); font-size:.87rem; font-variant-numeric:tabular-nums }
.lede { font-size:clamp(1.05rem,1.41vw,1.23rem); max-width:22em; line-height:1.68; margin-bottom:26px }
html[lang=en] .lede { max-width:26em; line-height:1.52 }
.button { display:inline-flex; min-height:58px; background:var(--blue); color:var(--on-blue);
  border-radius:36px; padding:13px 25px; gap:11px; font-weight:670; font-size:1.07rem;
  box-shadow:0 6px 15px var(--halo); text-align:center }
.button:hover { filter:brightness(1.09) }
.button:active { filter:brightness(.93) }
.button small { font-weight:540; font-size:.855em; opacity:.89; white-space:nowrap; padding-left:12px; border-left:1px solid #fff6 }
.smaller { margin:10px 0 0 }
.platform { color:var(--secondary); gap:.42em; font-size:.89rem; margin-top:12px }
.platform svg { width:1.2em }
/* An illustrative keyboard constructed from text and original SVG icons. */
.scene { aspect-ratio:1.24/1; display:grid; place-items:center; border-radius:36px;
  isolation:isolate; overflow:hidden; position:relative; width:100%; container-type:inline-size;
  background:linear-gradient(135deg,#c9e2ff 0%,#c5d2ff 58%,#c7bcff 100%) }
.scene:before,.scene:after { content:""; position:absolute; z-index:-1; border-radius:50%; width:93%; aspect-ratio:1;
  background:linear-gradient(145deg,#7ec5ff 0%,#3165ef 68%); left:-29%; bottom:-51% }
.scene:after { width:80%; left:49%; top:-41%; background:linear-gradient(146deg,#d8c8ff,#715bee) }
.sample { width:82%; transform:rotate(-4deg); color:var(--key-text); font-size:16px; font-size:3.3cqw; font-weight:500; line-height:1.15 }
.note { padding:.65em 1em; background:var(--surface); border-radius:1em 1em 1em .25em; margin:0 0 .65em .6em;
  display:flex; align-items:center; width:fit-content; font-size:1.31em; font-weight:590; box-shadow:0 4px 20px #1c2f7b13 }
.note b { color:var(--accent); border-bottom:.07em solid; font-weight:515; letter-spacing:.01em }
.note u { display:inline-block; height:1.15em; background:var(--accent); width:.075em; margin-left:.085em }
.piano { background:var(--board); border:.075em solid #ffffff70; padding:.18em .47em .64em;
  border-radius:1.3em; box-shadow:0 1.1em 2em -.65em #0d1a655e,0 .15em .4em #2d409721; }
.suggest { justify-content:space-between; font-size:1.06em; font-weight:580; padding:.78em .45em .68em .66em }
.suggest strong { color:var(--accent); font-size:1.07em }
.row { justify-content:center; gap:.245em; margin-top:.265em }
.row i { height:2.28em; width:9%; justify-content:center; border-radius:.46em; background:var(--key);
  font-style:normal; box-shadow:0 .075em 0 var(--key-edge) }
.row .fn { width:14%; background:var(--modifier) }
.sample svg { width:1.16em; height:1.16em }
.space .fn,.space .wide { font-size:.77em; height:2.96em; font-weight:600 }
.space .wide { flex-grow:1; gap:.52em; color:var(--copy) }
.space .enter { width:14%; color:var(--on-blue); background:var(--blue); border-radius:1.2em }
.space .enter svg { width:1.32em; height:1.32em }
.start,.faq,footer { border-top:1px solid var(--line) }
.start { padding:54px 0 62px }
.start li { gap:14px; align-items:start }
ol { list-style:none; display:grid; grid-template-columns:repeat(3,minmax(0,1fr)); gap:5%; padding:32px 0 0 }
em { width:34px; height:34px; font-style:normal; font-weight:700; color:var(--accent); background:var(--pale);
  flex-shrink:0; justify-content:center; border-radius:50% }
.faq { display:grid; grid-template-columns: minmax(0,1fr) minmax(0,2fr); gap:5%; padding:42px 0 68px }
.faq h2 { margin:18px 0 .6em }
summary { padding:21px 0; justify-content:space-between; gap:16px; cursor:pointer; list-style:none; font-size:1.08rem; font-weight:630 }
summary::-webkit-details-marker { display:none }
summary:hover { color:var(--accent) }
summary svg { color:var(--secondary) }
details[open] summary svg { transform:rotate(180deg) }
details { border-bottom:1px solid var(--line); scroll-margin:20px }
.inside { padding-bottom:24px }
.demo { margin:16px 0; background:var(--board); color:var(--text); border-radius:22px; padding:16px }
.demo p { font-size:.92rem }
.demo button { min-width:50px; min-height:50px; padding:4px 12px; cursor:pointer;
  font:inherit; font-weight:650; background:var(--key); color:var(--accent);
  border:1px solid var(--line); border-radius:14px; touch-action:manipulation; overflow-wrap:anywhere }
.demo button:hover { border-color:var(--accent) }
.demo .sentence { margin:12px 0; font-size:1.4rem; line-height:1.35; font-weight:600; overflow-wrap:anywhere }
.demo #character { background:var(--blue); color:var(--on-blue); margin-right:.24em; border:0 }
.demo #choices,.demo #choices>div { display:flex; align-items:center; gap:10px; flex-wrap:wrap; min-height:52px }
.demo #choices span { overflow-wrap:anywhere }
.demo #choice-one,.demo #choice-two { font-size:1.25rem }
.demo .sr { position:absolute; width:1px; height:1px; overflow:hidden; clip-path:inset(50%); white-space:nowrap }
.inside p + p,.inside a + p { margin-top:.8em }
.links { flex-wrap:wrap; gap:0 24px }
.inside p + .links { margin:10px 0 }
code { color:var(--text); font-size:.916em; overflow-wrap:anywhere }
.hash { display:block; font-size:.83em; line-height:1.6; user-select:all; margin:.3em 0 1.3em }
.packs { padding:0; margin-top:16px }
.packs li { padding:6px 0; justify-content:space-between; gap:12px; border-top:1px solid var(--line) }
.packs .text { font-variant-numeric:tabular-nums; flex-shrink:0 }
.packs small { color:var(--secondary); gap:.25em; font-weight:510 }
.packs small svg { width:1.16em }
.help { max-width:39em; margin:10vh auto 15vh }
.help p { font-size:1.1rem }
.help .links { margin:35px 0 }
footer { padding:20px 0; flex-wrap:wrap; gap:0 24px; font-size:.94rem; color:var(--copy) }
footer>span { margin-right:auto }
@media(max-width:975px) {
  .hero { gap:3%; grid-template-columns: minmax(0,1fr) minmax(0,1fr) }
  .faq { grid-template-columns: .85fr 2fr }
  ol { gap:3% }
}
@media(max-width:800px) {
  .wrap { width:min(89%,560px) }
  nav { gap:19px }
  .hero { display:flex; flex-direction:column; gap:34px; align-items:stretch; padding:25px 0 40px }
  h1 { font-size:clamp(1.9rem,8.9vw,3.28rem); margin:.61em 0 .36em }
  .lede { margin-bottom:20px }
  .scene { border-radius:26px }
  .byline img { width:53px; height:53px }
  .start,.faq { padding:34px 0 }
  .faq,ol { display:flex; flex-direction:column; gap:20px }
  .faq h2 { margin:0 }
  .faq>div:first-child p { display:none }
  ol { padding:24px 0 0 }
  h3 { margin:.2em 0 .35em }
  header { padding:13px 0 }
  .platform { margin-top:5px }
  .lang { padding:0 13px }
  footer { gap:0 14px }
}
@media(max-width:480px) {
  .home span { display:none }
  .button { padding:14px; gap:9px; font-size:1rem; width:100% }
  .button small { padding-left:10px }
  .smaller,.platform { display:flex; justify-content:center; text-align:center }
  .smaller { margin-top:5px }
  .smaller .text { font-size:.91rem }
  footer>span { flex-basis:100% }
  .text { font-size:.9rem }
}
@media(max-width:356px) {
  .button { padding-inline:10px; font-size:.93rem; gap:7px }
  nav { gap:2px 10px }
  nav svg { display:none }
  header { gap:8px }
  .platform { font-size:.8rem }
  .packs .text { font-size:.83rem }
}
@media(prefers-color-scheme:dark) {
  :root { --page:#0d1220; --text:#eff3ff; --copy:#c0c9e2; --secondary:#aab7d5;
    --line:#293451; --surface:#222c45; --accent:#a7c4ff; --pale:#1c2e52;
    --blue:#335eda; --halo:#1e44ab40; --key:#35405a; --board:#202941;
    --modifier:#495977; --key-text:#eff3ff; --key-edge:#02081870 }
  .scene { background:linear-gradient(135deg,#172d5c,#273365 58%,#413684) }
  .scene:before { background:linear-gradient(145deg,#406bd9,#172571) }
  .scene:after { background:linear-gradient(145deg,#293775,#5b4ac4) }
  .piano { border-color:#ffffff1f }
}
@media(forced-colors:active) {
  .button,.lang,.piano,.row i { border:1px solid ButtonText }
}
`
