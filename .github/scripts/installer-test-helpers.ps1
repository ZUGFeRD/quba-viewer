# Helpers for the installer tests in .github/workflows/windows-installers.yml
$ErrorActionPreference = 'Stop'

$Quba1xCode = '{2BA91AE3-CA68-4A6F-9150-40BFE5B24C98}'   # Quba 1.5.1 MSI
$NsisKey    = '9a88a175-8b39-5e0c-888a-a0c75f17eeb3'     # Quba 1.x setup EXE uninstall key
$ActiveSetupKey = 'HKLM:\SOFTWARE\Microsoft\Active Setup\Installed Components\Quba-1x-Bereinigung'

function Step($Title) { Write-Host ''; Write-Host "==== $Title ====" }
function Fail($Message) { throw "FAIL: $Message" }

function Get-Msi2 { (Get-ChildItem build -Filter *.msi | Select-Object -First 1).FullName }

function Msi($ArgumentLine) {
    $p = Start-Process msiexec.exe -Wait -PassThru -ArgumentList $ArgumentLine
    Write-Host "msiexec $ArgumentLine -> exit $($p.ExitCode)"
    if ($p.ExitCode -ne 0) { Fail "msiexec exited with $($p.ExitCode)" }
}

function GetP($Object, $Name, $Arguments = $null) { $Object.GetType().InvokeMember($Name, 'GetProperty', $null, $Object, $Arguments) }
function CallM($Object, $Name, $Arguments = $null) { $Object.GetType().InvokeMember($Name, 'InvokeMethod', $null, $Object, $Arguments) }

# Runs a query against an MSI file and returns the rows as string arrays.
function Get-MsiRows($MsiPath, $Sql, $Columns) {
    $installer = New-Object -ComObject WindowsInstaller.Installer
    $db = CallM $installer 'OpenDatabase' @($MsiPath, 0)
    $view = CallM $db 'OpenView' @($Sql)
    CallM $view 'Execute' | Out-Null
    $rows = @()
    while ($rec = CallM $view 'Fetch') { $rows += , @(1..$Columns | ForEach-Object { $rec.StringData($_) }) }
    CallM $view 'Close' | Out-Null
    return , $rows
}

# All Windows Installer products named Quba, for all users and contexts.
# Context: 1 = per-user managed, 2 = per-user unmanaged, 4 = per-machine
# 's-1-1-0' (all users) does not return per-user products of SYSTEM; those are listed by Find-QubaSystemProfile.
function Find-Quba {
    $installer = New-Object -ComObject WindowsInstaller.Installer
    $out = @()
    foreach ($p in (GetP $installer 'ProductsEx' @('', 's-1-1-0', 7))) {
        $name = try { GetP $p 'InstallProperty' @('ProductName') } catch { '' }
        if ($name -ne 'Quba') { continue }
        $out += [pscustomobject]@{
            ProductCode = GetP $p 'ProductCode'
            Version     = GetP $p 'InstallProperty' @('VersionString')
            Context     = GetP $p 'Context'
            UserSid     = GetP $p 'UserSid'
        }
    }
    return , $out
}

# Product codes of Quba MSI products installed per user in the SYSTEM profile (packed form).
function Find-QubaSystemProfile {
    $published = 'Registry::HKEY_USERS\S-1-5-18\Software\Microsoft\Installer\Products'
    return , @(Get-ChildItem $published -ErrorAction SilentlyContinue |
        Where-Object { (Get-ItemProperty $_.PSPath).ProductName -eq 'Quba' } | ForEach-Object { $_.PSChildName })
}

function Show-State {
    Write-Host '-- Windows Installer products "Quba":'
    Find-Quba | Format-Table -AutoSize | Out-String -Width 200 | Write-Host
    Write-Host "-- Quba in the SYSTEM profile (packed codes): $((Find-QubaSystemProfile) -join ', ')"
    Write-Host '-- Uninstall entries:'
    foreach ($root in 'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Uninstall', 'HKCU:\SOFTWARE\Microsoft\Windows\CurrentVersion\Uninstall') {
        Get-ChildItem $root -ErrorAction SilentlyContinue | Get-ItemProperty | Where-Object { $_.DisplayName -like 'Quba*' } |
            ForEach-Object { Write-Host ('   {0}  {1}  {2}' -f $root.Substring(0, 4), $_.PSChildName, $_.DisplayVersion) }
    }
    Write-Host "-- $env:ProgramFiles\Quba:"
    if (Test-Path "$env:ProgramFiles\Quba") { Get-ChildItem "$env:ProgramFiles\Quba" | ForEach-Object { Write-Host "   $($_.Name)" } } else { Write-Host '   (missing)' }
}

# Runs a PowerShell script file as SYSTEM via a scheduled task and waits for it.
function Invoke-AsSystem($ScriptPath, $Arguments = '') {
    $name = 'QubaCiAsSystem'
    $action = New-ScheduledTaskAction -Execute 'powershell.exe' -Argument "-NoProfile -ExecutionPolicy Bypass -File `"$ScriptPath`" $Arguments"
    Register-ScheduledTask -TaskName $name -Action $action -User 'SYSTEM' -RunLevel Highest -Force | Out-Null
    Start-ScheduledTask -TaskName $name
    $deadline = (Get-Date).AddMinutes(5)
    do { Start-Sleep -Seconds 2 } while ((Get-ScheduledTask -TaskName $name).State -eq 'Running' -and (Get-Date) -lt $deadline)
    $result = (Get-ScheduledTaskInfo -TaskName $name).LastTaskResult
    Unregister-ScheduledTask -TaskName $name -Confirm:$false
    Write-Host "As SYSTEM: $ScriptPath $Arguments -> $result"
    return $result
}
