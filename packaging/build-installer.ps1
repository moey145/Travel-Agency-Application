# Builds a Windows installer from target\travel-agency.jar.
# Needs JDK 21 (JAVA_HOME) and WiX 3 (candle.exe and light.exe on the PATH).
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$jar = Join-Path $root 'target\travel-agency.jar'
if (-not (Test-Path $jar)) { throw 'Build the app first with .\mvnw package' }

[xml]$pom = Get-Content (Join-Path $root 'pom.xml')
$version = $pom.project.version

# jpackage includes everything in its input folder, so give it one that holds only the jar.
$inputFolder = Join-Path $root 'target\installer-input'
$output = Join-Path $root 'target\installer'
New-Item -ItemType Directory -Force $inputFolder, $output | Out-Null
Copy-Item $jar $inputFolder

$arguments = @(
    '--type', 'msi'
    '--name', 'Travel Agency'
    '--app-version', $version
    '--vendor', 'Travel Agency'
    '--description', 'Travel Agency'
    '--icon', (Join-Path $PSScriptRoot 'travel-agency.ico')
    '--input', $inputFolder
    '--main-jar', 'travel-agency.jar'
    '--main-class', 'travelagency.Launcher'
    '--add-modules', 'java.base,java.desktop,java.scripting,java.sql,jdk.jfr,jdk.unsupported,jdk.localedata'
    '--jlink-options', '--strip-debug --no-header-files --no-man-pages --include-locales=en'
    '--win-per-user-install'
    '--win-menu'
    '--win-shortcut'
    # Never change this: it is how Windows knows that a new version replaces the old one.
    '--win-upgrade-uuid', '6f0c1b52-3f0e-4b0b-9f0e-5d1c7a2e8b41'
    '--dest', $output
)
& (Join-Path $env:JAVA_HOME 'bin\jpackage.exe') @arguments
if ($LASTEXITCODE -ne 0) { throw "jpackage failed with exit code $LASTEXITCODE" }

$installer = Join-Path $output "Travel-Agency-$version.msi"
Move-Item -Force (Join-Path $output "Travel Agency-$version.msi") $installer
Write-Output $installer
