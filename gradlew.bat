@rem Gradle launcher that uses the JDK, Android SDK and Gradle shipped with Unity.
@rem Everything the build writes (Gradle cache, Android user home, temp files) stays inside .cache\ of this project.
@echo off
setlocal

set "PROJECT_DIR=%~dp0"
if "%PROJECT_DIR:~-1%"=="\" set "PROJECT_DIR=%PROJECT_DIR:~0,-1%"

rem --- Read UNITY_ANDROID_PLAYER from local.env (machine-specific, not committed) ---
if not exist "%PROJECT_DIR%\local.env" (
    echo ERROR: %PROJECT_DIR%\local.env not found.
    echo Copy local.env.example to local.env and set UNITY_ANDROID_PLAYER to
    echo ^<Unity Editor^>\Editor\Data\PlaybackEngines\AndroidPlayer
    exit /b 1
)
for /f "usebackq eol=# tokens=1,* delims==" %%a in ("%PROJECT_DIR%\local.env") do set "%%a=%%b"

if not defined UNITY_ANDROID_PLAYER (
    echo ERROR: UNITY_ANDROID_PLAYER is not set in local.env
    exit /b 1
)
if not exist "%UNITY_ANDROID_PLAYER%\OpenJDK\bin\java.exe" (
    echo ERROR: JDK not found at "%UNITY_ANDROID_PLAYER%\OpenJDK"
    exit /b 1
)

set "JAVA_HOME=%UNITY_ANDROID_PLAYER%\OpenJDK"
set "ANDROID_HOME=%UNITY_ANDROID_PLAYER%\SDK"
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
set "ANDROID_NDK_HOME=%UNITY_ANDROID_PLAYER%\NDK"
set "GRADLE_LIB=%UNITY_ANDROID_PLAYER%\Tools\gradle\lib"

set "GRADLE_MAIN_JAR="
for %%f in ("%GRADLE_LIB%\gradle-gradle-cli-main-*.jar") do set "GRADLE_MAIN_JAR=%%f"
if not defined GRADLE_MAIN_JAR (
    echo ERROR: Gradle not found in "%GRADLE_LIB%"
    exit /b 1
)

rem --- Keep every cache/state directory inside the project ---
set "CACHE_DIR=%PROJECT_DIR%\.cache"
set "GRADLE_USER_HOME=%CACHE_DIR%\gradle"
set "ANDROID_USER_HOME=%CACHE_DIR%\android"
set "TEMP=%CACHE_DIR%\tmp"
set "TMP=%TEMP%"
for %%d in ("%GRADLE_USER_HOME%" "%ANDROID_USER_HOME%" "%TEMP%" "%CACHE_DIR%\home") do if not exist "%%~d" mkdir "%%~d"

set "JVM_DIRS=-Djava.io.tmpdir=%TEMP% -Duser.home=%CACHE_DIR%\home"
set "GRADLE_OPTS=%JVM_DIRS% %GRADLE_OPTS%"

"%JAVA_HOME%\bin\java.exe" %GRADLE_OPTS% -Dorg.gradle.appname=gradlew -classpath "%GRADLE_MAIN_JAR%" org.gradle.launcher.GradleMain "-Dorg.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8 %JVM_DIRS%" %*
exit /b %ERRORLEVEL%
