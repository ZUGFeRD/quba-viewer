<#
.SYNOPSIS
    Removes Quba 1.x installations that the Quba 2.x MSI cannot replace.

.DESCRIPTION
    The Quba 2.x MSI installs per machine and replaces a per-machine Quba 1.x MSI
    installation by itself. Windows Installer never upgrades across installation
    contexts, so per-user Quba 1.x installations stay behind:

      - Quba 1.x MSI installed per user (the 1.x package default),
      - Quba 1.x MSI installed by SYSTEM without ALLUSERS=1 (per user in the SYSTEM profile),
      - Quba 1.x setup EXE (NSIS, always per user).

    Per-user installations can only be removed cleanly in the context of their user.
    Therefore this script has two modes:

      -Mode Machine   Run as SYSTEM (e.g. as a pre-script before the 2.x MSI).
                      Logs an inventory of all Quba 1.x installations, removes the one in
                      the SYSTEM profile, copies itself to %ProgramData%\Quba and registers
                      itself via Active Setup, so that Windows runs "-Mode User" once for
                      every user at their next logon.

      -Mode User      Run as the user. Removes the user's own Quba 1.x MSI and setup EXE
                      installations. Can also be deployed directly in user context.

    User settings in %APPDATA%\Quba are never touched. The per-machine Quba 1.x MSI
    installation is left to the Quba 2.x MSI.

    The script always exits with 0 so that it never blocks a software deployment.
    Problems are written to the log:
      Machine: %ProgramData%\Quba\Logs\Remove-Quba1x-Machine.log
      User:    %TEMP%\Remove-Quba1x-User.log

    To stop the per-user cleanup at logon, delete the registry key
    HKLM\SOFTWARE\Microsoft\Active Setup\Installed Components\Quba-1x-Bereinigung

.EXAMPLE
    powershell.exe -NoProfile -ExecutionPolicy Bypass -File Remove-Quba1x.ps1 -Mode Machine
#>
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('Machine', 'User')]
    [string]$Mode
)

$ErrorActionPreference = 'Stop'

$ProductName       = 'Quba'
$NsisUninstallKey  = '9a88a175-8b39-5e0c-888a-a0c75f17eeb3'   # electron-builder APP_GUID of appId org.quba-viewer.viewer
$ActiveSetupKey    = 'HKLM:\SOFTWARE\Microsoft\Active Setup\Installed Components\Quba-1x-Bereinigung'
$ProgramDataDir    = Join-Path $env:ProgramData 'Quba'
$ScriptCopy        = Join-Path $ProgramDataDir 'Remove-Quba1x.ps1'
$SystemSid         = 'S-1-5-18'

# Windows Installer contexts
$CtxUserManaged    = 1
$CtxUserUnmanaged  = 2
$CtxMachine        = 4

if ($Mode -eq 'Machine') {
    $LogFile = Join-Path $ProgramDataDir 'Logs\Remove-Quba1x-Machine.log'
} else {
    $LogFile = Join-Path $env:TEMP 'Remove-Quba1x-User.log'
}

function Write-Log([string]$Level, [string]$Message) {
    $line = '{0} [{1}] {2}' -f (Get-Date -Format 'yyyy-MM-dd HH:mm:ss'), $Level, $Message
    Write-Host $line
    try {
        $dir = Split-Path $LogFile -Parent
        if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir -Force | Out-Null }
        Add-Content -Path $LogFile -Value $line -Encoding UTF8
    } catch { }
}

function Get-ComProperty($Object, [string]$Name, $Arguments = $null) {
    $Object.GetType().InvokeMember($Name, 'GetProperty', $null, $Object, $Arguments)
}

# Returns all Windows Installer products named Quba with a 1.x version for the given user SID
# ('s-1-1-0' = all users, requires admin) and context mask.
function Get-Quba1xMsiProducts([string]$UserSid, [int]$Contexts) {
    $installer = New-Object -ComObject WindowsInstaller.Installer
    $result = @()
    foreach ($product in (Get-ComProperty $installer 'ProductsEx' @('', $UserSid, $Contexts))) {
        $name = try { Get-ComProperty $product 'InstallProperty' @('ProductName') } catch { '' }
        if ($name -ne $ProductName) { continue }
        $version = try { Get-ComProperty $product 'InstallProperty' @('VersionString') } catch { '' }
        if ($version -notlike '1.*') { continue }
        $result += [pscustomobject]@{
            ProductCode = Get-ComProperty $product 'ProductCode'
            Version     = $version
            Context     = Get-ComProperty $product 'Context'
            UserSid     = Get-ComProperty $product 'UserSid'
        }
    }
    return , $result
}

function ConvertFrom-PackedGuid([string]$Packed) {
    # Windows Installer stores product codes "packed": the first three groups reversed,
    # the remaining bytes with swapped nibbles.
    $r = { param($s) -join ($s.ToCharArray()[($s.Length - 1)..0]) }
    $tail = -join (0..7 | ForEach-Object { $Packed.Substring(16 + 2 * $_ + 1, 1) + $Packed.Substring(16 + 2 * $_, 1) })
    return ('{{{0}-{1}-{2}-{3}-{4}}}' -f (& $r $Packed.Substring(0, 8)), (& $r $Packed.Substring(8, 4)), (& $r $Packed.Substring(12, 4)), $tail.Substring(0, 4), $tail.Substring(4)).ToUpper()
}

# Returns Quba 1.x MSI products installed per user in the SYSTEM profile (e.g. deployed as
# SYSTEM without ALLUSERS=1). Enumerating all users ('s-1-1-0') does not return them, and the
# COM API rejects S-1-5-18 as user SID, so read where Windows Installer publishes them.
function Get-SystemProfileQuba1xMsiProducts {
    $published = "Registry::HKEY_USERS\$SystemSid\Software\Microsoft\Installer\Products"
    $result = @()
    foreach ($key in (Get-ChildItem $published -ErrorAction SilentlyContinue)) {
        if ((Get-ItemProperty $key.PSPath -ErrorAction SilentlyContinue).ProductName -ne $ProductName) { continue }
        $props = "HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Installer\UserData\$SystemSid\Products\$($key.PSChildName)\InstallProperties"
        $version = (Get-ItemProperty $props -ErrorAction SilentlyContinue).DisplayVersion
        if ($version -notlike '1.*') { continue }
        $result += [pscustomobject]@{
            ProductCode = ConvertFrom-PackedGuid $key.PSChildName
            Version     = $version
            Context     = $CtxUserUnmanaged
            UserSid     = $SystemSid
        }
    }
    return , $result
}

function Get-AllQuba1xMsiProducts {
    # Assign first: @(...) around a call that returns an array via the comma operator
    # would wrap that array as a single element.
    $allUsers      = Get-Quba1xMsiProducts 's-1-1-0' ($CtxUserManaged + $CtxUserUnmanaged + $CtxMachine)
    $systemProfile = Get-SystemProfileQuba1xMsiProducts
    return , (@($allUsers) + @($systemProfile))
}

# Returns the NSIS uninstall entries of Quba 1.x below the given registry root
# (e.g. 'HKCU:' or 'Registry::HKEY_USERS\<SID>').
function Get-Quba1xNsisEntries([string]$Root) {
    $uninstall = Join-Path $Root 'Software\Microsoft\Windows\CurrentVersion\Uninstall'
    if (-not (Test-Path $uninstall)) { return , @() }
    $result = @()
    foreach ($key in (Get-ChildItem $uninstall -ErrorAction SilentlyContinue)) {
        $p = Get-ItemProperty $key.PSPath -ErrorAction SilentlyContinue
        if (-not $p) { continue }
        $isQuba = ($key.PSChildName -eq $NsisUninstallKey) -or ($p.DisplayName -like "$ProductName*")
        if ($isQuba -and $p.DisplayVersion -like '1.*' -and $p.QuietUninstallString) {
            $result += [pscustomobject]@{
                KeyPath               = $key.PSPath
                DisplayVersion        = $p.DisplayVersion
                QuietUninstallString  = $p.QuietUninstallString
            }
        }
    }
    return , $result
}

function Invoke-MsiUninstall([string]$ProductCode) {
    $process = Start-Process -FilePath 'msiexec.exe' -ArgumentList "/x $ProductCode /qn /norestart" -Wait -PassThru
    # 0 = success, 3010 = success, reboot required, 1605 = product not installed (anymore)
    if (@(0, 3010, 1605) -contains $process.ExitCode) {
        Write-Log 'INFO' "Removed MSI product $ProductCode (msiexec exit code $($process.ExitCode))."
    } else {
        Write-Log 'WARN' "Removing MSI product $ProductCode failed with msiexec exit code $($process.ExitCode)."
    }
}

function Invoke-NsisUninstall($Entry) {
    # QuietUninstallString looks like: "C:\...\Uninstall Quba.exe" /currentuser /S
    if ($Entry.QuietUninstallString -notmatch '^\s*"([^"]+)"\s*(.*)$') {
        Write-Log 'WARN' "Unexpected QuietUninstallString: $($Entry.QuietUninstallString)"
        return
    }
    $exe = $Matches[1]
    $arguments = $Matches[2]
    if (-not (Test-Path $exe)) {
        Write-Log 'WARN' "Uninstaller not found: $exe. Removing the orphaned uninstall entry."
        Remove-Item $Entry.KeyPath -Recurse -Force -ErrorAction SilentlyContinue
        return
    }
    Start-Process -FilePath $exe -ArgumentList $arguments | Out-Null
    # NSIS uninstallers relaunch themselves from %TEMP% and return immediately,
    # so wait until the uninstall entry is gone.
    $deadline = (Get-Date).AddMinutes(3)
    while ((Test-Path $Entry.KeyPath) -and (Get-Date) -lt $deadline) { Start-Sleep -Seconds 2 }
    if (Test-Path $Entry.KeyPath) {
        Write-Log 'WARN' "Setup EXE installation $($Entry.DisplayVersion) still registered after 3 minutes ($exe)."
    } else {
        Write-Log 'INFO' "Removed setup EXE installation $($Entry.DisplayVersion) ($exe)."
    }
}

function Stop-Quba1xProcesses {
    # Per-user Quba 1.x installations live below %LOCALAPPDATA% (MSI and setup EXE).
    # Quba 2.x per machine lives in Program Files and is left alone.
    foreach ($process in (Get-Process -Name $ProductName -ErrorAction SilentlyContinue)) {
        $path = try { $process.Path } catch { $null }
        if ($path -and $path.StartsWith($env:LOCALAPPDATA, [StringComparison]::OrdinalIgnoreCase)) {
            Write-Log 'INFO' "Stopping running Quba 1.x process $($process.Id) ($path)."
            Stop-Process -Id $process.Id -Force -ErrorAction SilentlyContinue
        }
    }
}

function Invoke-MachineMode {
    $currentSid = [System.Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    Write-Log 'INFO' "Machine mode started as $currentSid."

    # 1. Inventory
    $msiProducts = Get-AllQuba1xMsiProducts
    foreach ($p in $msiProducts) {
        Write-Log 'INFO' "Found Quba $($p.Version) MSI $($p.ProductCode), context $($p.Context), user '$($p.UserSid)'."
    }
    foreach ($hive in (Get-ChildItem 'Registry::HKEY_USERS' -ErrorAction SilentlyContinue)) {
        if ($hive.PSChildName -like '*_Classes') { continue }
        foreach ($e in (Get-Quba1xNsisEntries "Registry::HKEY_USERS\$($hive.PSChildName)")) {
            Write-Log 'INFO' "Found Quba $($e.DisplayVersion) setup EXE installation for user '$($hive.PSChildName)'."
        }
    }
    if ($msiProducts.Count -eq 0) { Write-Log 'INFO' 'No Quba 1.x MSI installation found.' }
    Write-Log 'INFO' 'Setup EXE installations of users who are not logged on are not listed.'

    # 2. Quba 1.x MSI installed per user in the SYSTEM profile
    $machineCodes = @($msiProducts | Where-Object { $_.Context -eq $CtxMachine } | ForEach-Object { $_.ProductCode })
    foreach ($p in ($msiProducts | Where-Object { $_.UserSid -eq $SystemSid -and $_.Context -ne $CtxMachine })) {
        if ($currentSid -ne $SystemSid) {
            Write-Log 'WARN' "Quba $($p.Version) in the SYSTEM profile can only be removed when running as SYSTEM."
        } elseif ($machineCodes -contains $p.ProductCode) {
            Write-Log 'WARN' "Quba $($p.Version) is installed both per machine and in the SYSTEM profile; skipped to avoid removing the wrong one."
        } else {
            Invoke-MsiUninstall $p.ProductCode
        }
    }

    # 3. Copy this script to a location every user can read
    if (-not (Test-Path $ProgramDataDir)) { New-Item -ItemType Directory -Path $ProgramDataDir -Force | Out-Null }
    if ($PSCommandPath -ne $ScriptCopy) {
        Copy-Item -Path $PSCommandPath -Destination $ScriptCopy -Force
    }
    Write-Log 'INFO' "Script copied to $ScriptCopy."

    # 4. Run the user mode once for every user at their next logon
    $stubPath = "powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File `"$ScriptCopy`" -Mode User"
    if (-not (Test-Path $ActiveSetupKey)) { New-Item -Path $ActiveSetupKey -Force | Out-Null }
    Set-ItemProperty -Path $ActiveSetupKey -Name '(default)' -Value 'Quba 1.x Bereinigung'
    Set-ItemProperty -Path $ActiveSetupKey -Name 'StubPath' -Value $stubPath
    Set-ItemProperty -Path $ActiveSetupKey -Name 'Version' -Value '1,0'
    Set-ItemProperty -Path $ActiveSetupKey -Name 'IsInstalled' -Value 1 -Type DWord
    Write-Log 'INFO' "Active Setup registered: $ActiveSetupKey"
}

function Invoke-UserMode {
    $currentSid = [System.Security.Principal.WindowsIdentity]::GetCurrent().User.Value
    Write-Log 'INFO' "User mode started as $currentSid ($env:USERNAME)."

    Stop-Quba1xProcesses

    $found = $false
    foreach ($p in (Get-Quba1xMsiProducts $currentSid ($CtxUserManaged + $CtxUserUnmanaged))) {
        $found = $true
        Write-Log 'INFO' "Found Quba $($p.Version) MSI $($p.ProductCode) for this user."
        Invoke-MsiUninstall $p.ProductCode
    }
    foreach ($e in (Get-Quba1xNsisEntries 'HKCU:')) {
        $found = $true
        Write-Log 'INFO' "Found Quba $($e.DisplayVersion) setup EXE installation for this user."
        Invoke-NsisUninstall $e
    }
    if (-not $found) { Write-Log 'INFO' 'No per-user Quba 1.x installation found.' }
}

try {
    if ($Mode -eq 'Machine') { Invoke-MachineMode } else { Invoke-UserMode }
    Write-Log 'INFO' "$Mode mode finished."
} catch {
    Write-Log 'WARN' "$Mode mode stopped with an error: $($_.Exception.Message)"
}
exit 0
