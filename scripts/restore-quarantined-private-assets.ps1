[CmdletBinding(SupportsShouldProcess = $true)]
param(
    [Parameter(Mandatory = $true)][string]$Manifest,
    [Parameter(Mandatory = $true)][string]$UploadRoot,
    [Parameter(Mandatory = $true)][string]$QuarantineRoot,
    [Parameter(Mandatory = $true)][ValidatePattern('^[A-Za-z0-9][A-Za-z0-9._-]{0,63}$')][string]$BatchId
)

$ErrorActionPreference = 'Stop'

function Fail-Asset([string]$AssetId, [string]$Category) {
    Write-Error "asset_id=$AssetId category=$Category"
    exit 1
}

function Full-Path([string]$Path) {
    return [IO.Path]::GetFullPath($Path).TrimEnd([IO.Path]::DirectorySeparatorChar, [IO.Path]::AltDirectorySeparatorChar)
}

$manifestPath = Full-Path $Manifest
$uploadRootPath = Full-Path $UploadRoot
$privateRoot = Full-Path (Join-Path $uploadRootPath 'private')
$filesRoot = Full-Path (Join-Path (Join-Path (Full-Path $QuarantineRoot) $BatchId) 'files')
if (-not (Test-Path -LiteralPath $manifestPath -PathType Leaf)) { Fail-Asset '-' 'manifest_missing' }
$header = Get-Content -LiteralPath $manifestPath -TotalCount 1
$delimiter = if ($header.Contains("`t")) { "`t" } else { ',' }
$rows = @(Import-Csv -LiteralPath $manifestPath -Delimiter $delimiter)
$columns = @($rows | Select-Object -First 1 | ForEach-Object { $_.PSObject.Properties.Name })
if ($rows.Count -gt 0 -and (@('asset_id', 'relative_path', 'sha256') | Where-Object { $_ -notin $columns })) {
    Fail-Asset '-' 'manifest_columns'
}

$targets = [Collections.Generic.HashSet[string]]::new([StringComparer]::OrdinalIgnoreCase)
foreach ($row in $rows) {
    $assetId = [string]$row.asset_id
    $relativePath = ([string]$row.relative_path).Trim()
    $segments = $relativePath -split '[\\/]'
    if ([string]::IsNullOrWhiteSpace($assetId) -or [string]::IsNullOrWhiteSpace($relativePath) -or $segments.Contains('..') -or [IO.Path]::IsPathRooted($relativePath)) {
        Fail-Asset $assetId 'unsafe_relative_path'
    }

    $source = Full-Path (Join-Path $filesRoot $relativePath)
    $target = Full-Path (Join-Path $uploadRootPath $relativePath)
    if (-not $source.StartsWith($filesRoot + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) { Fail-Asset $assetId 'outside_quarantine_root' }
    if (-not $target.StartsWith($privateRoot + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) { Fail-Asset $assetId 'outside_private_root' }
    if (-not (Test-Path -LiteralPath $source -PathType Leaf)) { Fail-Asset $assetId 'quarantine_source_missing' }
    if (-not $targets.Add($target) -or (Test-Path -LiteralPath $target)) { Fail-Asset $assetId 'restore_target_exists' }

    $actualHash = (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($actualHash -ne ([string]$row.sha256).Trim().ToLowerInvariant()) { Fail-Asset $assetId 'hash_mismatch' }

    if ($PSCmdlet.ShouldProcess("asset_id=$assetId", 'restore')) {
        New-Item -ItemType Directory -Path (Split-Path -Parent $target) -Force | Out-Null
        Move-Item -LiteralPath $source -Destination $target
    }
}

Write-Output "restore_count=$($rows.Count) batch_id=$BatchId"
