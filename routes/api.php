<?php

use Illuminate\Support\Facades\Route;
use Src\Mobile\Application\Controllers\ApiAuthController;
use Src\Mobile\Application\Controllers\ApiSyncController;

Route::post('/login', [ApiAuthController::class, 'login']);

Route::middleware('auth:sanctum')->group(function (): void {
    Route::get('/me', [ApiAuthController::class, 'me']);
    Route::post('/logout', [ApiAuthController::class, 'logout']);
    Route::post('/web-session', [ApiAuthController::class, 'webSession']);

    Route::get('/sync/bootstrap', [ApiSyncController::class, 'bootstrap']);
    Route::get('/sync/cambios', [ApiSyncController::class, 'cambios']);
    Route::post('/sync/pacientes', [ApiSyncController::class, 'pushPacientes']);
    Route::post('/sync/ventas', [ApiSyncController::class, 'pushVentas']);
});
