param(
    [string]$JavaHome = "C:\Program Files\Java\jdk21",
    [string]$Libs = "",
    [string]$MinecraftJar = "",
    [string]$Out = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path

# Keep this file ASCII-only: Windows PowerShell 5.1 misreads UTF-8 without BOM.
# net.minecraft.* lives in mc_compile.jar, not in libs, so it must be on the classpath.
if ([string]::IsNullOrWhiteSpace($Libs)) { $Libs = Join-Path $root "..\libs" }
if ([string]::IsNullOrWhiteSpace($MinecraftJar)) { $MinecraftJar = Join-Path $root "..\mc_compile.jar" }
if ([string]::IsNullOrWhiteSpace($Out)) { $Out = Join-Path $root "..\build" }

$libPath = (Resolve-Path -LiteralPath $Libs).Path
$mcPath = (Resolve-Path -LiteralPath $MinecraftJar).Path
$javac = Join-Path $JavaHome "bin\javac.exe"
$jar = Join-Path $JavaHome "bin\jar.exe"

if (!(Test-Path -LiteralPath $javac)) { throw "javac not found: $javac" }
if (!(Test-Path -LiteralPath $libPath)) { throw "libs not found: $libPath" }
if (!(Test-Path -LiteralPath $mcPath)) { throw "Minecraft compile jar not found: $mcPath" }

$build = $Out
$classes = Join-Path $build "classes"
if (Test-Path -LiteralPath $build) { Remove-Item -LiteralPath $build -Recurse -Force }
New-Item -ItemType Directory -Path $classes -Force | Out-Null

$sources = Get-ChildItem -LiteralPath (Join-Path $root "src\main\java") -Recurse -Filter *.java |
    ForEach-Object { $_.FullName }

& $javac --release 21 -proc:none -encoding UTF-8 -cp "$mcPath;$libPath\*" -d $classes @sources
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Copy-Item -Path (Join-Path $root "src\main\resources\*") -Destination $classes -Recurse -Force

$jarFile = Join-Path $build "SiliconeDollsPlus-neoforge-1.21.1-1.0.0.jar"
& $jar --create --file $jarFile -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar failed" }

Write-Host "Built: $jarFile"