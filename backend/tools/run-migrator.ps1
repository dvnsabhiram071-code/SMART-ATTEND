param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$MigratorArgs
)

$ErrorActionPreference = "Stop"

$h2Jar = Get-ChildItem "$env:USERPROFILE\.m2\repository\com\h2database\h2" -Recurse -Filter "h2-*.jar" |
    Where-Object { $_.Name -notmatch "sources|javadoc" } |
    Select-Object -First 1 -ExpandProperty FullName

$mysqlJar = Get-ChildItem "$env:USERPROFILE\.m2\repository\com\mysql\mysql-connector-j" -Recurse -Filter "mysql-connector-j-*.jar" |
    Where-Object { $_.Name -notmatch "sources|javadoc" } |
    Select-Object -First 1 -ExpandProperty FullName

if (-not $h2Jar -or -not $mysqlJar) {
    throw "Required H2 or MySQL Connector/J jar not found in Maven local repository (~/.m2). Run 'mvn dependency:resolve' in backend/ first."
}

$javaExe = "C:\Users\ASUS\.jdks\jdk-21.0.13.1+2\bin\java.exe"
if (-not (Test-Path $javaExe)) {
    $javaExe = "java"
}

if (-not $MigratorArgs -or $MigratorArgs.Count -eq 0) {
    $MigratorArgs = @("--check")
}

& $javaExe -cp "$h2Jar;$mysqlJar" "backend/tools/H2ToMySqlMigrator.java" @MigratorArgs
exit $LASTEXITCODE
