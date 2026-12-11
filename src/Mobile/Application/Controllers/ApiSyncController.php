<?php

namespace Src\Mobile\Application\Controllers;

use App\Http\Controllers\Controller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Carbon;
use Illuminate\Validation\ValidationException;
use Src\Auth\Infrastructure\Models\UserEloquentModel;
use Src\Luna\Infrastructure\Models\LunaEloquentModel;
use Src\Marco\Infrastructure\Models\MarcoEloquentModel;
use Src\Paciente\Infrastructure\Models\PacienteEloquentModel;
use Src\Proteccion\Infrastructure\Models\ProteccionEloquentModel;
use Src\Venta\Application\Services\VentaService;
use Src\Venta\Infrastructure\Models\VentaEloquentModel;

class ApiSyncController extends Controller
{
    public function __construct(private readonly VentaService $ventaService) {}

    /**
     * Descarga inicial: catálogos, pacientes y ventas del servidor.
     */
    public function bootstrap(Request $request): JsonResponse
    {
        $this->authorizeMobile($request);

        return response()->json([
            'server_time' => now()->toIso8601String(),
            'marcos' => $this->marcos(),
            'lunas' => $this->lunas(),
            'protecciones' => $this->protecciones(),
            'pacientes' => $this->pacientes(),
            'ventas' => $this->ventas(),
        ]);
    }

    /**
     * Cambios desde una fecha (pacientes y ventas). Los catálogos se envían completos.
     */
    public function cambios(Request $request): JsonResponse
    {
        $this->authorizeMobile($request);

        $data = $request->validate([
            'since' => ['nullable', 'date'],
        ]);

        $since = isset($data['since'])
            ? Carbon::parse($data['since'])
            : Carbon::createFromTimestamp(0);

        return response()->json([
            'server_time' => now()->toIso8601String(),
            'marcos' => $this->marcos(),
            'lunas' => $this->lunas(),
            'protecciones' => $this->protecciones(),
            'pacientes' => $this->pacientes($since),
            'ventas' => $this->ventas($since),
        ]);
    }

    /**
     * Sube pacientes creados sin conexión. Es idempotente por uuid.
     */
    public function pushPacientes(Request $request): JsonResponse
    {
        $this->authorizeMobile($request);

        $payload = $request->validate([
            'pacientes' => ['required', 'array'],
            'pacientes.*.uuid' => ['required', 'uuid'],
            'pacientes.*.nombres' => ['required', 'string', 'max:100'],
            'pacientes.*.apellidos' => ['required', 'string', 'max:100'],
            'pacientes.*.tipo_documento' => ['nullable', 'string', 'max:40'],
            'pacientes.*.numero_documento' => ['required', 'string', 'max:30'],
            'pacientes.*.fecha_nacimiento' => ['nullable', 'date', 'before:today'],
            'pacientes.*.sexo' => ['nullable', 'string', 'max:20'],
            'pacientes.*.telefono' => ['nullable', 'string', 'max:30'],
            'pacientes.*.email' => ['nullable', 'email', 'max:150'],
            'pacientes.*.direccion' => ['nullable', 'string', 'max:200'],
            'pacientes.*.alergias' => ['nullable', 'string', 'max:500'],
            'pacientes.*.observaciones' => ['nullable', 'string', 'max:1000'],
        ]);

        $resultados = [];

        foreach ($payload['pacientes'] as $fila) {
            $resultados[] = $this->guardarPaciente($fila);
        }

        return response()->json(['resultados' => $resultados]);
    }

    /**
     * Sube ventas registradas sin conexión. Es idempotente por uuid.
     */
    public function pushVentas(Request $request): JsonResponse
    {
        $user = $this->authorizeMobile($request);

        if (! $user->role()->permissions()['manageSales']) {
            return response()->json(['message' => 'Tu rol no permite registrar ventas.'], 403);
        }

        $payload = $request->validate([
            'ventas' => ['required', 'array'],
            'ventas.*.uuid' => ['required', 'uuid'],
            'ventas.*.paciente_uuid' => ['required', 'uuid'],
            'ventas.*.luna_id' => ['required', 'integer'],
            'ventas.*.marco_id' => ['nullable', 'integer'],
            'ventas.*.protecciones' => ['nullable', 'array'],
            'ventas.*.protecciones.*' => ['integer'],
            'ventas.*.cantidad' => ['required', 'integer', 'min:1', 'max:99'],
            'ventas.*.descuento' => ['nullable', 'numeric', 'min:0'],
            'ventas.*.metodo_pago' => ['required', 'string', 'max:30'],
            'ventas.*.estado' => ['required', 'string', 'max:30'],
            'ventas.*.fecha' => ['required', 'date'],
            'ventas.*.notas' => ['nullable', 'string'],
        ]);

        $resultados = [];

        foreach ($payload['ventas'] as $fila) {
            $resultados[] = $this->guardarVenta($fila, $user);
        }

        return response()->json(['resultados' => $resultados]);
    }

    /**
     * @param  array<string, mixed>  $fila
     * @return array<string, mixed>
     */
    private function guardarPaciente(array $fila): array
    {
        $paciente = PacienteEloquentModel::withTrashed()->where('uuid', $fila['uuid'])->first();

        if ($paciente) {
            return [
                'uuid' => $fila['uuid'],
                'status' => 'exists',
                'id' => $paciente->id,
                'paciente' => $this->pacientePayload($paciente),
            ];
        }

        $duplicado = PacienteEloquentModel::withTrashed()
            ->where('numero_documento', $fila['numero_documento'])
            ->first();

        if ($duplicado) {
            return [
                'uuid' => $fila['uuid'],
                'status' => 'duplicate',
                'exists_uuid' => $duplicado->uuid,
                'id' => $duplicado->id,
                'error' => 'Ese documento ya está registrado en el servidor.',
            ];
        }

        $datos = [
            'uuid' => $fila['uuid'],
            'nombres' => $fila['nombres'],
            'apellidos' => $fila['apellidos'],
            'tipo_documento' => $fila['tipo_documento'] ?? 'Cédula de identidad',
            'numero_documento' => $fila['numero_documento'],
            'fecha_nacimiento' => $fila['fecha_nacimiento'] ?? null,
            'sexo' => $fila['sexo'] ?? null,
            'telefono' => $fila['telefono'] ?? null,
            'email' => $fila['email'] ?? null,
            'direccion' => $fila['direccion'] ?? null,
            'alergias' => $fila['alergias'] ?? null,
            'observaciones' => $fila['observaciones'] ?? null,
            'activo' => true,
        ];

        $paciente = PacienteEloquentModel::create($datos);

        return [
            'uuid' => $fila['uuid'],
            'status' => 'created',
            'id' => $paciente->id,
            'paciente' => $this->pacientePayload($paciente),
        ];
    }

    /**
     * @param  array<string, mixed>  $fila
     * @return array<string, mixed>
     */
    private function guardarVenta(array $fila, UserEloquentModel $vendedor): array
    {
        $existente = VentaEloquentModel::where('uuid', $fila['uuid'])->first();

        if ($existente) {
            return [
                'uuid' => $fila['uuid'],
                'status' => 'exists',
                'id' => $existente->id,
                'codigo' => $existente->codigo,
                'numero_factura' => $existente->numero_factura,
                'total' => (float) $existente->total,
            ];
        }

        $paciente = PacienteEloquentModel::where('uuid', $fila['paciente_uuid'])->first();

        if (! $paciente) {
            return [
                'uuid' => $fila['uuid'],
                'status' => 'error',
                'error' => 'El paciente no existe en el servidor. Sube primero el paciente.',
            ];
        }

        try {
            $venta = $this->ventaService->registrar([
                'uuid' => $fila['uuid'],
                'paciente_id' => $paciente->id,
                'marco_id' => $fila['marco_id'] ?? null,
                'luna_id' => $fila['luna_id'],
                'protecciones' => $fila['protecciones'] ?? [],
                'cantidad' => $fila['cantidad'],
                'descuento' => $fila['descuento'] ?? 0,
                'metodo_pago' => $fila['metodo_pago'],
                'estado' => $fila['estado'],
                'fecha' => $fila['fecha'],
                'notas' => $fila['notas'] ?? null,
            ], $vendedor);
        } catch (ValidationException $exception) {
            return [
                'uuid' => $fila['uuid'],
                'status' => 'error',
                'error' => collect($exception->errors())->flatten()->first() ?? 'No se pudo registrar la venta.',
            ];
        }

        return [
            'uuid' => $fila['uuid'],
            'status' => 'created',
            'id' => $venta->id,
            'codigo' => $venta->codigo,
            'numero_factura' => $venta->numero_factura,
            'total' => (float) $venta->total,
        ];
    }

    private function authorizeMobile(Request $request): UserEloquentModel
    {
        /** @var UserEloquentModel $user */
        $user = $request->user();

        abort_if(! $user, 401, 'No autenticado.');

        if (! $user->activo) {
            abort(403, 'Tu cuenta está desactivada.');
        }

        return $user;
    }

    /**
     * @return array<int, array<string, mixed>>
     */
    private function marcos(): array
    {
        return MarcoEloquentModel::query()
            ->activos()
            ->orderBy('marca')
            ->get()
            ->map(fn (MarcoEloquentModel $marco): array => [
                'id' => $marco->id,
                'codigo' => $marco->codigo,
                'marca' => $marco->marca,
                'modelo' => $marco->modelo,
                'nombre_completo' => $marco->nombre_completo,
                'color' => $marco->color,
                'precio' => (float) $marco->precio,
                'stock' => $marco->stock,
                'foto_url' => $marco->foto_url,
            ])
            ->all();
    }

    /**
     * @return array<int, array<string, mixed>>
     */
    private function lunas(): array
    {
        return LunaEloquentModel::query()
            ->activas()
            ->orderBy('nombre')
            ->get()
            ->map(fn (LunaEloquentModel $luna): array => [
                'id' => $luna->id,
                'nombre' => $luna->nombre,
                'tipo' => $luna->tipo,
                'tipo_label' => $luna->tipo_label,
                'precio' => (float) $luna->precio,
            ])
            ->all();
    }

    /**
     * @return array<int, array<string, mixed>>
     */
    private function protecciones(): array
    {
        return ProteccionEloquentModel::query()
            ->activas()
            ->orderBy('nombre')
            ->get()
            ->map(fn (ProteccionEloquentModel $proteccion): array => [
                'id' => $proteccion->id,
                'nombre' => $proteccion->nombre,
                'precio' => (float) $proteccion->precio,
            ])
            ->all();
    }

    /**
     * @return array<int, array<string, mixed>>
     */
    private function pacientes(?Carbon $since = null): array
    {
        return PacienteEloquentModel::query()
            ->withTrashed()
            ->when($since, fn ($query) => $query->where('updated_at', '>=', $since))
            ->orderBy('apellidos')
            ->limit(2000)
            ->get()
            ->map(fn (PacienteEloquentModel $paciente): array => $this->pacientePayload($paciente))
            ->all();
    }

    /**
     * @return array<int, array<string, mixed>>
     */
    private function ventas(?Carbon $since = null): array
    {
        return VentaEloquentModel::query()
            ->with(['paciente', 'marco', 'luna', 'protecciones'])
            ->when($since, fn ($query) => $query->where('updated_at', '>=', $since))
            ->latest('id')
            ->limit(1000)
            ->get()
            ->map(fn (VentaEloquentModel $venta): array => [
                'uuid' => $venta->uuid,
                'id' => $venta->id,
                'codigo' => $venta->codigo,
                'numero_factura' => $venta->numero_factura,
                'paciente_uuid' => $venta->paciente?->uuid,
                'paciente_nombre' => $venta->paciente?->nombre_completo,
                'marco' => $venta->marco?->nombre_completo,
                'luna' => $venta->luna?->nombre,
                'protecciones' => $venta->protecciones->pluck('nombre')->all(),
                'cantidad' => $venta->cantidad,
                'subtotal' => (float) $venta->subtotal,
                'descuento' => (float) $venta->descuento,
                'total' => (float) $venta->total,
                'base_imponible' => $venta->base_imponible,
                'iva' => $venta->iva,
                'metodo_pago' => $venta->metodo_pago,
                'estado' => $venta->estado,
                'fecha' => $venta->fecha?->toDateString(),
                'notas' => $venta->notas,
                'updated_at' => $venta->updated_at?->toIso8601String(),
            ])
            ->all();
    }

    /**
     * @return array<string, mixed>
     */
    private function pacientePayload(PacienteEloquentModel $paciente): array
    {
        return [
            'uuid' => $paciente->uuid,
            'id' => $paciente->id,
            'nombres' => $paciente->nombres,
            'apellidos' => $paciente->apellidos,
            'nombre_completo' => $paciente->nombre_completo,
            'tipo_documento' => $paciente->tipo_documento,
            'numero_documento' => $paciente->numero_documento,
            'fecha_nacimiento' => $paciente->fecha_nacimiento,
            'sexo' => $paciente->sexo,
            'telefono' => $paciente->telefono,
            'email' => $paciente->email,
            'direccion' => $paciente->direccion,
            'alergias' => $paciente->alergias,
            'observaciones' => $paciente->observaciones,
            'activo' => (bool) $paciente->activo,
            'deleted_at' => $paciente->deleted_at?->toIso8601String(),
            'updated_at' => $paciente->updated_at?->toIso8601String(),
        ];
    }
}
