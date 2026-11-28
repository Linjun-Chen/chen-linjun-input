# Sync learned words over USB on Windows

[简体中文](WINDOWS.md) · [Android setup](../README.en.md)

The phone and Weasel exchange learned words for Rime Ice Full Pinyin and English when the phone is connected. The phone can use USB without a Google account.

## First connection

1. Install Weasel, Python 3.11 or newer, and Android Platform-Tools on Windows. Select a word once in each of Weasel’s Chinese and English schemes so both learning dictionaries can be exported. If the Weasel sync folder is on a mounted drive, make sure Windows can access it. [Android Platform-Tools](https://developer.android.com/tools/releases/platform-tools)
2. Connect your phone with a data cable, turn on USB debugging, and allow this computer. Run `adb devices` to get its serial number. From the source checkout, open PowerShell in `desktop` and run the following with your phone’s serial.

   ```powershell
   .\Install-WindowsUsbSync.ps1 -Serial YOUR_DEVICE_SERIAL
   ```

3. Once the computer creates both snapshots, go to **Sync → Choose sync folder** on the phone. Open `Download/SuishenInputExchange` and tap **Use this folder**. Leave **Check USB folder automatically** on.

If PowerShell cannot find Python or ADB, pass their exact paths with `-PythonPath` and `-AdbPath`. Add `-ShortcutDirectory` to place a manual sync shortcut in a folder you already use. If Windows marks the downloaded installer as blocked, verify its source, then select **Unblock** in its file properties.

## Everyday use

- After you sign in, the Windows task checks for the connected phone every five minutes and can wait while you are typing. Android schedules folder checks about every 15 minutes and can defer them during input or under battery restrictions.
- To sync immediately, finish typing on Windows, run the sync shortcut, and then tap **Sync again** on the phone.
- If sync fails, check **Sync → Sync history** on the phone and `Documents/RimeTools/SuishenInput/status.json` on Windows.
- To pause, disable **SuishenInput-WindowsUsbSync** in Windows Task Scheduler or turn off **Check USB folder automatically** on the phone.
