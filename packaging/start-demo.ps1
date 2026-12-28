param([ValidateRange(1024,65535)][int]$Port=18088,[switch]$NoBrowser,[switch]$Check)
$ErrorActionPreference='Stop'
Set-Location -LiteralPath $PSScriptRoot
$jar=Join-Path $PSScriptRoot 'reading-room.jar'
if (!(Test-Path -LiteralPath $jar) -or !(Test-Path -LiteralPath 'web/index.html')) {
    throw 'Extract the entire demo archive first. The JAR and web folders must be next to this file.'
}
# 优先查找已安装的 JDK 17 或更高版本，不修改系统默认的 Java 设置。
$locations=@("$env:JAVA_HOME\bin\java.exe",'D:\Java\jdk17\bin\java.exe')
foreach($base in @("$env:ProgramFiles\Java","$env:ProgramFiles\Eclipse Adoptium","$env:ProgramFiles\Microsoft","$env:USERPROFILE\.jdks")) {
    if (Test-Path -LiteralPath $base) {
        Get-ChildItem -LiteralPath $base -Directory -ErrorAction SilentlyContinue | ForEach-Object {
            $locations+=Join-Path $_.FullName 'bin\java.exe'
        }
    }
}
$locations+=@(Get-Command java.exe -All -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source)
$java=$null
foreach ($candidate in $locations) {
    if (!$candidate -or !(Test-Path -LiteralPath $candidate)) { continue }
    $release=Join-Path (Split-Path (Split-Path $candidate)) 'release'
    if (Test-Path -LiteralPath $release) {
        $version=Get-Content -LiteralPath $release | Where-Object { $_ -match '^JAVA_VERSION=' } | Select-Object -First 1
        if ($version -match 'JAVA_VERSION="(\d+)' -and [int]$Matches[1] -ge 17) {$java=$candidate; break}
    } elseif ((Get-Item -LiteralPath $candidate).VersionInfo.ProductMajorPart -ge 17) { $java=$candidate; break }
}
if (!$java) { throw 'Java 17 or later is required. Install JDK 17 or 21 and set JAVA_HOME.' }
$url="http://127.0.0.1:$Port/"
Write-Host "Java: $java"
Write-Host "Library URL: $url"
if ($Check) { exit 0 }
# 如端口已被占用，只复用能识别为本书屋的演示服务，避免启动第二个数据库进程。
$listener=[System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback,$Port)
try { $listener.Start() } catch {
    $found=$false
    try {
        $running=Invoke-RestMethod -Uri ($url+'api/auth/session') -TimeoutSec 3
        $found=($running.data.demo -eq $true -and $running.data.roomName -and $running.data.token)
    } catch {}
    if ($found) {
        if (!$NoBrowser) { Start-Process -FilePath $url }
        Write-Host 'The demo is already running.'
        exit 0
    }
    throw "Port $Port is in use. Run start-demo.cmd -Port 18090 to choose another free port."
} finally { $listener.Stop() }
# 演示数据保存在解压目录的 data 文件夹。与 IDEA 工程的演示库相互独立。
$env:ROOM_DEMO='true'
$env:SERVER_PORT="$Port"
$env:BIND_ADDRESS='127.0.0.1'
$env:COOKIE_SECURE='false'
$env:DB_URL='jdbc:h2:file:./data/qinghe;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;INIT=CREATE SCHEMA IF NOT EXISTS qinghe_library\;SET SCHEMA qinghe_library'
$env:DB_USER='sa'
$env:DB_PASSWORD=''
$env:ROOM_ZONE='Asia/Shanghai'
Write-Host 'Keep this window open. Press Ctrl+C to stop the library.'
if (!$NoBrowser) {
    $opener=Start-Job -ArgumentList $url -ScriptBlock {
        param($u)
        for ($i=0; $i -lt 75; $i++) {
            try {
                $state=Invoke-RestMethod -Uri ($u+'api/health') -TimeoutSec 2
                if ($state.data.status -eq 'UP') { Start-Process -FilePath $u; break }
            } catch {}
            Start-Sleep -Milliseconds 800
        }
    }
}
& $java '-Dfile.encoding=UTF-8' '-Xmx384m' '-jar' $jar '--spring.web.resources.static-locations=file:./web/'
exit $LASTEXITCODE
