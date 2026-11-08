$ErrorActionPreference = 'Stop'

$raiz = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$arquivo = Join-Path $raiz 'backend\.chama-local-secrets.properties'
if (-not (Test-Path -LiteralPath $arquivo)) {
    throw 'Arquivo privado nao encontrado em backend\.chama-local-secrets.properties.'
}

$linhas = @(Get-Content -LiteralPath $arquivo -Encoding UTF8 |
    Where-Object { $_ -match '^\s*MP_WEBHOOK_SECRET\s*=' })
if ($linhas.Count -ne 1) {
    throw "Esperada exatamente UMA linha MP_WEBHOOK_SECRET. Encontradas: $($linhas.Count)."
}

# O backend usa .strip() no Java, portanto eliminamos espacos de borda.
$segredo = ($linhas[0] -split '=', 2)[1].Trim()
if ([string]::IsNullOrWhiteSpace($segredo)) {
    throw 'MP_WEBHOOK_SECRET vazia no arquivo privado.'
}
if ($segredo -match '^[*\u2022\u25cf\.]+$' -or $segredo.Contains([char]0x2022)) {
    throw 'MP_WEBHOOK_SECRET aparentemente mascarada. Nao use os pontinhos do painel.'
}

$sha = [System.Security.Cryptography.SHA256]::Create()
try {
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($segredo)
    $hash = $sha.ComputeHash($bytes)
    $fingerprint = ([System.BitConverter]::ToString($hash)).Replace('-', '').ToLowerInvariant().Substring(0, 12)
    Write-Host "ARQUIVO PRIVADO: chave_sha256_12=$fingerprint comprimento=$($segredo.Length)" -ForegroundColor Cyan
    Write-Host 'Compare com a linha "MP webhook config: chave_efetiva_sha256_12=" no terminal do Spring Boot.' -ForegroundColor Cyan
    Write-Host 'Se os 12 caracteres coincidirem, o Java carregou a mesma chave do arquivo.' -ForegroundColor Green
    Write-Host 'O HASH CURTO nao e a senha; nao envie o segredo ou a assinatura completa.' -ForegroundColor Yellow
} finally {
    $sha.Dispose()
    Remove-Variable segredo,hash,bytes -ErrorAction SilentlyContinue
}
