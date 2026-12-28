@echo off
setlocal
for /f "usebackq delims=" %%i in (`"%ProgramFiles(x86)%\Microsoft Visual Studio\Installer\vswhere.exe" -latest -products * -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath`) do set "VS=%%i"
if not defined VS exit /b 1
call "%VS%\Common7\Tools\VsDevCmd.bat" -arch=x86 -host_arch=x64
if errorlevel 1 exit /b 1
cl /nologo /c /O1 /GS- /GR- /W4 /WX Launcher.cpp
if errorlevel 1 exit /b 1
rc /nologo Launcher.rc
if errorlevel 1 exit /b 1
link /nologo /NODEFAULTLIB /ENTRY:Entry /MACHINE:X86 /SUBSYSTEM:WINDOWS,6.01 /OSVERSION:6.01 /DYNAMICBASE /NXCOMPAT /MANIFEST:NO /OUT:Dekhopur-Compatibility.exe Launcher.obj Launcher.res kernel32.lib user32.lib shell32.lib
if errorlevel 1 exit /b 1
dumpbin /headers /imports Dekhopur-Compatibility.exe
