; alpha 57: the Windows installer of the DBGL Extended Edition (Inno Setup 6), built by tools/mkinstaller.py in the workflow
; "Release packages" from the files of the -windows.zip (with its Java). Installs for the current user only (no admin
; needed, the program folder stays writable for the one-click update), into %LOCALAPPDATA%\Programs\DBGL Extended Edition.
; The data (database, profiles, captures, settings) is kept in %LOCALAPPDATA%\DBGL (launch.l4j.ini beside launch.exe) and
; stays there when DBGL is uninstalled. The same installer is used by winget (InstallerType inno, Scope user).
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
