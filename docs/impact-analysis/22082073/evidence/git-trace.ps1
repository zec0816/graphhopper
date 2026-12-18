param(
    [Parameter(Mandatory)][string]$Repository,
    [string]$Revision = '0fbbee79d243b97cf6131272a002e1eedb73539a'
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false

function Invoke-GitEvidence {
    param([int[]]$Allowed = @(0), [string[]]$Arguments)
    '$ git ' + (($Arguments | ForEach-Object {
        if ($_ -match '[ |]') { "'" + $_ + "'" } else { $_ }
    }) -join ' ')
    & git -C $Repository --no-pager @Arguments
    $exitCode = $LASTEXITCODE
    "[exit $exitCode]"
    if ($exitCode -notin $Allowed) {
        throw "Git evidence command failed with exit code $exitCode"
    }
    ''
}

$core = 'core/src/main/java/com/graphhopper'
$http = 'web-bundle/src/main/java/com/graphhopper/http'
$resources = 'web-bundle/src/main/java/com/graphhopper/resources'
$serializer = 'web-api/src/main/java/com/graphhopper/jackson/ResponsePathSerializer.java'
$tests = 'web/src/test/java/com/graphhopper/application/resources'

Invoke-GitEvidence -Arguments @('--version')
Invoke-GitEvidence -Arguments @('rev-parse', 'HEAD', 'origin/master')
Invoke-GitEvidence -Arguments @('ls-remote', '--symref', 'origin', 'HEAD', 'refs/heads/main', 'refs/heads/master')
Invoke-GitEvidence -Arguments @('status', '--short', '--branch')

'[Copyright data flow]'
Invoke-GitEvidence -Arguments @('grep', '-n', '-E', 'getCopyrights\(|setCopyrights\(|copyrights\.add|this\.copyrights =', $Revision, '--', "$core/GraphHopperConfig.java", $resources)
Invoke-GitEvidence -Allowed @(0, 1) -Arguments @('grep', '-n', '-i', '-E', 'getCopyrights|setCopyrights|List<String> (copyrights|attributions)|getAttributions', $Revision, '--', "$core/reader/dem")
Invoke-GitEvidence -Arguments @('grep', '-n', '-E', 'record Info|putPOJO\("info"|encodePolyline\(p\.getPoints', $Revision, '--', $serializer)

'[Startup and storage]'
Invoke-GitEvidence -Arguments @('grep', '-n', '-E', 'createElevationProvider\(|graph\.elevation\.provider|importOSM\(|eleProvider\.init|reader\.readGraph|properties\.loadExisting|properties\.flush', $Revision, '--', "$core/GraphHopper.java")
Invoke-GitEvidence -Arguments @('grep', '-n', '-E', 'loadExisting\(|flush\(|getOrDefault|put\(String key, String val', $Revision, '--', "$core/storage/StorableProperties.java")
Invoke-GitEvidence -Arguments @('grep', '-n', '-E', 'GraphHopperManaged\(|graphHopper\.(init|importOrLoad)\(|lifecycle\(\)\.manage|bind\(configuration\.getGraphHopperConfiguration\(\)\)', $Revision, '--', "$http/GraphHopperManaged.java", "$http/GraphHopperBundle.java")

'[Configuration and paths dispatched at runtime]'
Invoke-GitEvidence -Arguments @('grep', '-n', '-E', 'graph\.elevation\.provider|attribution', $Revision, '--', 'config-example.yml', 'docs/core/elevation.md', "$core/reader/dem/SkadiProvider.java")
Invoke-GitEvidence -Arguments @('grep', '-n', '-E', '@PreMatching|replacePath\(|setRequestUri|equals\(maybe|register\(PtRedirectFilter', $Revision, '--', "$http/PtRedirectFilter.java", "$http/GraphHopperBundle.java")
Invoke-GitEvidence -Arguments @('grep', '-n', '-E', 'properties.*copyrights|copyrights/0|clientTarget\(app, "/(route|isochrone)"\)', $Revision, '--', "$tests/RouteResourceTest.java", "$tests/IsochroneResourceTest.java", "$tests/PtRouteResourceTest.java", "$tests/PtIsochroneTest.java")

'[History supporting the shared configuration path]'
Invoke-GitEvidence -Arguments @('log', '-1', '--format=%h %s', '--name-only', '--grep=move copyrights to config', $Revision, '--', "$core/GraphHopperConfig.java", $resources)
