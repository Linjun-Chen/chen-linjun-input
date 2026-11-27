#Requires -Version 5.1
param(
    [Parameter(Mandatory)][ValidatePattern('^[A-Za-z0-9_-]{1,80}$')][string]$Serial,
    [ValidatePattern('^[A-Za-z0-9_-]{1,80}$')][string]$Folder = 'SuishenInputExchange',
    [string]$AdbPath,
    [string]$PythonPath,
    [string]$ShortcutDirectory
)

$ErrorActionPreference = 'Stop'
$name = 'SuishenInput-WindowsUsbSync'
$description = 'Suishen Input: exchange Rime learning with one USB phone.'
$task = Get-ScheduledTask -TaskName $name -TaskPath '\' -ErrorAction SilentlyContinue
if ($task -and $task.Description -ne $description) { throw 'Another task uses this name.' }
if ($task -and $task.State -eq 'Running') { throw 'The USB task is running. Try again once it finishes.' }
if (!$AdbPath) { $AdbPath = (Get-Command adb.exe -CommandType Application | Select-Object -First 1).Source }
if (!$PythonPath) {
    $py = (Get-Command python.exe -CommandType Application | Select-Object -First 1).Source
    $PythonPath = & $py -c 'import sys; assert sys.version_info >= (3, 11); print(sys.executable)'
    if ($LASTEXITCODE) { throw 'Python 3.11 or later is required.' }
}
$AdbPath = (Get-Item -LiteralPath $AdbPath).FullName
$PythonPath = (Get-Item -LiteralPath $PythonPath).FullName
$pythonw = (Get-Item -LiteralPath (Join-Path (Split-Path $PythonPath -Parent) 'pythonw.exe')).FullName
$usbDevices = & $AdbPath devices
if ($LASTEXITCODE -or !($usbDevices -match ('^' + [Regex]::Escape($Serial) + '\s+device\s*$'))) {
    throw 'The selected phone must be connected and must authorize USB debugging.'
}
$registry = 'HKLM:\SOFTWARE\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall\Weasel'
$icon = (Get-ItemProperty -LiteralPath $registry).DisplayIcon
$deployer = (Get-Item -LiteralPath (Join-Path (Split-Path $icon.Trim('"') -Parent) 'WeaselDeployer.exe')).FullName
$userDir = (Get-ItemProperty -LiteralPath 'HKCU:\Software\Rime\Weasel' -ErrorAction SilentlyContinue).RimeUserDir
if (!$userDir) { $userDir = Join-Path $env:APPDATA 'Rime' }
if (!$userDir -or !(Test-Path -LiteralPath (Join-Path $userDir 'installation.yaml') -PathType Leaf)) {
    throw 'Open Weasel and deploy its profile before setting up USB sync.'
}
if ($ShortcutDirectory -and !(Test-Path -LiteralPath $ShortcutDirectory -PathType Container)) {
    throw 'The requested shortcut directory does not exist.'
}

$root = Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'RimeTools\SuishenInput'
$statePath = Join-Path $root 'status.json'
if (Test-Path -LiteralPath $statePath -PathType Leaf) {
    $state = Get-Content -LiteralPath $statePath -Raw -Encoding UTF8 | ConvertFrom-Json
    if ($state.serial -and ($state.serial -cne $Serial -or $state.folder -cne $Folder)) {
        throw 'This installation already belongs to another phone or folder. Preserve its status.json before re-pairing.'
    }
}
[IO.Directory]::CreateDirectory($root) | Out-Null
foreach ($file in 'windows_usb_sync.py','exchange.py','usb_transfer.py','WINDOWS.md') {
    $source = Join-Path $PSScriptRoot $file
    $destination = Join-Path $root $file
    if ($source -ne $destination) {
        Copy-Item -LiteralPath $source -Destination $destination -Force
        if ((Get-FileHash -LiteralPath $source).Hash -ne (Get-FileHash -LiteralPath $destination).Hash) {
            throw 'A copied component did not pass verification.'
        }
    }
}

$sid = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
$entry = Join-Path $root 'windows_usb_sync.py'
$parameters = @($entry, '--adb', $AdbPath, '--serial', $Serial, '--folder', $Folder,
    '--deployer', $deployer, '--state-dir', $root, '--sid', $sid)
$arguments = ($parameters | ForEach-Object { '"' + $_ + '"' }) -join ' '
$action = New-ScheduledTaskAction -Execute $pythonw -Argument $arguments -WorkingDirectory $root
$repeat = New-ScheduledTaskTrigger -Once -At ([DateTime]::Now.AddMinutes(1)) -RepetitionInterval (New-TimeSpan -Minutes 5)
$logon = New-ScheduledTaskTrigger -AtLogOn -User ([Security.Principal.WindowsIdentity]::GetCurrent().Name)
$principal = New-ScheduledTaskPrincipal -UserId $sid -LogonType Interactive -RunLevel Limited
$settings = New-ScheduledTaskSettingsSet -StartWhenAvailable -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries `
    -MultipleInstances IgnoreNew -ExecutionTimeLimit (New-TimeSpan -Minutes 8)
Register-ScheduledTask -TaskName $name -TaskPath '\' -Action $action -Trigger @($repeat, $logon) `
    -Settings $settings -Principal $principal -Description $description -Force | Out-Null

if ($ShortcutDirectory) {
    $wsh = New-Object -ComObject WScript.Shell
    $path = Join-Path $ShortcutDirectory ('Suishen Input USB Sync.lnk')
    $shortcut = $wsh.CreateShortcut($path)
    $shortcut.TargetPath = Join-Path $env:WINDIR 'System32\WindowsPowerShell\v1.0\powershell.exe'
    $command = ((@($PythonPath) + $parameters) | ForEach-Object { "'" + $_.Replace("'", "''") + "'" }) -join ' '
    $shortcut.Arguments = '-NoProfile -NoExit -Command "& ' + $command + ' --now"'
    $shortcut.WorkingDirectory = $root
    $shortcut.IconLocation = $deployer + ',0'
    $shortcut.Save()
}

Write-Output "Installed $name. Status: $statePath"
Write-Output "On the phone select Download/$Folder in Learning Sync once."
