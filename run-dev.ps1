$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
$env:SPRING_PROFILES_ACTIVE = "dev"
New-Item -ItemType Directory -Force -Path "dados", "uploads" | Out-Null
./mvnw.cmd spring-boot:run
