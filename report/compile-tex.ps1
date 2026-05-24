#Requires -Version 5.1
<#
.SYNOPSIS
    Compile a LaTeX file to PDF using MiKTeX pdflatex.
.PARAMETER TexFile
    Path to the .tex file. If omitted, a file-open dialog is shown.
.PARAMETER Passes
    Number of pdflatex passes (default 2, resolves cross-references).
#>
param(
    [string]$TexFile,
    [int]$Passes = 2
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

# ---------------------------------------------------------------------------
# Locate pdflatex
# ---------------------------------------------------------------------------
$pdflatex = Get-Command pdflatex -ErrorAction SilentlyContinue |
            Select-Object -ExpandProperty Source

if (-not $pdflatex) {
    $candidate = 'C:\Users\vanom\AppData\Local\Programs\MiKTeX\miktex\bin\x64\pdflatex.exe'
    if (Test-Path $candidate) { $pdflatex = $candidate }
    else {
        Write-Error 'pdflatex not found. Make sure MiKTeX is installed and on PATH.'
        exit 1
    }
}

# ---------------------------------------------------------------------------
# Resolve the tex file
# ---------------------------------------------------------------------------
if (-not $TexFile) {
    Add-Type -AssemblyName System.Windows.Forms
    $dialog = New-Object System.Windows.Forms.OpenFileDialog
    $dialog.Title  = 'Select a LaTeX file'
    $dialog.Filter = 'LaTeX files (*.tex)|*.tex|All files (*.*)|*.*'
    $dialog.InitialDirectory = $PSScriptRoot
    if ($dialog.ShowDialog() -ne 'OK') {
        Write-Host 'No file selected. Exiting.'
        exit 0
    }
    $TexFile = $dialog.FileName
}

$TexFile = [System.IO.Path]::GetFullPath($TexFile)

if (-not (Test-Path $TexFile)) {
    Write-Error "File not found: $TexFile"
    exit 1
}

if ([System.IO.Path]::GetExtension($TexFile) -ne '.tex') {
    Write-Error "Expected a .tex file, got: $TexFile"
    exit 1
}

$outDir  = Split-Path $TexFile -Parent
$baseName = [System.IO.Path]::GetFileNameWithoutExtension($TexFile)
$pdfPath  = Join-Path $outDir "$baseName.pdf"

Write-Host ""
Write-Host "File   : $TexFile"
Write-Host "Output : $pdfPath"
Write-Host "Passes : $Passes"
Write-Host ""

# ---------------------------------------------------------------------------
# Run pdflatex
# ---------------------------------------------------------------------------
$success = $true

for ($i = 1; $i -le $Passes; $i++) {
    Write-Host "--- Pass $i / $Passes ---"

    $proc = Start-Process -FilePath $pdflatex `
        -ArgumentList "-interaction=nonstopmode", "-output-directory=`"$outDir`"", "`"$TexFile`"" `
        -WorkingDirectory $outDir `
        -Wait -PassThru -NoNewWindow

    if ($proc.ExitCode -ne 0) {
        $success = $false
        Write-Host ""
        Write-Warning "pdflatex exited with code $($proc.ExitCode) on pass $i."

        $logFile = Join-Path $outDir "$baseName.log"
        if (Test-Path $logFile) {
            Write-Host ""
            Write-Host "--- Relevant log output ---"
            Get-Content $logFile |
                Where-Object { $_ -match '^!' -or $_ -match '^l\.' -or $_ -match 'Error' } |
                Select-Object -First 30 |
                ForEach-Object { Write-Host $_ }
        }
        break
    }

    Write-Host "Pass $i complete."
    Write-Host ""
}

# ---------------------------------------------------------------------------
# Report
# ---------------------------------------------------------------------------
if ($success -and (Test-Path $pdfPath)) {
    $size = [math]::Round((Get-Item $pdfPath).Length / 1KB, 1)
    Write-Host "Success: $pdfPath ($size KB)"
} elseif ($success) {
    Write-Warning "pdflatex reported success but $pdfPath was not found."
    exit 1
} else {
    exit 1
}
