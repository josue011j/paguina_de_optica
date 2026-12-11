<?php

namespace Src\Mobile\Application\Controllers;

use App\Http\Controllers\Controller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\URL;
use Illuminate\Validation\ValidationException;
use Src\Auth\Infrastructure\Models\UserEloquentModel;

class ApiAuthController extends Controller
{
    public function login(Request $request): JsonResponse
    {
        $data = $request->validate([
            'email' => ['required', 'email', 'max:150'],
            'password' => ['required', 'string'],
            'device_name' => ['nullable', 'string', 'max:100'],
        ]);

        $user = UserEloquentModel::query()
            ->where('email', $data['email'])
            ->first();

        if (! $user || ! Hash::check($data['password'], $user->password)) {
            throw ValidationException::withMessages([
                'email' => 'El correo o la contraseña no son correctos.',
            ]);
        }

        if (! $user->activo) {
            throw ValidationException::withMessages([
                'email' => 'Tu cuenta está desactivada. Contacta al administrador.',
            ]);
        }

        $token = $user->createToken($data['device_name'] ?? 'android');

        return response()->json([
            'token' => $token->plainTextToken,
            'user' => $this->userPayload($user),
        ]);
    }

    public function me(Request $request): JsonResponse
    {
        return response()->json([
            'user' => $this->userPayload($request->user()),
        ]);
    }

    public function logout(Request $request): JsonResponse
    {
        $request->user()->currentAccessToken()?->delete();

        return response()->json(['message' => 'Sesión cerrada.']);
    }

    /**
     * Genera un enlace firmado para abrir la web dentro de la app con la sesión iniciada.
     */
    public function webSession(Request $request): JsonResponse
    {
        $user = $request->user();

        abort_if(! $user || ! $user->activo, 403, 'Tu cuenta no está disponible.');

        URL::forceRootUrl($request->root());

        return response()->json([
            'url' => URL::temporarySignedRoute('movil.entrar', now()->addMinutes(10), [
                'user' => $user->id,
                'to' => (string) $request->input('to', '/dashboard'),
            ]),
        ]);
    }

    /**
     * @return array<string, mixed>
     */
    private function userPayload(UserEloquentModel $user): array
    {
        return [
            'id' => $user->id,
            'name' => $user->name,
            'email' => $user->email,
            'role' => $user->role,
            'role_label' => $user->role()->label(),
            'permissions' => $user->role()->permissions(),
        ];
    }
}
