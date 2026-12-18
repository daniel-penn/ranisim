Option Explicit

Dim fso, shell, appDir, jarPath, javawPath, argStr, i
Set fso = CreateObject("Scripting.FileSystemObject")
Set shell = CreateObject("WScript.Shell")

appDir = fso.GetParentFolderName(WScript.ScriptFullName)
jarPath = fso.BuildPath(appDir, "ranisim-2.7.1.jar")

If Not fso.FileExists(jarPath) Then
    MsgBox "Ranisim JAR was not found at:" & vbCrLf & jarPath, vbCritical, "Ranisim"
    WScript.Quit 1
End If

Function FindJavaw()
    Dim envHome, candidate, regKeys, k, ver, subKeys, pathVal, p
    On Error Resume Next

    envHome = shell.ExpandEnvironmentStrings("%JAVA_HOME%")
    If envHome <> "" And envHome <> "%JAVA_HOME%" Then
        candidate = fso.BuildPath(envHome, "bin\javaw.exe")
        If fso.FileExists(candidate) Then
            FindJavaw = candidate
            Exit Function
        End If
    End If

    regKeys = Array( _
        "HKLM\SOFTWARE\JavaSoft\Java Runtime Environment\", _
        "HKLM\SOFTWARE\JavaSoft\JRE\", _
        "HKLM\SOFTWARE\JavaSoft\JDK\", _
        "HKLM\SOFTWARE\WOW6432Node\JavaSoft\Java Runtime Environment\", _
        "HKLM\SOFTWARE\WOW6432Node\JavaSoft\JDK\" _
    )
    For Each k In regKeys
        ver = ""
        Err.Clear
        ver = shell.RegRead(k & "CurrentVersion")
        If Err.Number = 0 And ver <> "" Then
            Err.Clear
            pathVal = shell.RegRead(k & ver & "\JavaHome")
            If Err.Number = 0 And pathVal <> "" Then
                candidate = fso.BuildPath(pathVal, "bin\javaw.exe")
                If fso.FileExists(candidate) Then
                    FindJavaw = candidate
                    Exit Function
                End If
            End If
        End If
    Next

    pathVal = shell.ExpandEnvironmentStrings("%PATH%")
    For Each p In Split(pathVal, ";")
        If Trim(p) <> "" Then
            candidate = fso.BuildPath(Trim(p), "javaw.exe")
            If fso.FileExists(candidate) Then
                FindJavaw = candidate
                Exit Function
            End If
        End If
    Next

    FindJavaw = ""
End Function

javawPath = FindJavaw()
If javawPath = "" Then
    MsgBox "Java Runtime Environment 8 or newer was not found." & vbCrLf & vbCrLf & _
           "Please install Java 8+ (for example Eclipse Temurin) or set JAVA_HOME, then launch Ranisim again.", _
           vbExclamation, "Ranisim - Java Required"
    WScript.Quit 1
End If

argStr = ""
For i = 0 To WScript.Arguments.Count - 1
    argStr = argStr & " """ & WScript.Arguments(i) & """"
Next

shell.Run """" & javawPath & """ -jar """ & jarPath & """" & argStr, 1, False
