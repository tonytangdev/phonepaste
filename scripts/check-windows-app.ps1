# Installs target\PhonePaste-Setup.exe, starts it, and removes it again. For a
# machine that is thrown away afterwards: it replaces an installed PhonePaste.
#
#     check-windows-app.ps1 -Picture window.png    # the pairing window, to look at
param([Parameter(Mandatory)][string]$Picture)
$ErrorActionPreference = 'Stop'

function Wait-Until([string]$What, [scriptblock]$Is) {
    foreach ($try in 1..60) {
        if (& $Is) { return }
        Start-Sleep -Seconds 1
    }
    throw "Never happened: $What"
}

$app = "$env:LOCALAPPDATA\Programs\PhonePaste"
$quiet = '/VERYSILENT', '/SUPPRESSMSGBOXES', '/NORESTART'
$setup = Start-Process target\PhonePaste-Setup.exe $quiet -Wait -PassThru
if ($setup.ExitCode -ne 0) { throw "The installer ended with $($setup.ExitCode)" }

try {
    # As a person does it, through the shortcut.
    Invoke-Item "$([Environment]::GetFolderPath('Programs'))\PhonePaste.lnk"
    Wait-Until 'it listens for phones' { Get-NetTCPConnection -State Listen -LocalPort 7778 -ErrorAction Ignore }
    Wait-Until 'the window for adding a phone opens' {
        (Get-Process phonepaste -ErrorAction Ignore).MainWindowTitle -eq 'PhonePaste'
    }
    # The page inside takes a moment to draw.
    Start-Sleep -Seconds 8
} finally {
    Add-Type -AssemblyName System.Windows.Forms, System.Drawing
    $screen = [Windows.Forms.Screen]::PrimaryScreen.Bounds
    $image = [Drawing.Bitmap]::new($screen.Width, $screen.Height)
    [Drawing.Graphics]::FromImage($image).CopyFromScreen($screen.Location, [Drawing.Point]::Empty, $screen.Size)
    $image.Save((Join-Path (Get-Location) $Picture))
}

$second = Start-Process "$app\phonepaste.exe" -PassThru
if (-not $second.WaitForExit(20000)) { throw 'A second PhonePaste keeps running next to the first' }

# The uninstaller goes on in a copy of itself, so waiting for it is not enough.
Start-Process "$app\unins000.exe" $quiet -Wait
Wait-Until 'everything is removed' { -not (Test-Path $app) -and -not (Get-Process phonepaste -ErrorAction Ignore) }
'PhonePaste installs, starts, opens its window and can be removed.'
