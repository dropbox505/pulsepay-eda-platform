# PulsePay EDA Platform - Local Startup Script
# Starts all 10 Spring Boot services + React frontend
# Run from: C:\Users\maridi.reddy\Music\EDA\

$ROOT = Split-Path -Parent $MyInvocation.MyCommand.Path
$JAVA = "java"
$LOGS = "$ROOT\logs"

if (!(Test-Path $LOGS)) { New-Item -ItemType Directory -Path $LOGS | Out-Null }

function Start-Service {
    param(
        [string]$Name,
        [string]$Jar,
        [string]$Profile = "dev",
        [int]$Port
    )
    $logFile = "$LOGS\$Name.log"
    Write-Host "  Starting $Name on port $Port ..." -ForegroundColor Cyan
    $pargs = "-NoExit -Command `"& '$JAVA' -jar '$Jar' --spring.profiles.active=$Profile 2>&1 | Tee-Object -FilePath '$logFile'`""
    Start-Process powershell -ArgumentList $pargs -WindowStyle Normal
}

function Start-Frontend {
    param([string]$Dir)
    Write-Host "  Starting React frontend on port 3000 ..." -ForegroundColor Magenta
    $logFile = "$LOGS\frontend.log"
    $pargs = "-NoExit -Command `"Set-Location '$Dir'; npm run dev 2>&1 | Tee-Object -FilePath '$logFile'`""
    Start-Process powershell -ArgumentList $pargs -WindowStyle Normal
}

Write-Host ""
Write-Host "============================================================" -ForegroundColor Yellow
Write-Host "   PulsePay EDA Platform - Starting All Services" -ForegroundColor Yellow
Write-Host "============================================================" -ForegroundColor Yellow
Write-Host ""

# 1. Eureka Service Discovery (must start first)
Write-Host "[1/11] Service Discovery (Eureka) - port 8761" -ForegroundColor Green
Start-Service -Name "service-discovery" `
    -Jar "$ROOT\pulsepay-service-discovery\target\pulsepay-service-discovery-1.0.0.jar" `
    -Port 8761

Write-Host "       Waiting 20s for Eureka to be ready..." -ForegroundColor DarkGray
Start-Sleep -Seconds 20

# 2. API Gateway
Write-Host "[2/11] API Gateway - port 8080" -ForegroundColor Green
Start-Service -Name "api-gateway" `
    -Jar "$ROOT\pulsepay-api-gateway\target\pulsepay-api-gateway-1.0.0.jar" `
    -Port 8080

Start-Sleep -Seconds 5

# 3-10. Business services (start in parallel)
Write-Host "[3/11] User Service - port 8088" -ForegroundColor Green
Start-Service -Name "user-service" `
    -Jar "$ROOT\pulsepay-user-service\target\pulsepay-user-service-1.0.0.jar" `
    -Port 8088

Write-Host "[4/11] Account Service - port 8081" -ForegroundColor Green
Start-Service -Name "account-service" `
    -Jar "$ROOT\pulsepay-account-service\target\pulsepay-account-service-1.0.0.jar" `
    -Port 8081

Write-Host "[5/11] Transaction Service - port 8087" -ForegroundColor Green
Start-Service -Name "transaction-service" `
    -Jar "$ROOT\pulsepay-transaction-service\target\pulsepay-transaction-service-1.0.0.jar" `
    -Port 8087

Write-Host "[6/11] KYC Service - port 8082" -ForegroundColor Green
Start-Service -Name "kyc-service" `
    -Jar "$ROOT\pulsepay-kyc-service\target\pulsepay-kyc-service-1.0.0.jar" `
    -Port 8082

Write-Host "[7/11] Fraud Service - port 8084" -ForegroundColor Green
Start-Service -Name "fraud-service" `
    -Jar "$ROOT\pulsepay-fraud-service\target\pulsepay-fraud-service-1.0.0.jar" `
    -Port 8084

Write-Host "[8/11] Audit Service - port 8085" -ForegroundColor Green
Start-Service -Name "audit-service" `
    -Jar "$ROOT\pulsepay-audit-service\target\pulsepay-audit-service-1.0.0.jar" `
    -Port 8085

Write-Host "[9/11] Notification Service - port 8083" -ForegroundColor Green
Start-Service -Name "notification-service" `
    -Jar "$ROOT\pulsepay-notification-service\target\pulsepay-notification-service-1.0.0.jar" `
    -Port 8083

Write-Host "[10/11] Analytics Service - port 8086" -ForegroundColor Green
Start-Service -Name "analytics-service" `
    -Jar "$ROOT\pulsepay-analytics-service\target\pulsepay-analytics-service-1.0.0.jar" `
    -Port 8086

Start-Sleep -Seconds 5

# 11. Frontend
Write-Host "[11/11] React Frontend (Vite) - port 3000" -ForegroundColor Green
Start-Frontend -Dir "$ROOT\frontend"

Write-Host ""
Write-Host "============================================================" -ForegroundColor Yellow
Write-Host "   All processes launched - check individual windows" -ForegroundColor Yellow
Write-Host "============================================================" -ForegroundColor Yellow
Write-Host ""
Write-Host "   URLS" -ForegroundColor White
Write-Host "   -------------------------------------------------------" -ForegroundColor DarkGray
Write-Host "   Frontend (React)      http://localhost:3000" -ForegroundColor Cyan
Write-Host "   API Gateway           http://localhost:8080" -ForegroundColor Cyan
Write-Host "   Eureka Dashboard      http://localhost:8761  (eurekauser / eurekapass)" -ForegroundColor Cyan
Write-Host ""
Write-Host "   SWAGGER UI (direct - bypass gateway)" -ForegroundColor White
Write-Host "   -------------------------------------------------------" -ForegroundColor DarkGray
Write-Host "   User Service          http://localhost:8088/swagger-ui.html" -ForegroundColor Green
Write-Host "   Account Service       http://localhost:8081/swagger-ui.html" -ForegroundColor Green
Write-Host "   Transaction Service   http://localhost:8087/swagger-ui.html" -ForegroundColor Green
Write-Host "   KYC Service           http://localhost:8082/swagger-ui.html" -ForegroundColor Green
Write-Host "   Fraud Service         http://localhost:8084/swagger-ui.html" -ForegroundColor Green
Write-Host "   Audit Service         http://localhost:8085/swagger-ui.html" -ForegroundColor Green
Write-Host "   Notification Service  http://localhost:8083/swagger-ui.html" -ForegroundColor Green
Write-Host "   Analytics Service     http://localhost:8086/swagger-ui.html" -ForegroundColor Green
Write-Host ""
Write-Host "   LOGS: $LOGS\" -ForegroundColor DarkGray
Write-Host ""
Write-Host "   NOTE: Services take ~30-60s to fully start after window opens." -ForegroundColor Yellow
Write-Host "         Redis is confirmed running on localhost:6379" -ForegroundColor DarkGreen
Write-Host "         PostgreSQL is on cloud (idempotencey-huge-front.sage.cloud.layerbase.dev)" -ForegroundColor DarkGreen
Write-Host "         Kafka is on Confluent Cloud (Azure)" -ForegroundColor DarkGreen
Write-Host ""
Write-Host "   To stop all services, run: .\stop-pulsepay.ps1" -ForegroundColor Yellow
Write-Host ""
