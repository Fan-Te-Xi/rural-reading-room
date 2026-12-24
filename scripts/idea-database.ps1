# Add this project's local demo database only. Never replace an existing IDEA data source.
$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
$idea = Join-Path $repo '.idea'
if (!(Test-Path -LiteralPath $idea)) { New-Item -ItemType Directory -Path $idea | Out-Null }
$db = (Join-Path $repo 'backend/data/qinghe').Replace('\','/')
$url = "jdbc:h2:file:$db;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;AUTO_SERVER=TRUE;IFEXISTS=TRUE;SCHEMA=qinghe_library;USER=sa"
$target = Join-Path $idea 'dataSources.xml'
if (Test-Path -LiteralPath $target) {
    Write-Host 'Existing IDEA data sources were left unchanged. Use the H2 URL below if needed.'
} else {
    $jdbc = [System.Security.SecurityElement]::Escape($url)
    $source = @'
<?xml version="1.0" encoding="UTF-8"?>
<project version="4">
  <component name="DataSourceManagerImpl" format="xml" multifile-model="true">
    <data-source source="LOCAL" name="qinghe_library" uuid="91636fdc-20ed-4ae4-a2d7-9c763fee00e3">
      <driver-ref>h2.unified</driver-ref>
      <synchronize>true</synchronize>
      <jdbc-driver>org.h2.Driver</jdbc-driver>
      <jdbc-url>JDBC_URL</jdbc-url>
      <working-dir>$ProjectFileDir$</working-dir>
    </data-source>
  </component>
</project>
'@
    [IO.File]::WriteAllText($target,$source.Replace('JDBC_URL',$jdbc),[Text.UTF8Encoding]::new($false))
    Write-Host 'Added qinghe_library to the local IDEA project. Start the backend before viewing tables.'
}
Write-Host $url
