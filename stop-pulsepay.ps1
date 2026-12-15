# PulsePay EDA Platform - Stop All Services

Write-Host "Stopping all PulsePay Java services..." -ForegroundColor Yellow

$killed = 0

Get-Process java -ErrorAction SilentlyContinue | ForEach-Object {
    $proc = $_
    try {
        $wmi = Get-WmiObject Win32_Process -Filter "ProcessId = $($proc.Id)" -ErrorAction SilentlyContinue
        if ($wmi -and $wmi.CommandLine -match "pulsepay") {
            Write-Host "  Killing PID $($proc.Id) - pulsepay java process" -ForegroundColor Red
            Stop-Process -Id $proc.Id -Force
            $killed++
        }
    } catch {}
}

Write-Host "Stopping frontend node/vite processes..." -ForegroundColor Yellow
Get-Process node -ErrorAction SilentlyContinue | ForEach-Object {
    Stop-Process -Id $_.Id -Force -ErrorAction SilentlyContinue
    Write-Host "  Killed node PID $($_.Id)" -ForegroundColor Red
    $killed++
}

if ($killed -eq 0) {
    Write-Host "  No PulsePay processes found running." -ForegroundColor DarkGray
} else {
    Write-Host "  Stopped $killed process(es)." -ForegroundColor Green
}
