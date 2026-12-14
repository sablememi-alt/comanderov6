<#
  ImprimirComandas.ps1  -  Ayudante de impresion para Comandero MR
  ------------------------------------------------------------------
  Vigila la carpeta COMANDAS (donde la tableta deja cada comanda como archivo .prn)
  y manda cada archivo, tal cual (RAW / ESC-POS), a la impresora termica de esta PC.
  Como imprime la propia PC, no depende de los permisos de impresora en red.

  Uso: coloque este archivo dentro de la carpeta COMANDAS (por ejemplo
  C:\MRTIENDA\COMUNES\COMANDAS) y ejecute IMPRIMIR_COMANDAS.bat.
  La primera vez le pregunta que impresora usar y lo guarda en impresora.txt.
#>
param(
    [string]$Impresora = "",
    [string]$Carpeta   = "",
    [switch]$InstalarInicio
)

$ErrorActionPreference = "Stop"

# --- Crear acceso directo en Inicio de Windows (INICIAR_CON_WINDOWS.bat) ---
if ($InstalarInicio) {
    $inicio = [Environment]::GetFolderPath("Startup")
    $lnk = Join-Path $inicio "Comandero MR - Comandas.lnk"
    $sh = New-Object -ComObject WScript.Shell
    $s = $sh.CreateShortcut($lnk)
    $s.TargetPath = "powershell.exe"
    $s.Arguments = '-NoProfile -ExecutionPolicy Bypass -WindowStyle Minimized -File "' + $PSCommandPath + '"'
    $s.WorkingDirectory = $PSScriptRoot
    $s.WindowStyle = 7
    $s.Save()
    Write-Host "Listo: el ayudante se abrira minimizado cada vez que inicie Windows." -ForegroundColor Green
    Write-Host "Acceso directo: $lnk"
    exit
}
if (-not $Carpeta) { $Carpeta = $PSScriptRoot }
$archivoCfg = Join-Path $PSScriptRoot "impresora.txt"
$impresos   = Join-Path $Carpeta "impresos"
$log        = Join-Path $PSScriptRoot "ImprimirComandas.log"

function Escribir($texto, $color = "Gray") {
    $linea = "{0}  {1}" -f (Get-Date -Format "dd/MM/yyyy HH:mm:ss"), $texto
    Write-Host $linea -ForegroundColor $color
    try { Add-Content -Path $log -Value $linea -Encoding UTF8 } catch {}
}

# --- Solo una copia abierta a la vez ---
$creado = $false
$mutex = [System.Threading.Mutex]::new($true, "Local\ComanderoMR_ImprimirComandas", [ref]$creado)
if (-not $creado) { Write-Host "ImprimirComandas ya esta abierto."; exit }

# --- Envio RAW a la impresora (API de Windows winspool.drv) ---
Add-Type -TypeDefinition @"
using System;
using System.ComponentModel;
using System.Runtime.InteropServices;

public static class RawPrinter {
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    public class DOCINFO {
        [MarshalAs(UnmanagedType.LPWStr)] public string pDocName;
        [MarshalAs(UnmanagedType.LPWStr)] public string pOutputFile;
        [MarshalAs(UnmanagedType.LPWStr)] public string pDataType;
    }
    [DllImport("winspool.drv", CharSet = CharSet.Unicode, SetLastError = true)]
    static extern bool OpenPrinter(string pPrinterName, out IntPtr phPrinter, IntPtr pDefault);
    [DllImport("winspool.drv", SetLastError = true)]
    static extern bool ClosePrinter(IntPtr hPrinter);
    [DllImport("winspool.drv", CharSet = CharSet.Unicode, SetLastError = true)]
    static extern int StartDocPrinter(IntPtr hPrinter, int level, [In] DOCINFO di);
    [DllImport("winspool.drv", SetLastError = true)]
    static extern bool EndDocPrinter(IntPtr hPrinter);
    [DllImport("winspool.drv", SetLastError = true)]
    static extern bool StartPagePrinter(IntPtr hPrinter);
    [DllImport("winspool.drv", SetLastError = true)]
    static extern bool EndPagePrinter(IntPtr hPrinter);
    [DllImport("winspool.drv", SetLastError = true)]
    static extern bool WritePrinter(IntPtr hPrinter, byte[] pBytes, int dwCount, out int dwWritten);

    public static void Send(string printer, byte[] data, string docName) {
        IntPtr h;
        if (!OpenPrinter(printer, out h, IntPtr.Zero)) throw new Win32Exception(Marshal.GetLastWin32Error(), "No se pudo abrir la impresora '" + printer + "'");
        try {
            DOCINFO di = new DOCINFO();
            di.pDocName = docName;
            di.pDataType = "RAW";
            if (StartDocPrinter(h, 1, di) == 0) throw new Win32Exception(Marshal.GetLastWin32Error(), "StartDocPrinter");
            try {
                if (!StartPagePrinter(h)) throw new Win32Exception(Marshal.GetLastWin32Error(), "StartPagePrinter");
                int written;
                if (!WritePrinter(h, data, data.Length, out written) || written != data.Length)
                    throw new Win32Exception(Marshal.GetLastWin32Error(), "WritePrinter");
                EndPagePrinter(h);
            } finally { EndDocPrinter(h); }
        } finally { ClosePrinter(h); }
    }
}
"@

# --- Elegir impresora ---
function Lista-Impresoras { Get-CimInstance Win32_Printer | Sort-Object Name | Select-Object -ExpandProperty Name }

if (-not $Impresora -and (Test-Path $archivoCfg)) { $Impresora = (Get-Content $archivoCfg -Raw).Trim() }
$todas = @(Lista-Impresoras)
if (-not $Impresora -or ($todas -notcontains $Impresora)) {
    Write-Host ""
    Write-Host "Impresoras instaladas en esta PC:" -ForegroundColor Cyan
    for ($i = 0; $i -lt $todas.Count; $i++) { Write-Host ("  [{0}] {1}" -f ($i + 1), $todas[$i]) }
    $sugerida = $todas | Where-Object { $_ -match "RONGTA|80|POS|TERMIC|THERMAL|EPSON TM" } | Select-Object -First 1
    if ($sugerida) { Write-Host "Sugerida: $sugerida" -ForegroundColor Yellow }
    $resp = Read-Host "Numero de la impresora termica para las comandas"
    $n = 0
    if ([int]::TryParse($resp, [ref]$n) -and $n -ge 1 -and $n -le $todas.Count) { $Impresora = $todas[$n - 1] }
    elseif ($sugerida) { $Impresora = $sugerida }
    else { Write-Host "Opcion no valida." -ForegroundColor Red; Read-Host "Enter para salir"; exit 1 }
    Set-Content -Path $archivoCfg -Value $Impresora -Encoding UTF8
}

if (-not (Test-Path $impresos)) { New-Item -ItemType Directory -Path $impresos | Out-Null }

$Host.UI.RawUI.WindowTitle = "Comandero MR - Imprimiendo comandas en $Impresora"
Escribir "Vigilando: $Carpeta" "Cyan"
Escribir "Impresora: $Impresora  (borre impresora.txt para cambiarla)" "Cyan"
Escribir "Deje esta ventana abierta (o minimizada). Ctrl+C para detener." "Cyan"

$fallas = @{}
while ($true) {
    try {
        $limite = (Get-Date).AddSeconds(-1.5)   # espera a que la tableta termine de escribir
        $archivos = Get-ChildItem -Path $Carpeta -Filter "*.prn" -File -ErrorAction SilentlyContinue |
                    Where-Object { $_.LastWriteTime -lt $limite } | Sort-Object Name
        foreach ($f in $archivos) {
            try {
                $bytes = [System.IO.File]::ReadAllBytes($f.FullName)
                [RawPrinter]::Send($Impresora, $bytes, "Comanda " + $f.BaseName)
                Move-Item -Path $f.FullName -Destination (Join-Path $impresos $f.Name) -Force
                Escribir ("Impresa: {0}" -f $f.Name) "Green"
                $fallas.Remove($f.Name)
            } catch {
                $fallas[$f.Name] = 1 + [int]$fallas[$f.Name]
                Escribir ("ERROR al imprimir {0}: {1}" -f $f.Name, $_.Exception.Message) "Red"
                if ($fallas[$f.Name] -ge 5) {
                    Rename-Item -Path $f.FullName -NewName ($f.Name + ".error") -Force
                    Escribir "  Se dejo como .error despues de 5 intentos (renombrelo a .prn para reintentar)." "Yellow"
                    $fallas.Remove($f.Name)
                }
                Start-Sleep -Seconds 3
            }
        }
        # Conserva solo las ultimas 300 comandas impresas
        Get-ChildItem -Path $impresos -Filter "*.prn" -File | Sort-Object LastWriteTime -Descending |
            Select-Object -Skip 300 | Remove-Item -Force -ErrorAction SilentlyContinue
    } catch {
        Escribir ("Error: " + $_.Exception.Message) "Red"
        Start-Sleep -Seconds 3
    }
    Start-Sleep -Milliseconds 700
}
