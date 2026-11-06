# Chama Delivery - cria somente a configuracao privada de teste no proprio PC.
# Nao altera banco, nao chama APIs externas e nunca imprime credenciais.
$ErrorActionPreference = 'Stop'
$raiz = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$backend = Join-Path $raiz 'backend'
$destino = Join-Path $backend '.chama-local-secrets.properties'

function EscaparProperties([string]$texto) {
    $saida = [System.Text.StringBuilder]::new()
    foreach ($caractere in $texto.ToCharArray()) {
        $c = [string]$caractere
        switch ($c) {
            '\' { [void]$saida.Append('\\'); break }
            '=' { [void]$saida.Append('\='); break }
            ':' { [void]$saida.Append('\:'); break }
            '#' { [void]$saida.Append('\#'); break }
            '!' { [void]$saida.Append('\!'); break }
            default { [void]$saida.Append($c); break }
        }
    }
    return $saida.ToString()
}

Write-Host ''
Write-Host 'CHAMA DELIVERY - CONFIGURACAO LOCAL SEGURA' -ForegroundColor Cyan
Write-Host 'Banco de destino: localhost:3306/chama_delivery_teste' -ForegroundColor Yellow
Write-Host 'Checkout: DESATIVADO. Nenhum acesso ao Aiven sera configurado.' -ForegroundColor Yellow
Write-Host ''
if (Test-Path $destino) {
    $reconfigurar = Read-Host 'A configuracao local ja existe. Recriar? (s/N)'
    if ($reconfigurar -notin @('s','S','sim','SIM')) {
        Write-Host 'Configuracao existente mantida. Pode executar o projeto.' -ForegroundColor Green
        return
    }
}

$usuario = Read-Host 'Usuario do MySQL LOCAL [root]'
if ([string]::IsNullOrWhiteSpace($usuario)) { $usuario = 'root' }
$senhaSegura = Read-Host 'Senha do MySQL LOCAL (digitacao oculta; Enter se estiver em branco)' -AsSecureString
$senha = [System.Net.NetworkCredential]::new('', $senhaSegura).Password

$bytes = New-Object byte[] 48
$gerador = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try { $gerador.GetBytes($bytes) } finally { $gerador.Dispose() }
$jwt = [Convert]::ToBase64String($bytes)

$linhas = @(
    '# PRIVADO: gerado na sua maquina. Nunca incluir no Git ou compartilhar.'
    '# Banco MySQL local isolado, criado no Workbench.'
    'DB_URL=jdbc:mysql://localhost:3306/chama_delivery_teste'
    ('DB_USER=' + (EscaparProperties $usuario))
    ('DB_PASSWORD=' + (EscaparProperties $senha))
    ('JWT_SECRET=' + (EscaparProperties $jwt))
    'CHAMA_CHECKOUT_ENABLED=false'
    'MP_PRODUCTION_ENABLED=false'
)
[System.IO.File]::WriteAllLines($destino, $linhas, [System.Text.UTF8Encoding]::new($false))
# Limita acesso ao arquivo para o usuario atual quando o sistema de arquivos suporta ACL.
try {
    $acl = Get-Acl $destino
    $acl.SetAccessRuleProtection($true, $false)
    $identidade = [System.Security.Principal.WindowsIdentity]::GetCurrent().Name
    $regra = New-Object System.Security.AccessControl.FileSystemAccessRule($identidade, 'FullControl', 'Allow')
    $acl.AddAccessRule($regra)
    Set-Acl -Path $destino -AclObject $acl
} catch {
    Write-Warning 'Nao foi possivel restringir as permissoes do arquivo. Nao compartilhe esta pasta.'
}
$senha = $null
Write-Host ''
Write-Host 'Configuracao de TESTE criada! JWT gerada automaticamente.' -ForegroundColor Green
Write-Host 'Banco: chama_delivery_teste (nao chama_delivery e nao Aiven).' -ForegroundColor Green
Write-Host 'Abra o IntelliJ e use Run, ou execute INICIAR-TESTE-LOCAL.cmd.' -ForegroundColor Cyan
Write-Host 'NUNCA envie .chama-local-secrets.properties para ninguem.' -ForegroundColor Yellow
