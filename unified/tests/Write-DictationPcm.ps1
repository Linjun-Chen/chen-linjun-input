[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [string]$OutputDirectory,
    [ValidateSet('all', 'development', 'acceptance')]
    [string]$Cohort = 'all',
    [string]$FixtureFile = (Join-Path $PSScriptRoot 'dictation-b91-pcm.tsv')
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Speech

$cases = Import-Csv -LiteralPath $FixtureFile -Delimiter ([char]9) -Encoding UTF8
$selected = @($cases | Where-Object { $Cohort -eq 'all' -or $_.cohort -eq $Cohort })
if ($selected.Count -eq 0 -or @($selected | Where-Object { $_.id -notmatch '^[a-z0-9-]+$' }).Count -gt 0) {
    throw 'The fixture list is empty or contains an invalid ID.'
}

$directory = New-Item -Path $OutputDirectory -ItemType Directory
$format = New-Object System.Speech.AudioFormat.SpeechAudioFormatInfo(16000,
    [System.Speech.AudioFormat.AudioBitsPerSample]::Sixteen,
    [System.Speech.AudioFormat.AudioChannel]::Mono)
$chineseVoices = @(
    @{ Name = 'Microsoft Kangkang'; Rate = -1; Suffix = 1 }
    @{ Name = 'Microsoft Yaoyao'; Rate = 2; Suffix = 2 }
)
$englishVoices = @(
    @{ Name = 'Microsoft David Desktop'; Rate = -1; Suffix = 1 }
    @{ Name = 'Microsoft Zira Desktop'; Rate = 2; Suffix = 2 }
)
foreach ($case in $selected) {
    $voices = if ($case.language -eq 'en') { $englishVoices } else { $chineseVoices }
    foreach ($voice in $voices) {
        $target = Join-Path $directory.FullName ('{0}-{1}.wav' -f $case.id, $voice.Suffix)
        if (Test-Path -LiteralPath $target) {
            throw "Fixture already exists at $target"
        }
        $synthesizer = New-Object System.Speech.Synthesis.SpeechSynthesizer
        try {
            $synthesizer.SelectVoice($voice.Name)
            $synthesizer.Rate = $voice.Rate
            $synthesizer.SetOutputToWaveFile($target, $format)
            $synthesizer.Speak($case.spoken)
        } finally {
            $synthesizer.Dispose()
        }
    }
}
