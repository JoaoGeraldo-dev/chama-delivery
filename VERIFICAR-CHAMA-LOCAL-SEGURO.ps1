# CHAMA DELIVERY - Verificacao local segura (09/11/2026)
# Execute a partir da raiz do projeto com:
# powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\VERIFICAR-CHAMA-LOCAL-SEGURO.ps1
# Nao acessa Mercado Pago, nao apaga tabelas e nao modifica credenciais.

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $MyInvocation.MyCommand.Path
$backend = Join-Path $raiz 'backend'
$tests = Join-Path $backend 'src\test\java'
$mvn = Join-Path $backend 'mvnw.cmd'
$reportPath = Join-Path $backend 'target\relatorio-verificacao-local-segura.txt'
$started = Get-Date
$warnings = New-Object System.Collections.Generic.List[string]
$failures = New-Object System.Collections.Generic.List[string]

function Log([string]$message) {
    Write-Host $message
}
function Report([string]$message) {
    [void]$script:lines.Add($message)
    Log $message
}

$lines = New-Object System.Collections.Generic.List[string]
Report '=== CHAMA DELIVERY - VERIFICACAO LOCAL SEGURA ==='
Report ('Data: ' + (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'))
Report 'Ambiente: Windows local; nao testa pagamentos reais nem banco descartavel.'
Report ''

if (!(Test-Path -LiteralPath $mvn)) {
    Report 'FALHA: backend\mvnw.cmd nao encontrado. Coloque este script na raiz do chama-delivery.'
    exit 2
}

# Se uma versao nova introduzir teste com create-drop sem opt-in explicito,
# interromper em vez de colocar as tabelas do usuario em risco.
$dangerous = @(Get-ChildItem -LiteralPath $tests -Recurse -Filter '*.java' -File | Where-Object {
    $code = Get-Content -LiteralPath $_.FullName -Raw
    ($code -match 'create-drop') -and ($code -notmatch '@EnabledIfEnvironmentVariable')
})
if ($dangerous.Count -gt 0) {
    Report 'BLOQUEADO: existe teste create-drop sem protecao de opt-in detectavel.'
    foreach ($t in $dangerous) { Report ('Arquivo: ' + $t.Name) }
    Report 'Nao execute Maven test antes de revisar esses arquivos.'
    exit 3
}

# Esta variavel ativa testes que podem recriar tabelas. Removemos apenas
# deste processo-filho do PowerShell; nao alteramos o computador permanentemente.
if (Test-Path Env:\CHAMA_TEST_DB_URL) {
    Remove-Item Env:\CHAMA_TEST_DB_URL
    Report 'SEGURANCA: CHAMA_TEST_DB_URL removida apenas desta execucao.'
} else {
    Report 'SEGURANCA: CHAMA_TEST_DB_URL ausente (modo nao destrutivo).'
}

$git = Get-Command git -ErrorAction SilentlyContinue
if ($null -ne $git) {
    $oldPreference = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    Push-Location $raiz
    try {
        & git ls-files --error-unmatch -- 'backend/.chama-local-secrets.properties' 1>$null 2>$null
        $tracked = ($LASTEXITCODE -eq 0)
        $branch = (& git branch --show-current 2>$null | Select-Object -First 1)
    } finally { Pop-Location; $ErrorActionPreference = $oldPreference }
    if ($tracked) {
        [void]$failures.Add('SEGURANCA: arquivo privado de segredos rastreado pelo Git.')
        Report 'ALERTA: arquivo privado de segredos esta no Git. Nao faca push!'
    } else {
        Report 'Git: arquivo privado nao aparece como rastreado.'
    }
    if ($branch) { Report ('Branch atual: ' + $branch) }
    if ($branch -and $branch -ne 'feature/financeiro-mercado-pago') {
        [void]$warnings.Add('Verificar se esta na branch esperada antes de commit/push.')
    }
} else {
    [void]$warnings.Add('Git nao encontrado: checagem de arquivo privado nao executada.')
}

$node = Get-Command node -ErrorAction SilentlyContinue
if ($null -ne $node) {
    $jsDir = Join-Path $backend 'src\main\resources\static'
    $jsFiles = @(Get-ChildItem -LiteralPath $jsDir -Recurse -Filter '*.js' -File)
    $jsPassed = 0
    foreach ($file in $jsFiles) {
        & node --check $file.FullName 2>$null
        if ($LASTEXITCODE -eq 0) { $jsPassed++ } else {
            [void]$failures.Add(('JavaScript invalido: ' + $file.Name))
        }
    }
    Report ('JavaScript: ' + $jsPassed + '/' + $jsFiles.Count + ' arquivos passaram na sintaxe.')
} else {
    [void]$warnings.Add('Node.js nao encontrado: verificacao opcional de JavaScript pulada.')
    Report 'JavaScript: nao verificado (Node.js nao instalado).'
}

Report ''
Report 'Executando todos os testes Maven que NAO exigem opt-in de banco...'
Push-Location $backend
try {
    & $mvn test
    $mavenExit = $LASTEXITCODE
} finally { Pop-Location }

$reportDir = Join-Path $backend 'target\surefire-reports'
$xmlFiles = @()
if (Test-Path -LiteralPath $reportDir) {
    $xmlFiles = @(Get-ChildItem -LiteralPath $reportDir -Filter 'TEST-*.xml' -File | Where-Object {
        $_.LastWriteTime -ge $started.AddSeconds(-5)
    })
}
$totalTests = 0; $totalFailures = 0; $totalErrors = 0; $totalSkipped = 0
foreach ($file in $xmlFiles) {
    try {
        [xml]$xml = Get-Content -LiteralPath $file.FullName -Raw
        $suite = $xml.testsuite
        if ($suite) {
            $totalTests += [int]$suite.tests
            $totalFailures += [int]$suite.failures
            $totalErrors += [int]$suite.errors
            $totalSkipped += [int]$suite.skipped
        }
    } catch {
        [void]$warnings.Add(('Nao foi possivel ler relatorio: ' + $file.Name))
    }
}
Report ''
Report ('Maven: codigo de saida = ' + $mavenExit)
Report ('Surefire: testes=' + $totalTests + ', falhas=' + $totalFailures + ', erros=' + $totalErrors + ', ignorados=' + $totalSkipped)
if ($mavenExit -ne 0) { [void]$failures.Add('Maven BUILD FAILURE') }
if ($xmlFiles.Count -eq 0) { [void]$warnings.Add('Sem relatorios novos do Surefire para consolidar.') }
foreach ($f in $failures) { Report ('FALHA/ALERTA: ' + $f) }
foreach ($w in $warnings) { Report ('AVISO: ' + $w) }
Report ''
if ($failures.Count -eq 0 -and $mavenExit -eq 0) {
    Report 'RESULTADO: TESTES AUTOMATIZADOS SEGUROS APROVADOS.'
} else {
    Report 'RESULTADO: REVISAO NECESSARIA. Confira falhas no terminal acima.'
}
Report 'PENDENTES: transacoes em banco descartavel, estorno externo, Pix liquidado, e-mail real e revisao operacional.'

$target = Split-Path -Parent $reportPath
if (!(Test-Path -LiteralPath $target)) { New-Item -ItemType Directory -Path $target | Out-Null }
[System.IO.File]::WriteAllLines($reportPath, [string[]]$lines, [System.Text.UTF8Encoding]::new($false))
Report ('Relatorio salvo em: ' + $reportPath)
if ($failures.Count -eq 0 -and $mavenExit -eq 0) { exit 0 } else { exit 1 }
