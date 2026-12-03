@echo off
setlocal
cd /d %~dp0
set SPRING_PROFILES_ACTIVE=dev
if not exist dados mkdir dados
if not exist uploads mkdir uploads
call mvnw.cmd spring-boot:run
endlocal
