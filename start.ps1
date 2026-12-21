$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
$env:PATH = "$env:JAVA_HOME\bin;C:\Program Files\nodejs;C:\Users\info\.gemini\antigravity\scratch\tools\apache-maven-3.9.9\bin;" + $env:PATH

Write-Host "Démarrage du Backend Spring Boot (port 8080)..." -ForegroundColor Cyan
Start-Process powershell -ArgumentList "-NoExit", "-Command", "`$env:JAVA_HOME='C:\Program Files\Java\jdk-21.0.10'; `$env:PATH='`$env:JAVA_HOME\bin;C:\Users\info\.gemini\antigravity\scratch\tools\apache-maven-3.9.9\bin;' + `$env:PATH; cd '$PSScriptRoot\backend'; mvn.cmd spring-boot:run"

Write-Host "Démarrage du Frontend React Vite (port 5173)..." -ForegroundColor Green
Start-Process powershell -ArgumentList "-NoExit", "-Command", "`$env:PATH='C:\Program Files\nodejs;' + `$env:PATH; cd '$PSScriptRoot\frontend'; npm.cmd run dev"
