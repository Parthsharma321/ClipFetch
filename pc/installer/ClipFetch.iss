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
ArchiveExtraction=full
VersionInfoVersion={#MyAppVersion}.0
VersionInfoCompany={#MyAppPublisher}
VersionInfoDescription={#MyAppName} Setup — Multi-Platform Media Downloader
VersionInfoProductName={#MyAppName}
VersionInfoProductVersion={#MyAppVersion}.0

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"
Name: "installffmpeg"; Description: "[Required] Install FFmpeg + FFprobe (~35 MB .7z, fast CDN) — merging, audio, GIF & trim"; GroupDescription: "Required Media Engine Tools (skipped if already installed):"
Name: "installdeno"; Description: "[Required] Install Deno JS runtime (~42 MB .zip, fast CDN) — reliable YouTube extraction"; GroupDescription: "Required Media Engine Tools (skipped if already installed):"

#ifndef SourceExe
  #define SourceExe "..\..\builds\pc\ClipFetch.exe"
#endif

[Files]
Source: "{#SourceExe}"; DestDir: "{app}"; DestName: "{#MyAppExeName}"; Flags: ignoreversion
Source: "..\..\web\static\favicon.ico"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\..\LICENSE"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\..\README.md"; DestDir: "{app}"; Flags: ignoreversion
Source: "INFO_AFTER.txt"; DestDir: "{app}"; DestName: "QuickStart.txt"; Flags: ignoreversion
Source: "fast_download_tools.ps1"; Flags: dontcopy
Source: "{tmp}\ffmpeg-essentials.7z"; DestDir: "{tmp}\ff_ext"; Flags: external extractarchive recursesubdirs skipifsourcedoesntexist ignoreversion deleteafterinstall
Source: "{tmp}\deno.zip"; DestDir: "{tmp}\dn_ext"; Flags: external extractarchive recursesubdirs skipifsourcedoesntexist ignoreversion deleteafterinstall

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
var
  ProgressPage: TOutputProgressWizardPage;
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

function ReadFileLine(const Lines: TArrayOfString; Index: Integer; const Fallback: String): String;
begin
  if (Index >= 0) and (Index < GetArrayLength(Lines)) then
    Result := Trim(Lines[Index])
  else
    Result := Fallback;
end;

function ReadKvValue(const Lines: TArrayOfString; const Key: String): String;
var
  I: Integer;
  Prefix: String;
begin
  Result := '';
  Prefix := Key + '=';
  for I := 0 to GetArrayLength(Lines) - 1 do begin
    if Pos(Prefix, Lines[I]) = 1 then begin
      Result := Trim(Copy(Lines[I], Length(Prefix) + 1, MaxInt));
      Exit;
    end;
  end;
end;

function DownloadMissingTools(): Boolean;
var
  WantFFmpeg, WantDeno: Boolean;
  ScriptPath, ProgressPath, ResultPath, Params, Line1, Line2, ErrorMsg: String;
  Lines: TArrayOfString;
  Pct, ResultCode, ElapsedMs: Integer;
  Launched: Boolean;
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

  ExtractTemporaryFile('fast_download_tools.ps1');
  ScriptPath := ExpandConstant('{tmp}\fast_download_tools.ps1');
  ProgressPath := ExpandConstant('{tmp}\dl_progress.txt');
  ResultPath := ExpandConstant('{tmp}\dl_result.txt');
  DeleteFile(ProgressPath);
  DeleteFile(ResultPath);
  DeleteFile(ExpandConstant('{tmp}\ffmpeg-essentials.7z'));
  DeleteFile(ExpandConstant('{tmp}\deno.zip'));

  Params := Format('-NoProfile -NonInteractive -ExecutionPolicy Bypass -File "%s" -OutDir "%s" -WantFFmpeg %d -WantDeno %d -ProgressFile "%s" -ResultFile "%s" -Streams 4', [ScriptPath, ExpandConstant('{tmp}'), Ord(WantFFmpeg), Ord(WantDeno), ProgressPath, ResultPath]);

  ProgressPage.SetText('Starting fast parallel GitHub CDN download...', 'Connecting (4x parallel streams per tool)...');
  ProgressPage.SetProgress(2, 100);
  ProgressPage.Show;
  try
    Launched := Exec(ExpandConstant('{sys}\WindowsPowerShell\v1.0\powershell.exe'), Params, '', SW_HIDE, ewNoWait, ResultCode);
    if not Launched then begin
      ErrorMsg := 'Could not start the fast downloader (PowerShell). Continue installing ClipFetch anyway?';
      if MsgBox(ErrorMsg, mbConfirmation, MB_YESNO or MB_DEFBUTTON1) = IDNO then begin
        ToolsChecked := False;
        Result := False;
      end;
      Exit;
    end;

    ElapsedMs := 0;
    while (not FileExists(ResultPath)) and (ElapsedMs < 600000) do begin
      if FileExists(ProgressPath) and LoadStringsFromFile(ProgressPath, Lines) then begin
        Pct := StrToIntDef(ReadFileLine(Lines, 0, '5'), 5);
        Line1 := ReadFileLine(Lines, 1, 'Downloading media tools...');
        Line2 := ReadFileLine(Lines, 2, '');
        ProgressPage.SetText(Line1, Line2);
        ProgressPage.SetProgress(Pct, 100);
        WizardForm.Update;
      end;
      Sleep(180);
      ElapsedMs := ElapsedMs + 180;
    end;

    if FileExists(ResultPath) and LoadStringsFromFile(ResultPath, Lines) then begin
      FFmpegDownloaded := (ReadKvValue(Lines, 'FFMPEG') = 'OK') and FileExists(ExpandConstant('{tmp}\ffmpeg-essentials.7z'));
      DenoDownloaded := (ReadKvValue(Lines, 'DENO') = 'OK') and FileExists(ExpandConstant('{tmp}\deno.zip'));
      ErrorMsg := ReadKvValue(Lines, 'ERROR');
      if ErrorMsg <> '' then begin
        ErrorMsg := 'FFmpeg and Deno are required for downloading and merging videos, audio, and YouTube files.'#13#10#13#10 + ErrorMsg + #13#10#13#10'Continue installing ClipFetch anyway? (ClipFetch will show a popup inside the app to download them later.)';
        if MsgBox(ErrorMsg, mbConfirmation, MB_YESNO or MB_DEFBUTTON1) = IDNO then begin
          ToolsChecked := False;
          Result := False;
        end;
      end;
    end else begin
      ErrorMsg := 'The media tools download timed out or exited unexpectedly. Continue installing ClipFetch anyway?';
      if MsgBox(ErrorMsg, mbConfirmation, MB_YESNO or MB_DEFBUTTON1) = IDNO then begin
        ToolsChecked := False;
        Result := False;
      end;
    end;
  finally
    ProgressPage.Hide;
  end;
end;

function CopyFileByNameRecursive(const RootDir, TargetName, DestPath: String): Boolean;
var
  FindRec: TFindRec;
  FullPath: String;
begin
  Result := False;
  if not DirExists(RootDir) then
    Exit;
  if FindFirst(AddBackslash(RootDir) + '*', FindRec) then begin
    try
      repeat
        if (FindRec.Name <> '.') and (FindRec.Name <> '..') then begin
          FullPath := AddBackslash(RootDir) + FindRec.Name;
          if (FindRec.Attributes and FILE_ATTRIBUTE_DIRECTORY) <> 0 then begin
            if CopyFileByNameRecursive(FullPath, TargetName, DestPath) then begin
              Result := True;
              Exit;
            end;
          end else if CompareText(FindRec.Name, TargetName) = 0 then begin
            Result := CopyFile(FullPath, DestPath, False);
            if Result then
              Exit;
          end;
        end;
      until not FindNext(FindRec);
    finally
      FindClose(FindRec);
    end;
  end;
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
  ProgressPage := CreateOutputProgressPage('Downloading Media Tools', 'Using fast parallel GitHub CDN streams...');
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
var
  MissingMsg: String;
begin
  Result := True;
  if CurPageID = wpSelectTasks then begin
    MissingMsg := '';
    if (not WizardIsTaskSelected('installffmpeg')) and
       ((not IsBinaryInstalled('ffmpeg.exe')) or (not IsBinaryInstalled('ffprobe.exe'))) then
      MissingMsg := MissingMsg + '  - FFmpeg + FFprobe (required for merging 1080p/4K video+audio, MP3/FLAC/WAV, GIF & trimming)'#13#10;
    if (not WizardIsTaskSelected('installdeno')) and (not IsBinaryInstalled('deno.exe')) then
      MissingMsg := MissingMsg + '  - Deno JS runtime (required for reliable YouTube video extraction)'#13#10;
    if MissingMsg <> '' then begin
      if MsgBox('FFmpeg and Deno are required for downloading videos and files properly:'#13#10#13#10 +
                MissingMsg + #13#10 +
                'Go back and install them now? (Click No to continue anyway; ClipFetch will also offer to download them when opened.)',
                mbConfirmation, MB_YESNO or MB_DEFBUTTON1) = IDYES then
        Result := False;
    end;
  end else if CurPageID = wpReady then begin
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
  BinDir, FfExtDir, DnExtDir: String;
  InstalledAny: Boolean;
begin
  if CurStep = ssPostInstall then begin
    BinDir := ExpandConstant('{app}\bin');
    FfExtDir := ExpandConstant('{tmp}\ff_ext');
    DnExtDir := ExpandConstant('{tmp}\dn_ext');
    InstalledAny := False;

    if FFmpegDownloaded and DirExists(FfExtDir) then begin
      WizardForm.StatusLabel.Caption := 'Installing FFmpeg & FFprobe into ClipFetch\bin...';
      ForceDirectories(BinDir);
      if CopyFileByNameRecursive(FfExtDir, 'ffmpeg.exe', BinDir + '\ffmpeg.exe') then
        InstalledAny := True;
      if CopyFileByNameRecursive(FfExtDir, 'ffprobe.exe', BinDir + '\ffprobe.exe') then
        InstalledAny := True;
      DelTree(FfExtDir, True, True, True);
    end;

    if DenoDownloaded and DirExists(DnExtDir) then begin
      WizardForm.StatusLabel.Caption := 'Installing Deno JS runtime into ClipFetch\bin...';
      ForceDirectories(BinDir);
      if CopyFileByNameRecursive(DnExtDir, 'deno.exe', BinDir + '\deno.exe') then
        InstalledAny := True;
      DelTree(DnExtDir, True, True, True);
    end;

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
