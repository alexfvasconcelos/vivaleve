@echo off
setlocal

REM ==============================================================
REM  Envia o repositorio para o GitHub
REM  Repositorio remoto: https://github.com/alexfvasconcelos/plansystem.git
REM ==============================================================

cd /d "%~dp0"

set REMOTE_URL=https://github.com/alexfvasconcelos/plansystem.git

echo.
echo === Verificando repositorio Git ===
if not exist ".git" (
    echo Repositorio nao inicializado. Executando "git init"...
    git init
    if errorlevel 1 goto :erro
)

echo.
echo === Adicionando arquivos ===
git add -A
if errorlevel 1 goto :erro

echo.
echo === Criando commit ===
git commit -m "Envio inicial do PlanSystem"
if errorlevel 1 (
    echo Nenhuma alteracao para commitar ou commit ja existente. Continuando...
)

echo.
echo === Configurando remote origin ===
git remote get-url origin >nul 2>&1
if errorlevel 1 (
    git remote add origin %REMOTE_URL%
) else (
    echo Remote origin ja existe. Atualizando URL...
    git remote set-url origin %REMOTE_URL%
)
if errorlevel 1 goto :erro

echo.
echo === Renomeando branch para main ===
git branch -M main
if errorlevel 1 goto :erro

echo.
echo === Enviando para o GitHub (git push -u origin main) ===
git push -u origin main
if errorlevel 1 goto :erro

echo.
echo === CONCLUIDO com sucesso! ===
goto :fim

:erro
echo.
echo *** Ocorreu um erro durante o processo. Verifique as mensagens acima. ***

:fim
echo.
pause
endlocal
