!define PRODUCT_NAME "Ranisim"
!ifndef PRODUCT_VERSION
  !define PRODUCT_VERSION "1.0.0"
!endif
!define PRODUCT_PUBLISHER "Ranisim Contributors"
!define PRODUCT_URL "https://github.com/daniel-penn/ranisim"
!define UNINSTALL_KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\${PRODUCT_NAME}"
!define PROGID "Ranisim.Circuit"

Unicode true
SetCompressor /SOLID lzma
ManifestDPIAware true

!include "MUI2.nsh"
!include "x64.nsh"
!include "FileFunc.nsh"

Name "${PRODUCT_NAME} ${PRODUCT_VERSION}"
!ifndef OUT_FILE
  !define OUT_FILE "Ranisim-Setup.exe"
!endif
OutFile "${OUT_FILE}"
InstallDir "$PROGRAMFILES\${PRODUCT_NAME}"
InstallDirRegKey HKLM "Software\${PRODUCT_NAME}" "InstallDir"
RequestExecutionLevel admin

!define MUI_ABORTWARNING
!define MUI_ICON "logisim.ico"
!define MUI_UNICON "logisim.ico"
!define MUI_WELCOMEFINISHPAGE_BITMAP "wizard.bmp"
!define MUI_UNWELCOMEFINISHPAGE_BITMAP "wizard.bmp"

ReserveFile "welcome-header.bmp"

!define MUI_WELCOMEPAGE_TEXT "Setup will guide you through the installation of ${PRODUCT_NAME} ${PRODUCT_VERSION}.$\r$\n$\r$\nClick Next to continue."
!define MUI_PAGE_CUSTOMFUNCTION_SHOW WelcomeShow
!define MUI_PAGE_CUSTOMFUNCTION_LEAVE WelcomeLeave
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_LICENSE "COPYING.TXT"
!insertmacro MUI_PAGE_COMPONENTS
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!define MUI_FINISHPAGE_RUN "$SYSDIR\wscript.exe"
!define MUI_FINISHPAGE_RUN_PARAMETERS '$\"$INSTDIR\ranisim-launcher.vbs$\"'
!define MUI_FINISHPAGE_RUN_TEXT "Launch ${PRODUCT_NAME} ${PRODUCT_VERSION}"
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

!insertmacro MUI_LANGUAGE "English"

Var JavaFound
Var WelcomeHeader
Var WelcomeHeaderImage

Function CheckJavaRuntime
  StrCpy $JavaFound "0"
  ReadEnvStr $0 "JAVA_HOME"
  ${If} $0 != ""
    ${If} ${FileExists} "$0\bin\javaw.exe"
      StrCpy $JavaFound "1"
      Return
    ${EndIf}
  ${EndIf}

  ${If} ${RunningX64}
    SetRegView 64
    Call CheckJavaRegistryKeys
    ${If} $JavaFound == "1"
      Return
    ${EndIf}
  ${EndIf}

  SetRegView 32
  Call CheckJavaRegistryKeys
  ${If} ${RunningX64}
    SetRegView 64
  ${EndIf}
  ${If} $JavaFound == "1"
    Return
  ${EndIf}

  SearchPath $0 "javaw.exe"
  ${If} $0 != ""
    StrCpy $JavaFound "1"
  ${EndIf}
FunctionEnd

Function CheckJavaRegistryKeys
  ReadRegStr $0 HKLM "SOFTWARE\JavaSoft\Java Runtime Environment" "CurrentVersion"
  ${If} $0 != ""
    StrCpy $JavaFound "1"
    Return
  ${EndIf}
  ReadRegStr $0 HKLM "SOFTWARE\JavaSoft\JRE" "CurrentVersion"
  ${If} $0 != ""
    StrCpy $JavaFound "1"
    Return
  ${EndIf}
  ReadRegStr $0 HKLM "SOFTWARE\JavaSoft\JDK" "CurrentVersion"
  ${If} $0 != ""
    StrCpy $JavaFound "1"
    Return
  ${EndIf}
  EnumRegKey $0 HKLM "SOFTWARE\Eclipse Adoptium\JRE" 0
  ${If} $0 != ""
    StrCpy $JavaFound "1"
    Return
  ${EndIf}
  EnumRegKey $0 HKLM "SOFTWARE\Eclipse Adoptium\JDK" 0
  ${If} $0 != ""
    StrCpy $JavaFound "1"
    Return
  ${EndIf}
FunctionEnd

Function .onInit
  InitPluginsDir
  File "/oname=$PLUGINSDIR\welcome-header.bmp" "welcome-header.bmp"
  ${If} ${RunningX64}
    SetRegView 64
    ReadRegStr $0 HKLM "Software\${PRODUCT_NAME}" "InstallDir"
    ${If} $0 != ""
      StrCpy $INSTDIR "$0"
    ${ElseIf} $INSTDIR == "$PROGRAMFILES\${PRODUCT_NAME}"
      StrCpy $INSTDIR "$PROGRAMFILES64\${PRODUCT_NAME}"
    ${EndIf}
  ${EndIf}
  Call CheckJavaRuntime
  ${If} $JavaFound == "0"
    MessageBox MB_ICONINFORMATION|MB_OKCANCEL \
      "${PRODUCT_NAME} ${PRODUCT_VERSION} requires a Java Runtime Environment (Java 8 or newer) to run.$\r$\n$\r$\nNone was detected automatically. You can install Java 8+ (for example Eclipse Temurin) before or after setup.$\r$\n$\r$\nClick OK to continue installation, or Cancel to exit." \
      /SD IDOK IDOK continue_setup
    Abort
  continue_setup:
  ${EndIf}
FunctionEnd

Function WelcomeShow
  ${NSD_CreateBitmap} 120u 84u 180u 100u ""
  Pop $WelcomeHeader
  ${NSD_SetStretchedImage} $WelcomeHeader "$PLUGINSDIR\welcome-header.bmp" $WelcomeHeaderImage
  ; Keep the Welcome text label behind the header bitmap so repaints never clip it.
  System::Call 'user32::SetWindowPos(p $mui.WelcomePage.Text, p 1, i 0, i 0, i 0, i 0, i 0x0013)'
  System::Call 'user32::SetWindowPos(p $WelcomeHeader, p 0, i 0, i 0, i 0, i 0, i 0x0013)'
FunctionEnd

Function WelcomeLeave
  ${NSD_FreeImage} $WelcomeHeaderImage
FunctionEnd

Section "${PRODUCT_NAME} ${PRODUCT_VERSION} (Required)" SecCore
  SectionIn RO
  SetOutPath "$INSTDIR"

  File "ranisim.jar"
  File "logisim.ico"
  File "ranisim-launcher.vbs"
  File "ranisim.cmd"
  File "COPYING.TXT"
  File "README.md"
  File "CHANGELOG.md"

  WriteUninstaller "$INSTDIR\Uninstall.exe"

  SetShellVarContext all
  CreateDirectory "$SMPROGRAMS\${PRODUCT_NAME}"
  CreateShortCut "$SMPROGRAMS\${PRODUCT_NAME}\${PRODUCT_NAME}.lnk" \
    "$SYSDIR\wscript.exe" '"$INSTDIR\ranisim-launcher.vbs"' "$INSTDIR\logisim.ico" 0
  CreateShortCut "$SMPROGRAMS\${PRODUCT_NAME}\Uninstall ${PRODUCT_NAME}.lnk" \
    "$INSTDIR\Uninstall.exe" "" "$INSTDIR\Uninstall.exe" 0

  WriteRegStr HKLM "Software\${PRODUCT_NAME}" "InstallDir" "$INSTDIR"
  WriteRegStr HKLM "${UNINSTALL_KEY}" "DisplayName" "${PRODUCT_NAME} ${PRODUCT_VERSION}"
  WriteRegStr HKLM "${UNINSTALL_KEY}" "DisplayVersion" "${PRODUCT_VERSION}"
  WriteRegStr HKLM "${UNINSTALL_KEY}" "Publisher" "${PRODUCT_PUBLISHER}"
  WriteRegStr HKLM "${UNINSTALL_KEY}" "URLInfoAbout" "${PRODUCT_URL}"
  WriteRegStr HKLM "${UNINSTALL_KEY}" "DisplayIcon" "$INSTDIR\logisim.ico"
  WriteRegStr HKLM "${UNINSTALL_KEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegStr HKLM "${UNINSTALL_KEY}" "QuietUninstallString" '"$INSTDIR\Uninstall.exe" /S'
  WriteRegDWORD HKLM "${UNINSTALL_KEY}" "NoModify" 1
  WriteRegDWORD HKLM "${UNINSTALL_KEY}" "NoRepair" 1

  ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
  IntFmt $0 "0x%08X" $0
  WriteRegDWORD HKLM "${UNINSTALL_KEY}" "EstimatedSize" "$0"
SectionEnd

Section "Desktop Shortcut" SecDesktop
  SetShellVarContext all
  CreateShortCut "$DESKTOP\${PRODUCT_NAME}.lnk" \
    "$SYSDIR\wscript.exe" '"$INSTDIR\ranisim-launcher.vbs"' "$INSTDIR\logisim.ico" 0
SectionEnd

Section /o "Associate .circ files" SecAssoc
  ReadRegStr $0 HKCR ".circ" ""
  ${If} $0 != "${PROGID}"
    WriteRegStr HKLM "Software\${PRODUCT_NAME}" "PreviousCirc" "$0"
  ${EndIf}
  WriteRegStr HKCR ".circ" "" "${PROGID}"
  WriteRegStr HKCR "${PROGID}" "" "Ranisim Circuit File"
  WriteRegStr HKCR "${PROGID}\DefaultIcon" "" "$INSTDIR\logisim.ico,0"
  WriteRegStr HKCR "${PROGID}\shell\open\command" "" \
    '"$SYSDIR\wscript.exe" "$INSTDIR\ranisim-launcher.vbs" "%1"'
  System::Call 'shell32.dll::SHChangeNotify(i 0x08000000, i 0, i 0, i 0)'
SectionEnd

LangString DESC_SecCore ${LANG_ENGLISH} "Install Ranisim ${PRODUCT_VERSION}, launcher, icon, license, and Start Menu shortcuts."
LangString DESC_SecDesktop ${LANG_ENGLISH} "Create a Desktop shortcut for Ranisim."
LangString DESC_SecAssoc ${LANG_ENGLISH} "Open .circ circuit files with Ranisim."

!insertmacro MUI_FUNCTION_DESCRIPTION_BEGIN
  !insertmacro MUI_DESCRIPTION_TEXT ${SecCore} $(DESC_SecCore)
  !insertmacro MUI_DESCRIPTION_TEXT ${SecDesktop} $(DESC_SecDesktop)
  !insertmacro MUI_DESCRIPTION_TEXT ${SecAssoc} $(DESC_SecAssoc)
!insertmacro MUI_FUNCTION_DESCRIPTION_END

Section "Uninstall"
  ${If} ${RunningX64}
    SetRegView 64
  ${EndIf}
  SetShellVarContext all

  Delete "$DESKTOP\${PRODUCT_NAME}.lnk"
  Delete "$SMPROGRAMS\${PRODUCT_NAME}\${PRODUCT_NAME}.lnk"
  Delete "$SMPROGRAMS\${PRODUCT_NAME}\Uninstall ${PRODUCT_NAME}.lnk"
  RMDir "$SMPROGRAMS\${PRODUCT_NAME}"

  ReadRegStr $0 HKCR ".circ" ""
  ${If} $0 == "${PROGID}"
    ReadRegStr $0 HKLM "Software\${PRODUCT_NAME}" "PreviousCirc"
    ${If} $0 == ""
      DeleteRegValue HKCR ".circ" ""
      DeleteRegKey /ifempty HKCR ".circ"
    ${Else}
      WriteRegStr HKCR ".circ" "" "$0"
    ${EndIf}
  ${EndIf}
  DeleteRegKey HKCR "${PROGID}"
  System::Call 'shell32.dll::SHChangeNotify(i 0x08000000, i 0, i 0, i 0)'

  Delete "$INSTDIR\ranisim.jar"
  Delete "$INSTDIR\logisim.ico"
  Delete "$INSTDIR\ranisim-launcher.vbs"
  Delete "$INSTDIR\ranisim.cmd"
  Delete "$INSTDIR\COPYING.TXT"
  Delete "$INSTDIR\README.md"
  Delete "$INSTDIR\CHANGELOG.md"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir "$INSTDIR"

  DeleteRegKey HKLM "${UNINSTALL_KEY}"
  DeleteRegKey HKLM "Software\${PRODUCT_NAME}"
SectionEnd
