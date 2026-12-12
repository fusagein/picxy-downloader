; ---------------------------------------------------------------------------
;  PICXY Downloader — Inno Setup script
;  Build:  ISCC.exe /DAppVersion=1.1.0  installer\picxy-downloader.iss
;  Expects a staged "dist" folder next to this script's parent:
;     dist\PICXYDownloader.exe
;     dist\engine\yt-dlp.exe
;     dist\engine\ffmpeg.exe + *.dll  (shared build)
;     dist\LICENSE.txt, dist\THIRD-PARTY-NOTICES.txt
; ---------------------------------------------------------------------------

#ifndef AppVersion
  #define AppVersion "1.1.0"
#endif

#define AppName        "PICXY Downloader"
#define AppPublisher   "PICXY"
#define AppExe         "PICXYDownloader.exe"
#define AppUrl         "https://github.com/fusagein/picxy-downloader"

[Setup]
AppId={{C223BC74-288B-487F-88CB-E551C2438324}
AppName={#AppName}
AppVersion={#AppVersion}
AppVerName={#AppName} {#AppVersion}
AppPublisher={#AppPublisher}
AppPublisherURL={#AppUrl}
AppSupportURL={#AppUrl}/issues
AppUpdatesURL={#AppUrl}/releases
VersionInfoVersion={#AppVersion}
VersionInfoCompany={#AppPublisher}
VersionInfoDescription={#AppName} Setup
VersionInfoProductName={#AppName}
VersionInfoProductVersion={#AppVersion}

; per-user install by default (no UAC prompt); the user may switch to all-users
DefaultDirName={localappdata}\Programs\{#AppName}
DefaultGroupName={#AppName}
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
AllowNoIcons=yes

OutputDir=..\publish
OutputBaseFilename=PICXY-Downloader-Setup-{#AppVersion}
SetupIconFile=..\src\PicxyDownloader\Assets\app.ico
UninstallDisplayIcon={app}\{#AppExe}
UninstallDisplayName={#AppName}
LicenseFile=..\LICENSE

Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0.17763
CloseApplications=yes
RestartApplications=no
AppMutex=PICXYDownloader.SingleInstance

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

[Files]
; the app itself
Source: "..\dist\PICXYDownloader.exe"; DestDir: "{app}"; Flags: ignoreversion
; bundled engine (yt-dlp + ffmpeg + its DLLs) so the first launch needs no downloads
Source: "..\dist\engine\*"; DestDir: "{app}\engine"; Flags: ignoreversion recursesubdirs createallsubdirs
; legal bits
Source: "..\dist\LICENSE.txt"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\dist\THIRD-PARTY-NOTICES.txt"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{group}\{#AppName}"; Filename: "{app}\{#AppExe}"
Name: "{group}\{cm:UninstallProgram,{#AppName}}"; Filename: "{uninstallexe}"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\{#AppExe}"; Tasks: desktopicon

[Run]
Filename: "{app}\{#AppExe}"; Description: "{cm:LaunchProgram,{#AppName}}"; Flags: nowait postinstall skipifsilent

[UninstallDelete]
; the engine and settings live in %LOCALAPPDATA%\PICXY Downloader and are intentionally kept:
; removing the app must not delete the user's downloads or preferences.
