# Chama Delivery - Teste local. Execute somente no computador de desenvolvimento.
# Execute no PowerShell a partir da raiz do repositorio:
#   powershell -ExecutionPolicy Bypass -File .\scripts\testar-local-windows.ps1
# Nao executa migracoes destrutivas. O backend usa suas configuracoes locais.
$ErrorActionPreference = 'Stop'
$backend = Join-Path $PSScriptRoot '..\backend'
$arquivo = Join-Path $backend 'src\main\resources\application.properties'
if (-not (Test-Path $arquivo)) {
  Write-Error 'application.properties nao encontrado. Configure o MySQL LOCAL antes dos testes.'
  exit 1
}
Push-Location $backend
try {
  Write-Host 'Executando Maven TEST no banco configurado localmente. NAO USE O BANCO DA AIVEN.' -ForegroundColor Yellow
  & .\mvnw.cmd -B -ntp clean test
  if ($LASTEXITCODE -ne 0) { throw "Maven test falhou (codigo $LASTEXITCODE). Nao faca Push." }
  Write-Host 'Testes Maven concluídos. Agora valide os fluxos manuais do roteiro.' -ForegroundColor Green
} finally {
  Pop-Location
}
