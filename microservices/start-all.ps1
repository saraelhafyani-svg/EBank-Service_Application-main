# Starts Kafka, Keycloak and every service in its own window, in the right order (Windows).
# Optional: set OPENAI_API_KEY, TELEGRAM_BOT_TOKEN... first, then from this folder:
#   powershell -ExecutionPolicy Bypass -File .\start-all.ps1
$ErrorActionPreference = "Stop"
$root = $PSScriptRoot

function Start-EBankService($name, $port) {
    Start-Process powershell -WorkingDirectory $root -ArgumentList "-NoExit", "-Command", ".\mvnw.cmd -pl $name spring-boot:run"
    Write-Host "Waiting for $name (port $port)..." -ForegroundColor Yellow
    $limit = (Get-Date).AddMinutes(5)
    while ($true) {
        try {
            Invoke-WebRequest "http://localhost:$port/actuator/health" -UseBasicParsing -TimeoutSec 3 | Out-Null
            break
        } catch {
            if ((Get-Date) -gt $limit) { throw "$name did not start: check its window." }
            Start-Sleep -Seconds 2
        }
    }
    Write-Host "$name is up." -ForegroundColor Green
}

docker compose -f "$root\docker-compose.yml" up -d --wait
if ($LASTEXITCODE -ne 0) { throw "Docker Compose failed: is Docker Desktop running?" }

Start-EBankService "config-service" 8888
Start-EBankService "discovery-service" 8761
Start-EBankService "customer-service" 8056
Start-EBankService "ebank-service" 8057
Start-EBankService "gateway-service" 9999
Start-EBankService "credit-service" 8068
Start-EBankService "notification-service" 8071
Start-EBankService "telegram-bot-service" 8070

Write-Host "All services are up. Front end: cd angular-front; npm install; npm start" -ForegroundColor Green
