$ErrorActionPreference = "Stop"

$frontendDirectory = Join-Path $PSScriptRoot "Home"
$backendDirectory = Join-Path $PSScriptRoot "server"
$npxCommand = Get-Command "npx.cmd" -ErrorAction Stop

if ($env:MAVEN_CMD) {
    $mavenCommand = $env:MAVEN_CMD
} else {
    $mavenOnPath = Get-Command "mvn.cmd" -ErrorAction SilentlyContinue
    if ($mavenOnPath) {
        $mavenCommand = $mavenOnPath.Source
    } else {
        $mavenCommand = "C:\Program Files\NetBeans-20\netbeans\java\maven\bin\mvn.cmd"
    }
}

if (-not (Test-Path -LiteralPath $mavenCommand -PathType Leaf)) {
    throw "Maven was not found at '$mavenCommand'. Set MAVEN_CMD to your mvn.cmd path."
}

$frontendProcess = Start-Process `
    -FilePath $npxCommand.Source `
    -ArgumentList @("http-server", ".", "-p", "5500") `
    -WorkingDirectory $frontendDirectory `
    -PassThru

try {
    $backendProcess = Start-Process `
        -FilePath $mavenCommand `
        -ArgumentList @("spring-boot:run", "-e") `
        -WorkingDirectory $backendDirectory `
        -PassThru
} catch {
    Stop-Process -Id $frontendProcess.Id -ErrorAction SilentlyContinue
    throw
}

Write-Host "Frontend: http://localhost:5500 (PID $($frontendProcess.Id))"
Write-Host "Backend:  http://localhost:5000 (PID $($backendProcess.Id))"
Write-Host "Each server is running in its own window. Close its window to stop it."
