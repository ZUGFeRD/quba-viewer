# Adds an Upgrade table row for the Quba 1.x UpgradeCode to the MSI built by jpackage,
# so that installing Quba 2.x per machine replaces a per-machine Quba 1.x MSI installation.
#
# jpackage only allows replacing the complete main.wxs, and the Compose Gradle plugin does
# not allow a custom jpackage resource directory, so the finished MSI is modified instead.
# The row only matches 1.x versions (VersionMax 2.0.0 is exclusive) and never needs updating.
param([Parameter(Mandatory = $true)][string]$MsiPath)
$ErrorActionPreference = 'Stop'

$Quba1xUpgradeCode = '{972DC07A-6235-5DC4-8D77-BC4559A99103}'
$ActionProperty    = 'QUBA1X_FOUND'

function Invoke($obj, $name, $argsList) { $obj.GetType().InvokeMember($name, 'InvokeMethod', $null, $obj, $argsList) }
function Query($db, $sql) {
    $view = Invoke $db 'OpenView' @($sql)
    Invoke $view 'Execute' $null | Out-Null
    $rows = @()
    while ($rec = Invoke $view 'Fetch' $null) { $rows += , $rec }
    Invoke $view 'Close' $null | Out-Null
    return , $rows
}
function Exec($db, $sql) {
    $view = Invoke $db 'OpenView' @($sql)
    Invoke $view 'Execute' $null | Out-Null
    Invoke $view 'Close' $null | Out-Null
}

$installer = New-Object -ComObject WindowsInstaller.Installer
$db = Invoke $installer 'OpenDatabase' @((Resolve-Path $MsiPath).Path, 1)  # msiOpenDatabaseModeTransact

Exec $db ("INSERT INTO ``Upgrade`` (``UpgradeCode``,``VersionMin``,``VersionMax``,``Attributes``,``ActionProperty``) " +
          "VALUES ('$Quba1xUpgradeCode','0.0.0','2.0.0',256,'$ActionProperty')")

$rows = Query $db "SELECT ``Value`` FROM ``Property`` WHERE ``Property``='SecureCustomProperties'"
if ($rows.Count -gt 0) {
    $value = $rows[0].StringData(1)
    if (($value -split ';') -notcontains $ActionProperty) {
        Exec $db "UPDATE ``Property`` SET ``Value``='$value;$ActionProperty' WHERE ``Property``='SecureCustomProperties'"
    }
} else {
    Exec $db "INSERT INTO ``Property`` (``Property``,``Value``) VALUES ('SecureCustomProperties','$ActionProperty')"
}

Invoke $db 'Commit' $null | Out-Null

foreach ($r in (Query $db "SELECT ``UpgradeCode``,``VersionMin``,``VersionMax``,``Attributes``,``ActionProperty`` FROM ``Upgrade``")) {
    Write-Host ("Upgrade: {0} [{1} .. {2}) attrs={3} -> {4}" -f $r.StringData(1), $r.StringData(2), $r.StringData(3), $r.IntegerData(4), $r.StringData(5))
}
Write-Host ("SecureCustomProperties: " + (Query $db "SELECT ``Value`` FROM ``Property`` WHERE ``Property``='SecureCustomProperties'")[0].StringData(1))
