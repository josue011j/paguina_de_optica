<?php

use App\Http\Controllers\DashboardController;
use App\Http\Controllers\ReportesController;
use Illuminate\Http\RedirectResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Auth;
use Illuminate\Support\Facades\Route;
use Src\Auth\Infrastructure\Models\UserEloquentModel;

Route::get('/', function (): RedirectResponse {
    return redirect()->route(Auth::check() ? 'dashboard' : 'login');
});

Route::get('/movil/entrar', function (Request $request) {
    abort_unless($request->hasValidSignature(), 403);

    $user = UserEloquentModel::findOrFail($request->integer('user'));
    abort_unless($user->activo, 403);

    Auth::guard('web')->login($user);
    $request->session()->regenerate();

    $destino = '/'.ltrim((string) $request->query('to', '/dashboard'), '/');
    $ruta = explode('?', $destino)[0];
    $permitidas = [
        '/dashboard',
        '/pacientes',
        '/marcos',
        '/lunas',
        '/protecciones',
        '/recetas',
        '/ventas',
        '/reportes',
        '/usuarios',
    ];

    if (! in_array($ruta, $permitidas, true)) {
        $destino = '/dashboard';
    }

    return redirect($destino);
})->name('movil.entrar');

Route::middleware('auth')->group(function (): void {
    Route::get('/dashboard', [DashboardController::class, 'index'])->name('dashboard');
});

Route::middleware(['auth', 'role:admin'])->group(function (): void {
    Route::get('/reportes', [ReportesController::class, 'index'])->name('reportes.index');
});
