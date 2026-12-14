@echo off
setlocal EnableDelayedExpansion
cd /d "%~dp0"

echo === Symbiote Mod (1.20.1 Forge) Derleyici ===
echo.

set "USE_PORTABLE_JDK=1"
for /f "tokens=3" %%v in ('java -version 2^>^&1 ^| findstr /i "version"') do (
  set "JVER=%%~v"
  if "!JVER:~0,3!"=="17." set "USE_PORTABLE_JDK=0"
)

if "!USE_PORTABLE_JDK!"=="1" (
  if not exist ".gradle-portable\jdk-17\bin\java.exe" (
    echo Java 17 bulunamadi veya farkli bir surum kurulu. Portable JDK 17 indiriliyor...
    powershell -NoProfile -Command "$ErrorActionPreference='Stop'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; New-Item -ItemType Directory -Force -Path '.gradle-portable' | Out-Null; Remove-Item '.gradle-portable\jdk17-tmp','.gradle-portable\jdk-17' -Recurse -Force -ErrorAction SilentlyContinue; Invoke-WebRequest -Uri 'https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse' -OutFile '.gradle-portable\jdk17.zip'; Expand-Archive -Path '.gradle-portable\jdk17.zip' -DestinationPath '.gradle-portable\jdk17-tmp' -Force; $dir = Get-ChildItem '.gradle-portable\jdk17-tmp' | Select-Object -First 1; Move-Item -Path $dir.FullName -Destination '.gradle-portable\jdk-17' -Force; Remove-Item '.gradle-portable\jdk17.zip','.gradle-portable\jdk17-tmp' -Recurse -Force"
    if errorlevel 1 (
      echo [HATA] Portable JDK 17 indirilemedi. Internet baglantinizi kontrol edin.
      pause
      exit /b 1
    )
  )
  set "JAVA_HOME=%~dp0.gradle-portable\jdk-17"
  set "PATH=%~dp0.gradle-portable\jdk-17\bin;!PATH!"
)

set "GRADLE_CMD=gradle"
where gradle >nul 2>nul
if errorlevel 1 (
  if not exist ".gradle-portable\gradle-8.5\bin\gradle.bat" (
    echo Gradle 8.5 indiriliyor...
    powershell -NoProfile -Command "$ErrorActionPreference='Stop'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; New-Item -ItemType Directory -Force -Path '.gradle-portable' | Out-Null; Invoke-WebRequest -Uri 'https://services.gradle.org/distributions/gradle-8.5-bin.zip' -OutFile '.gradle-portable\gradle.zip'; Expand-Archive -Path '.gradle-portable\gradle.zip' -DestinationPath '.gradle-portable' -Force; Remove-Item '.gradle-portable\gradle.zip'"
    if errorlevel 1 (
      echo [HATA] Gradle 8.5 indirilemedi.
      pause
      exit /b 1
    )
  )
  set "GRADLE_CMD=%~dp0.gradle-portable\gradle-8.5\bin\gradle.bat"
)

echo Mod derleniyor (ilk seferde Forge ve GeckoLib indirilecegi icin 2-4 dk surebilir)...
call "%GRADLE_CMD%" build --no-daemon --stacktrace
if errorlevel 1 (
  echo.
  echo [HATA] Derleme basarisiz oldu. Yukaridaki hata mesajini paylasabilirsiniz.
  pause
  exit /b 1
)

if not exist "cikti" mkdir "cikti"
copy /Y "build\libs\*.jar" "cikti\" >nul

echo.
echo [BASARILI] Mod .jar dosyasi "cikti" klasorune olusturuldu!
echo Bu .jar dosyasini GeckoLib 4.4.9 ile birlikte .minecraft\mods klasorune atabilirsiniz.
explorer "cikti"
pause
