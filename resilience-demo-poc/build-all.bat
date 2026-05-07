@echo off
setlocal enabledelayedexpansion

:: 1. Define your service names (space-separated)
set services=service-a service-b service-c

echo [INFO] Starting build process from the 'poc' root...

:: 2. Loop through each service folder
for %%s in (%services%) do (
    echo.
    echo ----------------------------------------------------
    echo [PROCESS] Building Service: %%s
    echo ----------------------------------------------------

    :: 3. Navigate into the service folder
    pushd services\%%s

    echo [STEP 1] Running Maven Clean Install...
    call mvn clean install
    if !errorlevel! neq 0 (
        echo [ERROR] Maven build failed for %%s. Aborting.
        popd
        exit /b !errorlevel!
    )

    :: 4. Build Docker Image using the local context
    echo [STEP 2] Building Docker Image: %%s:3.0
    docker build -t %%s:3.0 .
    if !errorlevel! neq 0 (
        echo [ERROR] Docker build failed for %%s. Aborting.
        popd
        exit /b !errorlevel!
    )

    :: 5. Return to the 'poc' root automatically
    popd
    echo [SUCCESS] Finished building %%s
)

echo.
echo ====================================================
echo [DONE] All services built and containerized!
echo ====================================================
pause
