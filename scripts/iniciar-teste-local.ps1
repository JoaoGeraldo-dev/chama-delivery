$ErrorActionPreference = 'Stop'
$raiz = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$secrets = Join-Path $raiz 'backend\.chama-local-secrets.properties'
if (-not (Test-Path $secrets)) {
    Write-Host 'Falta a configuracao do banco local. Abrindo configurador...' -ForegroundColor Yellow
    & (Join-Path $PSScriptRoot 'configurar-teste-local.ps1')
}
if (-not (Test-Path $secrets)) { throw 'Nao foi possivel criar a configuracao local.' }
# Protecao adicional: mesmo que existam DB_URL, MP_* ou checkout no ambiente
# do Windows, este inicializador sempre usa banco de teste e bloqueia pagamentos.
$env:DB_URL = 'jdbc:mysql://localhost:3306/chama_delivery_teste'
$env:CHAMA_CHECKOUT_ENABLED = 'true'
$env:MP_PRODUCTION_ENABLED = 'false'
$env:MP_SANDBOX = 'true'
# Diagnostico nao sensivel apenas durante homologacao local do webhook.
$env:MP_WEBHOOK_DIAGNOSTICO = 'true'
$env:SPRING_PROFILES_ACTIVE = ''
Push-Location (Join-Path $raiz 'backend')
try {
    Write-Host 'Chama Delivery iniciando com banco chama_delivery_teste (somente local).' -ForegroundColor Cyan
    Write-Host 'Chama Delivery iniciado em ambiente local de testes..' -ForegroundColor Yellow
    & .\mvnw.cmd spring-boot:run
    exit $LASTEXITCODE
} finally { Pop-Location }
