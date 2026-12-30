# Automatic update checks

[中文](updates.md) · [First install](daily.en.md) · [Update manually](https://chenlinjun.com/input/?lang=en)

For occasional updates, use **Advanced → Check for updates**. For periodic checks, you can use the open-source app [Obtainium](https://obtainium.imranr.dev/). Neither option requires a GitHub account, a token or a cable.

## Set up once

1. Install the keyboard you want to keep. Install [Obtainium](https://obtainium.imranr.dev/) and open it once.
2. Open the keyboard app. Go to **Advanced → Automatic update checks → Add to Obtainium**. Check that the source is **Linjun-Chen/chen-linjun-input** and confirm. The button selects the installed channel.
3. Refresh once in Obtainium. Check the name and version, then choose your background checks, notifications and automatic updates. Confirm downloads or installs when Android asks.

**Why is the update smaller?** It replaces the keyboard app. Your installed packs and learned words stay on the phone.

| Keyboard | Name in Obtainium | Update file |
| --- | --- | --- |
| Daily | Chen Linjun Input | `chen-linjun-input-arm64.apk` |
| Test | Chen Linjun Input Test | `chen-linjun-input-test-arm64.apk` |

## Troubleshooting

- **Missing button** — First update your [daily](daily.en.md) or [test](test.en.md) app in place. Alternatively, download the [daily preset](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest/download/obtainium-daily.json) or [test preset](https://github.com/Linjun-Chen/chen-linjun-input/releases/latest/download/obtainium-test.json) and import the JSON in Obtainium.
- **Tracking the old project** — Change the source in Obtainium. If you must remove the old tracking entry, keep the keyboard installed. Use one source per installed channel.
- **Only seeing notifications** — Checking, downloading and installing are separate steps. Battery restrictions can delay checks. Automatic installation depends on Android and your settings. Check the name in system prompts.
- **Signature mismatch** — Cancel and keep your data. Check whether you installed a daily, test or self-built APK. Stick to the same package and signer.

[Obtainium deep links](https://wiki.obtainium.imranr.dev/deep_links/) · [Optional packs](packs.en.md) · [Privacy](privacy.en.md)
