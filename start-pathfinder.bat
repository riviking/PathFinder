@echo off
setlocal
set "ROOT_DIR=%~dp0"
if "%ROOT_DIR:~-1%"=="\" set "ROOT_DIR=%ROOT_DIR:~0,-1%"

rem Set these to the actual ports your 3 Spring Boot services listen on
set "USER_PORT=8081"
set "INTERN_PORT=8082"
set "CHAT_PORT=8083"

echo Starting backend services from "%ROOT_DIR%"...

if exist "%ROOT_DIR%\services\user-service\mvnw.cmd" (
  start "PathFinder - user-service" cmd /k "cd /d ""%ROOT_DIR%\services\user-service"" && .\mvnw.cmd spring-boot:run"
) else (
  echo [WARN] Missing mvnw.cmd in "%ROOT_DIR%\services\user-service"
)

if exist "%ROOT_DIR%\services\intern-service\mvnw.cmd" (
  start "PathFinder - intern-service" cmd /k "cd /d ""%ROOT_DIR%\services\intern-service"" && .\mvnw.cmd spring-boot:run"
) else (
  echo [WARN] Missing mvnw.cmd in "%ROOT_DIR%\services\intern-service"
)

if exist "%ROOT_DIR%\services\chat-service\mvnw.cmd" (
  start "PathFinder - chat-service" cmd /k "cd /d ""%ROOT_DIR%\services\chat-service"" && .\mvnw.cmd spring-boot:run"
) else (
  echo [WARN] Missing mvnw.cmd in "%ROOT_DIR%\services\chat-service"
)

echo Waiting for ports %USER_PORT%, %INTERN_PORT%, %CHAT_PORT% (max 120s per port)...
powershell -NoProfile -Command ^
  "$ports = @(%USER_PORT%, %INTERN_PORT%, %CHAT_PORT%);" ^
  "foreach ($p in $ports) {" ^
  "  $sw = [System.Diagnostics.Stopwatch]::StartNew();" ^
  "  $open = $false;" ^
  "  while ($sw.Elapsed.TotalSeconds -lt 120) {" ^
  "    $client = New-Object System.Net.Sockets.TcpClient;" ^
  "    try { $iar = $client.BeginConnect('127.0.0.1', $p, $null, $null); if ($iar.AsyncWaitHandle.WaitOne(500)) { $client.EndConnect($iar); $open = $true; break } } catch {} finally { $client.Close() }" ^
  "    Start-Sleep -Seconds 2;" ^
  "  }" ^
  "  if ($open) { Write-Host ('[READY] Port ' + $p) } else { Write-Warning ('[TIMEOUT] Port ' + $p + ' did not open in 120s; continuing anyway.') }" ^
  "}"

echo Launching frontend...
if exist "%ROOT_DIR%\frontend\package.json" (
  start "PathFinder - frontend" cmd /k "cd /d ""%ROOT_DIR%\frontend"" && npm.cmd run dev"
) else (
  echo [WARN] Missing package.json in "%ROOT_DIR%\frontend"
)

echo Done.
endlocal