# Compose a single portable schema script from the versioned migration files.
param([switch]$Check)
$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$folder = Join-Path $repo 'backend/src/main/resources/db/migration'
$output = Join-Path $repo 'database/qinghe_library.sql'
$text = @(
    '-- Single schema for H2 2.3 (PostgreSQL mode, DATABASE_TO_LOWER=TRUE) and PostgreSQL 17.'
    '-- Built by scripts/schema.ps1. Use an empty database for inspection only.'
    '-- The application uses Flyway automatically. Do not run this over an existing installation.'
    'CREATE SCHEMA IF NOT EXISTS qinghe_library;'
    "SET SCHEMA 'qinghe_library';"
)
$files = Get-ChildItem -LiteralPath $folder -File -Filter 'V*__*.sql' | Sort-Object { [int]($_.Name.Split('_')[0].Substring(1)) }
foreach ($file in $files) {
    $text += @('', ('-- ' + $file.Name), [IO.File]::ReadAllText($file.FullName).TrimEnd().Replace("`r`n","`n"))
}
$sql = ($text -join "`n") + "`n"
if ($Check) {
    if ([IO.File]::ReadAllText($output).Replace("`r`n","`n") -cne $sql) { throw 'Rebuild database/qinghe_library.sql using scripts/schema.ps1' }
} else {
    [IO.File]::WriteAllText($output, $sql, [Text.UTF8Encoding]::new($false))
}
Write-Host $output
