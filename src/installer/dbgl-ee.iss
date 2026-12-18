; alpha 57: the Windows installer of the DBGL Extended Edition (Inno Setup 6), built by tools/mkinstaller.py in the workflow
; "Release packages" from the files of the -windows.zip (with its Java). Installs for the current user only (no admin
; needed, the program folder stays writable for the one-click update), into %LOCALAPPDATA%\Programs\DBGL Extended Edition.
; The data (database, profiles, captures, settings) is kept in %LOCALAPPDATA%\DBGL (launch.l4j.ini beside launch.exe) and
; stays there when DBGL is uninstalled. The same installer is used by winget (InstallerType inno, Scope user).
; Over an installed version it updates (same folder, lib and jre renewed; the page "Ready" names both versions); over a
; newer one it asks first (silent, as with winget, it then stops).
;
; Defined by mkinstaller.py on the command line of ISCC:
;   SrcDir   the unpacked -windows.zip          AppVer   the version as shown, e.g. "0.101 alpha 57"
;   OutDir   where the setup is written         VerNum   the version in numbers, e.g. "0.101.57"
;   OutName  the file name of the setup without ".exe"

#ifndef SrcDir
  #error SrcDir is not defined (build with tools/mkinstaller.py)
#endif

#define AppName "DBGL Extended Edition"
#define RepoUrl "https://github.com/mrmercy82/dbgl-extended-edition"

[Setup]
; never change the AppId: Windows, winget and later setups know the installation by it
AppId={{DD5E3EB1-B99A-45C1-B2E7-6DE716B93917}
AppName={#AppName}
AppVersion={#VerNum}
AppVerName={#AppName} {#AppVer}
AppPublisher=mrmercy82
AppPublisherURL={#RepoUrl}
AppSupportURL={#RepoUrl}/issues
AppUpdatesURL={#RepoUrl}/releases
VersionInfoVersion={#VerNum}.0
VersionInfoProductTextVersion={#AppVer}
PrivilegesRequired=lowest
; a DBGL that is running is closed for the installation, by force if it does not close by itself (alpha 58: with a
; window open in DBGL - the profile editor - it did not, and a silent setup, as winget starts it, gave up with exit
; code 5 after 40 seconds: "Defaulting to Abort for suppressed message box"). The setup with its pages still asks first.
CloseApplications=force
RestartApplications=no
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
DefaultDirName={autopf}\{#AppName}
DisableProgramGroupPage=yes
LicenseFile={#SrcDir}\COPYING
SetupIconFile=..\launcher\dbgl.ico
UninstallDisplayIcon={app}\launch.exe
UninstallDisplayName={#AppName}
OutputDir={#OutDir}
OutputBaseFilename={#OutName}
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
ShowLanguageDialog=auto

[Languages]
Name: "en"; MessagesFile: "compiler:Default.isl"
; only the translations this Inno Setup brings along (DBGL has some more)
#if FileExists(CompilerPath + "Languages\Arabic.isl")
Name: "ar"; MessagesFile: "compiler:Languages\Arabic.isl"
#endif
#if FileExists(CompilerPath + "Languages\Danish.isl")
Name: "da"; MessagesFile: "compiler:Languages\Danish.isl"
#endif
#if FileExists(CompilerPath + "Languages\German.isl")
Name: "de"; MessagesFile: "compiler:Languages\German.isl"
#endif
#if FileExists(CompilerPath + "Languages\Greek.isl")
Name: "el"; MessagesFile: "compiler:Languages\Greek.isl"
#endif
#if FileExists(CompilerPath + "Languages\Spanish.isl")
Name: "es"; MessagesFile: "compiler:Languages\Spanish.isl"
#endif
#if FileExists(CompilerPath + "Languages\Finnish.isl")
Name: "fi"; MessagesFile: "compiler:Languages\Finnish.isl"
#endif
#if FileExists(CompilerPath + "Languages\French.isl")
Name: "fr"; MessagesFile: "compiler:Languages\French.isl"
#endif
#if FileExists(CompilerPath + "Languages\Italian.isl")
Name: "it"; MessagesFile: "compiler:Languages\Italian.isl"
#endif
#if FileExists(CompilerPath + "Languages\Korean.isl")
Name: "ko"; MessagesFile: "compiler:Languages\Korean.isl"
#endif
#if FileExists(CompilerPath + "Languages\Dutch.isl")
Name: "nl"; MessagesFile: "compiler:Languages\Dutch.isl"
#endif
#if FileExists(CompilerPath + "Languages\Polish.isl")
Name: "pl"; MessagesFile: "compiler:Languages\Polish.isl"
#endif
#if FileExists(CompilerPath + "Languages\BrazilianPortuguese.isl")
Name: "ptbr"; MessagesFile: "compiler:Languages\BrazilianPortuguese.isl"
#endif
#if FileExists(CompilerPath + "Languages\Russian.isl")
Name: "ru"; MessagesFile: "compiler:Languages\Russian.isl"
#endif
#if FileExists(CompilerPath + "Languages\Slovak.isl")
Name: "sk"; MessagesFile: "compiler:Languages\Slovak.isl"
#endif
#if FileExists(CompilerPath + "Languages\Slovenian.isl")
Name: "sl"; MessagesFile: "compiler:Languages\Slovenian.isl"
#endif
#if FileExists(CompilerPath + "Languages\Swedish.isl")
Name: "sv"; MessagesFile: "compiler:Languages\Swedish.isl"
#endif

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: unchecked

[InstallDelete]
; the libraries and the Java of an earlier version (their names change with each version)
Type: filesandordirs; Name: "{app}\lib"
Type: filesandordirs; Name: "{app}\jre"

[Files]
Source: "{#SrcDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
Source: "launch.l4j.ini"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{autoprograms}\{#AppName}"; Filename: "{app}\launch.exe"; WorkingDir: "{app}"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\launch.exe"; WorkingDir: "{app}"; Tasks: desktopicon

[Run]
Filename: "{app}\launch.exe"; WorkingDir: "{app}"; Description: "{cm:LaunchProgram,{#AppName}}"; Flags: nowait postinstall skipifsilent

[UninstallDelete]
; what a one-click update of DBGL may have added there (the data in %LOCALAPPDATA%\DBGL stays)
Type: filesandordirs; Name: "{app}\lib"
Type: filesandordirs; Name: "{app}\jre"
Type: filesandordirs; Name: "{app}\docs"

[CustomMessages]
DowngradeWarning=A newer version of %1 is installed (%2).%n%nInstalling the older version %3 over it is not recommended: the newer version may already have changed your profiles and settings in a way the older one does not understand.%n%nInstall the older version anyway?
de.DowngradeWarning=Es ist bereits eine neuere Version von %1 installiert (%2).%n%nDie ältere Version %3 darüber zu installieren, wird nicht empfohlen: Die neuere Version hat Ihre Profile und Einstellungen eventuell schon so geändert, dass die ältere sie nicht mehr versteht.%n%nDie ältere Version trotzdem installieren?
UpdateInfo=Update of the installed version %1 to %2.%nProfiles, settings and games in %3 are kept.
de.UpdateInfo=Update der installierten Version %1 auf %2.%nProfile, Einstellungen und Spiele in %3 bleiben erhalten.
GameRunning=A program started from %1 is still running (%2), probably a game.%n%nSetup would close it, and what the game has not saved would be lost. Close the game, then start Setup again.
de.GameRunning=Ein aus %1 gestartetes Programm läuft noch (%2), vermutlich ein Spiel.%n%nDas Setup würde es beenden, und was das Spiel nicht gespeichert hat, ginge verloren. Bitte das Spiel beenden und das Setup dann erneut starten.

[Code]
const
  UninstallKey = 'Software\Microsoft\Windows\CurrentVersion\Uninstall\{DD5E3EB1-B99A-45C1-B2E7-6DE716B93917}_is1';

var
  Installed: String;

{ the next number of a version like 0.101.57, removed from S }
function VersionPart(var S: String): Integer;
var
  P: Integer;
begin
  P := Pos('.', S);
  if P = 0 then begin
    Result := StrToIntDef(S, 0);
    S := '';
  end else begin
    Result := StrToIntDef(Copy(S, 1, P - 1), 0);
    Delete(S, 1, P);
  end;
end;

function CompareVersions(A, B: String): Integer;
var
  X, Y: Integer;
begin
  Result := 0;
  while (Result = 0) and ((A <> '') or (B <> '')) do begin
    X := VersionPart(A);
    Y := VersionPart(B);
    if X < Y then
      Result := -1
    else if X > Y then
      Result := 1;
  end;
end;

{ '0.101.57' -> '0.101 alpha 57', numbered as tools/mkinstaller.py does (beta +200, rc +400, the release .999) }
function ShownVersion(V: String): String;
var
  I, P, N: Integer;
  Major: String;
begin
  Result := V;
  P := 0;
  for I := Length(V) downto 1 do
    if (P = 0) and (V[I] = '.') then
      P := I;
  if P = 0 then
    Exit;
  Major := Copy(V, 1, P - 1);
  N := StrToIntDef(Copy(V, P + 1, Length(V)), -1);
  if N = 999 then
    Result := Major
  else if N >= 400 then
    Result := Major + ' rc ' + IntToStr(N - 400)
  else if N >= 200 then
    Result := Major + ' beta ' + IntToStr(N - 200)
  else if N >= 0 then
    Result := Major + ' alpha ' + IntToStr(N);
end;

function InitializeSetup(): Boolean;
begin
  Result := True;
  if not RegQueryStringValue(HKCU, UninstallKey, 'DisplayVersion', Installed) then
    Installed := ''
  else if CompareVersions(Installed, '{#VerNum}') > 0 then
    Result := SuppressibleMsgBox(FmtMessage(CustomMessage('DowngradeWarning'), ['{#AppName}', ShownVersion(Installed), '{#AppVer}']),
      mbConfirmation, MB_YESNO or MB_DEFBUTTON2, IDNO) = IDYES;
end;

function UpdateReadyMemo(Space, NewLine, MemoUserInfoInfo, MemoDirInfo, MemoTypeInfo, MemoComponentsInfo, MemoGroupInfo, MemoTasksInfo: String): String;
begin
  Result := '';
  if (Installed <> '') and (CompareVersions(Installed, '{#VerNum}') < 0) then
    Result := FmtMessage(CustomMessage('UpdateInfo'), [ShownVersion(Installed), '{#AppVer}', ExpandConstant('{localappdata}\DBGL')]) + NewLine + NewLine;
  Result := Result + MemoDirInfo;
  if MemoTasksInfo <> '' then
    Result := Result + NewLine + NewLine + MemoTasksInfo;
end;

{ alpha 58: a program that runs from the folder of the installation, other than DBGL itself (its Java, its launcher) - a game
  in the DOSBox that comes with DBGL. Setup closes what uses its files, by force (CloseApplications), and a game would lose
  what it has not saved: tried, the game was ended with DBGL. '' if there is none, or if Windows does not tell. }
function RunningFromApp(): String;
var
  Locator, Services, Processes, Process: Variant;
  I, Count: Integer;
  Dir, Path, Name: String;
begin
  Result := '';
  Dir := Lowercase(AddBackslash(WizardDirValue));
  try
    Locator := CreateOleObject('WbemScripting.SWbemLocator');
    Services := Locator.ConnectServer('.', 'root\CIMV2');
    Processes := Services.ExecQuery('SELECT Name, ExecutablePath FROM Win32_Process');
    Count := Processes.Count;
    for I := 0 to Count - 1 do
    begin
      Process := Processes.ItemIndex(I);
      if not VarIsNull(Process.ExecutablePath) then
      begin
        { (into strings first: a function does not take what Windows hands back as it is) }
        Path := Process.ExecutablePath;
        Name := Process.Name;
        Path := Lowercase(Path);
        Name := Lowercase(Name);
        if (Copy(Path, 1, Length(Dir)) = Dir) and (Name <> 'javaw.exe') and (Name <> 'java.exe') and (Name <> 'launch.exe') then
        begin
          Path := Process.Name;
          Result := Path;
          Exit;
        end;
      end;
    end;
  except
    Result := '';
  end;
end;

{ before anything is closed or changed: with a game running Setup does not go on (a silent setup, as winget starts it, ends
  with exit code 7 and has changed nothing; with its pages it says why, and Back and Next try again) }
function PrepareToInstall(var NeedsRestart: Boolean): String;
var
  Running: String;
begin
  Result := '';
  Running := RunningFromApp();
  if Running <> '' then
    Result := FmtMessage(CustomMessage('GameRunning'), ['{#AppName}', Running]);
end;
