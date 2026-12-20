param(
    [string]$PythonPath = $env:KOKORO_PYTHON
)

$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')

if ([string]::IsNullOrWhiteSpace($PythonPath)) {
    $PythonPath = 'D:\chispa-kokoro-python\runtime\python.exe'
}

if (-not (Test-Path -LiteralPath $PythonPath)) {
    throw "Python do Kokoro não encontrado: $PythonPath"
}

$env:PYTHONUTF8 = '1'
$env:OMP_NUM_THREADS = '1'
$env:MKL_NUM_THREADS = '1'
$env:OPENBLAS_NUM_THREADS = '1'
$env:NUMEXPR_NUM_THREADS = '1'
$env:TORCH_NUM_THREADS = '1'
$env:KMP_DUPLICATE_LIB_OK = 'TRUE'
New-Item -ItemType Directory -Force -Path 'D:\chispa-kokoro-python\cache\hub' | Out-Null
$env:HF_HOME = 'D:\chispa-kokoro-python\cache'
$env:HF_HUB_CACHE = 'D:\chispa-kokoro-python\cache\hub'
$env:HUGGINGFACE_HUB_CACHE = 'D:\chispa-kokoro-python\cache\hub'
$env:HF_HUB_DISABLE_XET = '1'
& $PythonPath (Join-Path $PSScriptRoot 'kokoro_server.py')
