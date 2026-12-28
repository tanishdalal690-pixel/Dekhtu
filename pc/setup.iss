[Setup]
AppId=Dekhopur.PC
AppName=Dekhopur
AppVersion=1.1.0
DefaultDirName={localappdata}\Programs\Dekhopur
PrivilegesRequired=lowest
CloseApplications=yes
RestartApplications=no
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
OutputBaseFilename=Dekhopur-Setup
Compression=lzma/fast
SolidCompression=yes
WizardStyle=modern
UninstallDisplayIcon={app}\Dekhopur.exe
[Files]
Source: "out\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
[Icons]
Name: "{userprograms}\Dekhopur"; Filename: "{app}\Dekhopur.exe"
Name: "{userdesktop}\Dekhopur"; Filename: "{app}\Dekhopur.exe"
[Run]
Filename: "{app}\Dekhopur.exe"; Description: "Launch Dekhopur"; Flags: postinstall nowait skipifsilent
