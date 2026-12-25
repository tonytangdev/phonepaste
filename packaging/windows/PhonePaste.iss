; The Windows installer, built by scripts/build-windows-installer.sh.

[Setup]
; Never changes: Windows knows by it that a newer version replaces the older one.
AppId={{8C0B7A52-6E0D-4D57-9C3B-51F4E2A7D916}
AppName=PhonePaste
AppVersion={#Version}
AppPublisher=Tony Tang
AppPublisherURL=https://tonytang.dev/phonepaste
VersionInfoVersion={#Version}
; For this person only, which needs no administrator.
PrivilegesRequired=lowest
DefaultDirName={autopf}\PhonePaste
DisableDirPage=yes
DisableProgramGroupPage=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0.17763
SetupIconFile=..\..\assets\app-icon.ico
UninstallDisplayIcon={app}\phonepaste.exe
WizardStyle=modern
; The agent has no window to close, so it is stopped below instead.
CloseApplications=no
OutputDir=..\..\target
OutputBaseFilename=PhonePaste-Setup

[Files]
Source: "..\..\target\release\phonepaste.exe"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\..\LICENSE"; DestDir: "{app}"; DestName: "LICENSE.txt"; Flags: ignoreversion

[Icons]
; Windows shows notifications under this name: see src/adapters/notifications.rs.
Name: "{autoprograms}\PhonePaste"; Filename: "{app}\phonepaste.exe"; AppUserModelID: "io.github.tonytangdev.phonepaste.desktop"

[Registry]
; Written by src/adapters/login_on_windows.rs, and gone with the app.
Root: HKCU; Subkey: "Software\Microsoft\Windows\CurrentVersion\Run"; ValueType: none; ValueName: "PhonePaste"; Flags: uninsdeletevalue dontcreatekey

[Run]
Filename: "{app}\phonepaste.exe"; Description: "Open PhonePaste"; Flags: postinstall nowait skipifsilent

[UninstallRun]
Filename: "{sys}\taskkill.exe"; Parameters: "/F /IM phonepaste.exe"; Flags: runhidden; RunOnceId: "Stop"

[UninstallDelete]
; What the window left behind. The paired devices stay, as they do on a Mac.
Type: filesandordirs; Name: "{localappdata}\PhonePaste\window"

[Code]
const
  WebView = 'Microsoft\EdgeUpdate\Clients\{F3017226-FE2A-4295-8BDF-00C3A9A7E4C5}';

function HasWebView: Boolean;
var
  Version: String;
begin
  Result := RegQueryStringValue(HKLM32, 'SOFTWARE\' + WebView, 'pv', Version)
    or RegQueryStringValue(HKCU, 'Software\' + WebView, 'pv', Version);
end;

function InitializeSetup: Boolean;
var
  Error: Integer;
begin
  Result := True;
  // Windows 11 has it, and nearly every Windows 10. Without it no phone can be paired.
  if not HasWebView then
    if SuppressibleMsgBox('PhonePaste needs Microsoft Edge WebView2 to add a phone, and this computer does not have it.'
      + #13#10#13#10 + 'Open Microsoft''s download page?', mbConfirmation, MB_YESNO, IDNO) = IDYES then
      ShellExec('open', 'https://go.microsoft.com/fwlink/p/?LinkId=2124703', '', '', SW_SHOWNORMAL, ewNoWait, Error);
end;

// The app that updates itself quits for it, so it is opened again also when it
// could not be replaced: src/adapters/releases_on_windows.rs.
procedure DeinitializeSetup;
var
  App: String;
  Code: Integer;
begin
  App := GetEnv('PHONEPASTE_REOPEN');
  if App <> '' then
    Exec(App, GetEnv('PHONEPASTE_ARGUMENTS'), '', SW_SHOWNORMAL, ewNoWait, Code);
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
var
  Code: Integer;
begin
  // A program that runs cannot be replaced.
  Exec(ExpandConstant('{sys}\taskkill.exe'), '/F /IM phonepaste.exe', '', SW_HIDE, ewWaitUntilTerminated, Code);
  Result := '';
end;
