; ClipFetch Windows Installer Script (Inno Setup 6)
; Developer: Parth Sharma | MIT License (c) 2026

#define MyAppName "ClipFetch"
#define MyAppVersion "3.1.1"
#define MyAppPublisher "Parth Sharma"
#define MyAppURL "https://github.com/Parthsharma321/ClipFetch"
#define MyAppExeName "ClipFetch.exe"

[Setup]
; Unique AppId — keep identical across future releases so upgrades replace cleanly
AppId={{8D7E9A42-6F1B-4C8A-9E35-2B7F1C4D8A20}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppVerName={#MyAppName} v{#MyAppVersion}
AppPublisher={#MyAppPublisher}
AppPublisherURL={#MyAppURL}
AppSupportURL={#MyAppURL}
AppUpdatesURL={#MyAppURL}/releases
AppCopyright=Copyright (c) 2026 {#MyAppPublisher}. MIT License.
DefaultDirName={autopf}\{#MyAppName}
DefaultGroupName={#MyAppName}
DisableWelcomePage=no
DisableProgramGroupPage=yes
InfoBeforeFile=INFO_BEFORE.txt
LicenseFile=..\..\LICENSE
InfoAfterFile=INFO_AFTER.txt
WizardImageFile=wizard-banner.bmp
WizardSmallImageFile=wizard-small.bmp
WizardImageStretch=yes
OutputDir=..\..\dist
OutputBaseFilename=ClipFetch-Setup-v{#MyAppVersion}
SetupIconFile=..\..\web\static\favicon.ico
UninstallDisplayIcon={app}\{#MyAppExeName}
UninstallDisplayName={#MyAppName}
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
CloseApplications=force
RestartApplications=no
VersionInfoVersion={#MyAppVersion}.0
VersionInfoCompany={#MyAppPublisher}
VersionInfoDescription={#MyAppName} Setup — Multi-Platform Media Downloader
VersionInfoProductName={#MyAppName}
VersionInfoProductVersion={#MyAppVersion}.0

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"

#ifndef SourceExe
  #define SourceExe "..\..\builds\pc\ClipFetch.exe"
#endif

[Files]
Source: "{#SourceExe}"; DestDir: "{app}"; DestName: "{#MyAppExeName}"; Flags: ignoreversion
Source: "..\..\web\static\favicon.ico"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\..\LICENSE"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\..\README.md"; DestDir: "{app}"; Flags: ignoreversion
Source: "INFO_AFTER.txt"; DestDir: "{app}"; DestName: "QuickStart.txt"; Flags: ignoreversion

[Icons]
Name: "{autoprograms}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; IconFilename: "{app}\favicon.ico"; Comment: "Download videos, stories, audio & photos from YT, IG, FB, X, Spotify, Snapchat & TikTok"
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; IconFilename: "{app}\favicon.ico"; Tasks: desktopicon; Comment: "ClipFetch Media Downloader"

[Run]
Filename: "{app}\{#MyAppExeName}"; Description: "{cm:LaunchProgram,{#StringChange(MyAppName, '&', '&&')}}"; Flags: nowait postinstall skipifsilent

[Code]
procedure StopClipFetchProcesses();
var
  ResultCode: Integer;
begin
  { Force-close any running or headless zombie ClipFetch.exe (and children) so
    upgrades, reinstalls, and uninstalls never stall on locked files. }
  Exec(ExpandConstant('{sys}\taskkill.exe'), '/F /T /IM {#MyAppExeName}', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Sleep(500);
end;

function InitializeSetup(): Boolean;
begin
  if WizardSilent() then
    StopClipFetchProcesses();
  Result := True;
end;

function NextButtonClick(CurPageID: Integer): Boolean;
begin
  if CurPageID = wpReady then
    StopClipFetchProcesses();
  Result := True;
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
begin
  StopClipFetchProcesses();
  Result := '';
end;

function InitializeUninstall(): Boolean;
begin
  StopClipFetchProcesses();
  Result := True;
end;
