$repoRoot = Split-Path -Parent $PSScriptRoot
$jarPath = Join-Path $repoRoot "codearena-cli\target\codearena-cli.jar"

if (-not (Test-Path -LiteralPath $jarPath)) {
    Write-Host "[ERROR] CLI JAR not found at $jarPath" -ForegroundColor Red
    Write-Host "Build it first with: .\mvnw.cmd -pl codearena-cli package -DskipTests"
    exit 1
}

$javaExe = $null
if ($env:JAVA_HOME) {
    $candidate = Join-Path $env:JAVA_HOME "bin\java.exe"
    if (Test-Path -LiteralPath $candidate) {
        $javaExe = $candidate
    }
}

if (-not $javaExe) {
    $onPath = Get-Command java -ErrorAction SilentlyContinue
    if ($onPath) {
        $javaExe = $onPath.Source
    }
}

if (-not $javaExe) {
    Write-Host "[ERROR] Java 25 executable not found. Install JDK 25 and configure JAVA_HOME or PATH." -ForegroundColor Red
    exit 1
}

& $javaExe -jar $jarPath @args
exit $LASTEXITCODE
