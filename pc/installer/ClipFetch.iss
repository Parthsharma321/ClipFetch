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
ChangesEnvironment=yes
VersionInfoVersion={#MyAppVersion}.0
VersionInfoCompany={#MyAppPublisher}
VersionInfoDescription={#MyAppName} Setup — Multi-Platform Media Downloader
VersionInfoProductName={#MyAppName}
VersionInfoProductVersion={#MyAppVersion}.0

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"
Name: "installffmpeg"; Description: "Install FFmpeg + FFprobe (~114 MB, skipped if already installed) — merges, audio, GIF & trim"; GroupDescription: "Media Engine Tools (downloaded from official releases):"
Name: "installdeno"; Description: "Install Deno JS runtime (~42 MB, skipped if already installed) — reliable YouTube extraction"; GroupDescription: "Media Engine Tools (downloaded from official releases):"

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

[UninstallDelete]
Type: files; Name: "{app}\bin\ffmpeg.exe"
Type: files; Name: "{app}\bin\ffprobe.exe"
Type: files; Name: "{app}\bin\deno.exe"
Type: dirifempty; Name: "{app}\bin"

[Code]
const
  FFMPEG_URL = 'https://www.gyan.dev/ffmpeg/builds/ffmpeg-release-essentials.zip';
  FFMPEG_ZIP = 'ffmpeg-release-essentials.zip';
  DENO_URL = 'https://github.com/denoland/deno/releases/latest/download/deno-x86_64-pc-windows-msvc.zip';
  DENO_ZIP = 'deno-x86_64-pc-windows-msvc.zip';

var
  DownloadPage: TDownloadWizardPage;
  FFmpegDownloaded: Boolean;
  DenoDownloaded: Boolean;
  ToolsChecked: Boolean;

procedure StopClipFetchProcesses();
var
  ResultCode: Integer;
begin
  { Force-close any running or headless zombie ClipFetch.exe (and children) so
    upgrades, reinstalls, and uninstalls never stall on locked files. }
  Exec(ExpandConstant('{sys}\taskkill.exe'), '/F /T /IM {#MyAppExeName}', '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
  Sleep(500);
end;

function IsBinaryInstalled(ExeName: String): Boolean;
var
  AppBinPath, LocalApp, UserProf: String;
begin
  Result := False;
  AppBinPath := ExpandConstant('{app}\bin\' + ExeName);
  if FileExists(AppBinPath) then begin
    Result := True;
    Exit;
  end;
  if FileSearch(ExeName, GetEnv('PATH')) <> '' then begin
    Result := True;
    Exit;
  end;
  LocalApp := GetEnv('LOCALAPPDATA');
  if (LocalApp <> '') and FileExists(AddBackslash(LocalApp) + 'Microsoft\WinGet\Links\' + ExeName) then begin
    Result := True;
    Exit;
  end;
  UserProf := GetEnv('USERPROFILE');
  if (UserProf <> '') and FileExists(AddBackslash(UserProf) + '.deno\bin\' + ExeName) then begin
    Result := True;
    Exit;
  end;
end;

function NeedFFmpeg(): Boolean;
begin
  Result := WizardIsTaskSelected('installffmpeg') and
    ((not IsBinaryInstalled('ffmpeg.exe')) or (not IsBinaryInstalled('ffprobe.exe')));
end;

function NeedDeno(): Boolean;
begin
  Result := WizardIsTaskSelected('installdeno') and (not IsBinaryInstalled('deno.exe'));
end;

function DownloadOneTool(const Url, FileName, DisplayName: String; var Aborted: Boolean): Boolean;
var
  ErrorMsg: String;
begin
  Result := False;
  Aborted := False;
  DownloadPage.Clear;
  DownloadPage.SetText('Downloading required media tools...', DisplayName);
  DownloadPage.Add(Url, FileName, '');
  try
    DownloadPage.Download;
    Result := FileExists(ExpandConstant('{tmp}\' + FileName));
  except
    if DownloadPage.AbortedByUser then begin
      Aborted := True;
      Log('User cancelled download for ' + DisplayName);
    end else begin
      ErrorMsg := Format('Could not download %s.'#13#10'%s'#13#10#13#10'Continue installing ClipFetch anyway? (You can re-run Setup later when online.)', [DisplayName, GetExceptionMessage]);
      if MsgBox(ErrorMsg, mbConfirmation, MB_YESNO or MB_DEFBUTTON1) = IDNO then
        Aborted := True;
    end;
  end;
end;

function DownloadMissingTools(): Boolean;
var
  Aborted: Boolean;
  WantFFmpeg, WantDeno: Boolean;
begin
  Result := True;
  if ToolsChecked then
    Exit;
  ToolsChecked := True;
  FFmpegDownloaded := False;
  DenoDownloaded := False;

  WantFFmpeg := NeedFFmpeg();
  WantDeno := NeedDeno();
  if (not WantFFmpeg) and (not WantDeno) then
    Exit;

  DownloadPage.Show;
  try
    if WantFFmpeg then begin
      FFmpegDownloaded := DownloadOneTool(FFMPEG_URL, FFMPEG_ZIP, 'FFmpeg + FFprobe (~114 MB)', Aborted);
      if Aborted then begin
        ToolsChecked := False;
        Result := False;
        Exit;
      end;
    end;
    if WantDeno then begin
      DenoDownloaded := DownloadOneTool(DENO_URL, DENO_ZIP, 'Deno JS runtime (~42 MB)', Aborted);
      if Aborted then begin
        ToolsChecked := False;
        Result := False;
        Exit;
      end;
    end;
  finally
    DownloadPage.Hide;
  end;
end;

function EnsureExtractScript(): String;
var
  ScriptPath, Script: String;
begin
  ScriptPath := ExpandConstant('{tmp}\extract_clipfetch_tools.ps1');
  if not FileExists(ScriptPath) then begin
    Script :=
      'param([string]$ZipPath, [string]$DestDir, [string]$FileNames)' + #13#10 +
      '$ErrorActionPreference = "Stop"' + #13#10 +
      'Add-Type -AssemblyName System.IO.Compression.FileSystem' + #13#10 +
      'New-Item -ItemType Directory -Path $DestDir -Force | Out-Null' + #13#10 +
      '$wanted = $FileNames.ToLowerInvariant().Split(",") | ForEach-Object { $_.Trim() }' + #13#10 +
      '$zip = [System.IO.Compression.ZipFile]::OpenRead($ZipPath)' + #13#10 +
      'try {' + #13#10 +
      '  foreach ($entry in $zip.Entries) {' + #13#10 +
      '    $name = [System.IO.Path]::GetFileName($entry.FullName)' + #13#10 +
      '    if ($name -and ($wanted -contains $name.ToLowerInvariant())) {' + #13#10 +
      '      $target = Join-Path $DestDir $name' + #13#10 +
      '      [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $target, $true)' + #13#10 +
      '    }' + #13#10 +
      '  }' + #13#10 +
      '} finally {' + #13#10 +
      '  $zip.Dispose()' + #13#10 +
      '}' + #13#10;
    SaveStringToFile(ScriptPath, Script, False);
  end;
  Result := ScriptPath;
end;

function ExtractToolZip(const ZipName, FileNames: String): Boolean;
var
  ScriptPath, ZipPath, DestDir, Params: String;
  ResultCode: Integer;
begin
  Result := False;
  ZipPath := ExpandConstant('{tmp}\' + ZipName);
  if not FileExists(ZipPath) then
    Exit;
  ScriptPath := EnsureExtractScript();
  DestDir := ExpandConstant('{app}\bin');
  Params := Format('-NoProfile -NonInteractive -ExecutionPolicy Bypass -File "%s" -ZipPath "%s" -DestDir "%s" -FileNames "%s"', [ScriptPath, ZipPath, DestDir, FileNames]);
  Result := Exec(ExpandConstant('{sys}\WindowsPowerShell\v1.0\powershell.exe'), Params, '', SW_HIDE, ewWaitUntilTerminated, ResultCode) and (ResultCode = 0);
  if not Result then
    Log(Format('Failed extracting %s (code %d)', [ZipName, ResultCode]));
end;

procedure AddToUserPath(const DirPath: String);
var
  OrigPath, NormDir, NormPath: String;
begin
  if not RegQueryStringValue(HKCU, 'Environment', 'Path', OrigPath) then
    OrigPath := '';
  NormDir := Lowercase(RemoveBackslashUnlessRoot(DirPath));
  NormPath := ';' + Lowercase(OrigPath) + ';';
  if (Pos(';' + NormDir + ';', NormPath) > 0) or (Pos(';' + NormDir + '\;', NormPath) > 0) then
    Exit;
  if (OrigPath <> '') and (OrigPath[Length(OrigPath)] <> ';') then
    OrigPath := OrigPath + ';';
  OrigPath := OrigPath + RemoveBackslashUnlessRoot(DirPath);
  RegWriteExpandStringValue(HKCU, 'Environment', 'Path', OrigPath);
end;

procedure RemoveFromUserPath(const DirPath: String);
var
  OrigPath, NormDir, Part, NewPath: String;
  P: Integer;
begin
  if not RegQueryStringValue(HKCU, 'Environment', 'Path', OrigPath) then
    Exit;
  NormDir := Lowercase(RemoveBackslashUnlessRoot(DirPath));
  NewPath := '';
  while OrigPath <> '' do begin
    P := Pos(';', OrigPath);
    if P > 0 then begin
      Part := Copy(OrigPath, 1, P - 1);
      Delete(OrigPath, 1, P);
    end else begin
      Part := OrigPath;
      OrigPath := '';
    end;
    if (Trim(Part) <> '') and (Lowercase(RemoveBackslashUnlessRoot(Trim(Part))) <> NormDir) then begin
      if NewPath <> '' then
        NewPath := NewPath + ';';
      NewPath := NewPath + Part;
    end;
  end;
  RegWriteExpandStringValue(HKCU, 'Environment', 'Path', NewPath);
end;

procedure InitializeWizard();
begin
  DownloadPage := CreateDownloadPage('Installing Media Tools', 'Downloading required components for ClipFetch...', nil);
  DownloadPage.ShowBaseNameInsteadOfUrl := True;
  ToolsChecked := False;
  FFmpegDownloaded := False;
  DenoDownloaded := False;
end;

function InitializeSetup(): Boolean;
begin
  if WizardSilent() then
    StopClipFetchProcesses();
  Result := True;
end;

function NextButtonClick(CurPageID: Integer): Boolean;
begin
  Result := True;
  if CurPageID = wpReady then begin
    StopClipFetchProcesses();
    Result := DownloadMissingTools();
  end;
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
begin
  StopClipFetchProcesses();
  if WizardSilent() and (not ToolsChecked) then
    DownloadMissingTools();
  Result := '';
end;

procedure CurStepChanged(CurStep: TSetupStep);
var
  BinDir: String;
  InstalledAny: Boolean;
begin
  if CurStep = ssPostInstall then begin
    InstalledAny := False;
    if FFmpegDownloaded then begin
      WizardForm.StatusLabel.Caption := 'Extracting FFmpeg & FFprobe into ClipFetch\bin...';
      if ExtractToolZip(FFMPEG_ZIP, 'ffmpeg.exe,ffprobe.exe') then
        InstalledAny := True;
    end;
    if DenoDownloaded then begin
      WizardForm.StatusLabel.Caption := 'Extracting Deno JS runtime into ClipFetch\bin...';
      if ExtractToolZip(DENO_ZIP, 'deno.exe') then
        InstalledAny := True;
    end;
    BinDir := ExpandConstant('{app}\bin');
    if InstalledAny or
       FileExists(BinDir + '\ffmpeg.exe') or
       FileExists(BinDir + '\ffprobe.exe') or
       FileExists(BinDir + '\deno.exe') then begin
      AddToUserPath(BinDir);
    end;
  end;
end;

function InitializeUninstall(): Boolean;
begin
  StopClipFetchProcesses();
  Result := True;
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
begin
  if CurUninstallStep = usPostUninstall then
    RemoveFromUserPath(ExpandConstant('{app}\bin'));
end;
