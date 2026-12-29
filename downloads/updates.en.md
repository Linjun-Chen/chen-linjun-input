# Have your phone check for updates

[Home](../README.en.md) · [简体中文](updates.md) · [Computer assistant](assistant.en.md)

**Update now**　Sign in to GitHub with an authorized account. Download [Daily](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-input-arm64.apk) or [Test](https://github.com/example.invalid/archived-input/releases/latest/download/suishen-input-test-arm64.apk) and confirm the update. If Android asks to install a second keyboard, reports a signature conflict or warns about a downgrade, cancel and check the channel.

## Set up periodic checks

The optional open-source app Obtainium can find new versions for you. Suishen Input has no Internet permission. If you prefer to sign in only in the browser, use the links above.

1. Install Obtainium from its [official releases](https://github.com/ImranR98/Obtainium/releases/latest). The updater needs its own access to this private repository.
2. Only if you want to grant access, follow [GitHub’s fine-grained token guide](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/managing-your-personal-access-tokens#creating-a-fine-grained-personal-access-token). Select only `suishen-input` under the owning account. Grant **Contents → Read-only**, keep the default metadata permission and set an expiration date. Enter the token only in Obtainium’s GitHub source settings. Keep it out of the keyboard, links, screenshots, messages and exported profiles. [Required GitHub permissions](https://docs.github.com/en/rest/releases/assets#get-a-release-asset)
3. In Suishen Input, choose **Advanced → Automatic update checks → Add to Obtainium**. Review the name and confirm your current channel. If needed, download the raw [Daily profile](obtainium-daily.json) or [Test profile](obtainium-test.json) from its GitHub file page and import it in Obtainium. Choose one profile. Neither contains credentials.
4. Check manually once. Expect a single matching file as shown below. Choose a check interval in Obtainium. To save mobile data, choose Check and update on Wi-Fi and Check only on cellular. Keep notification prompts if you want to confirm each install.

| Your device | Package | Update file |
| --- | --- | --- |
| Daily, including installs from the starter APK | `local.rime.unified` | `suishen-input-arm64.apk` |
| Dedicated test device | `local.rime.unified.qa` | `suishen-input-test-arm64.apk` |

**Checking, downloading and installing are separate.** When switching from a manual install, Android may prompt for confirmation. Later background installation depends on the Android version, previous installer, permissions and background settings. Battery restrictions can delay checks. Keep the existing app installed. [Background update requirements](https://wiki.obtainium.imranr.dev/app_tracking/#background-updates) · [Importing profiles](https://wiki.obtainium.imranr.dev/deep_links/)

## Troubleshooting

- **404 or 403**　Check that the current account can [open the repository](https://github.com/example.invalid/archived-input/) in a browser. Check access scope and expiry. The direct links above work with an authorized browser session.
- **Three APK choices**　Cancel and import the matching profile again. Regular updates only need the one file above.
- **Stop automatic checks**　Stop tracking the app in Obtainium and revoke its dedicated token on GitHub. Keep the keyboard installed.
- **Check the version only**　Compare [Daily metadata](https://github.com/example.invalid/archived-input/releases/latest/download/version.json) or [Test metadata](https://github.com/example.invalid/archived-input/releases/latest/download/test-version.json) with the version under Advanced. [Optional packs](packs.en.md) are managed separately.
