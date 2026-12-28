# 将已构建的后端和前端打包到新目录。只分发程序，不打包本地数据库和个人配置。
param([Parameter(Mandatory=$true)][string]$Destination)
$ErrorActionPreference='Stop'
$repo=Split-Path -Parent $PSScriptRoot
$target=[System.IO.Path]::GetFullPath($Destination)
if (Test-Path -LiteralPath $target) {throw 'Choose a new folder to keep any existing data safe.'}
$jar=Join-Path $repo 'backend\target\reading-room-1.0.0.jar'
$web=Join-Path $repo 'frontend\dist'
if (!(Test-Path -LiteralPath $jar) -or !(Test-Path -LiteralPath "$web\index.html")) {throw 'Build the backend and frontend first.'}
New-Item -ItemType Directory -Path $target | Out-Null
Copy-Item -LiteralPath $jar -Destination "$target\reading-room.jar"
Copy-Item -LiteralPath $web -Destination "$target\web" -Recurse
Get-ChildItem -LiteralPath "$repo\packaging" -File | Copy-Item -Destination $target
Compress-Archive -Path "$target\*" -DestinationPath "$target.zip"
Write-Host "$target.zip"
