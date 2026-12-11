<?php

namespace Tests\Feature;

use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Str;
use Src\Auth\Infrastructure\Models\UserEloquentModel;
use Src\Luna\Infrastructure\Models\LunaEloquentModel;
use Src\Marco\Infrastructure\Models\MarcoEloquentModel;
use Src\Paciente\Infrastructure\Models\PacienteEloquentModel;
use Src\Venta\Infrastructure\Models\VentaEloquentModel;
use Tests\TestCase;

class MobileSyncTest extends TestCase
{
    use RefreshDatabase;

    public function test_mobile_login_returns_token_and_user(): void
    {
        $user = UserEloquentModel::factory()->vendedor()->create([
            'email' => 'movil@optica.com',
            'password' => 'secreto123',
        ]);

        $response = $this->postJson('/api/login', [
            'email' => 'movil@optica.com',
            'password' => 'secreto123',
            'device_name' => 'android-test',
        ]);

        $response->assertOk()
            ->assertJsonPath('user.email', 'movil@optica.com')
            ->assertJsonStructure(['token', 'user' => ['id', 'name', 'role', 'permissions']]);

        $this->assertDatabaseHas('personal_access_tokens', [
            'tokenable_id' => $user->id,
            'name' => 'android-test',
        ]);
    }

    public function test_mobile_login_rejects_wrong_password(): void
    {
        UserEloquentModel::factory()->vendedor()->create([
            'email' => 'movil@optica.com',
            'password' => 'secreto123',
        ]);

        $this->postJson('/api/login', [
            'email' => 'movil@optica.com',
            'password' => 'incorrecta',
        ])->assertStatus(422)->assertJsonValidationErrors('email');
    }

    public function test_bootstrap_returns_catalogs_and_patients(): void
    {
        $user = UserEloquentModel::factory()->vendedor()->create();
        MarcoEloquentModel::factory()->create(['precio' => 50, 'stock' => 4]);
        LunaEloquentModel::factory()->create(['precio' => 25]);
        PacienteEloquentModel::factory()->create(['nombres' => 'Ana']);

        $this->actingAs($user, 'sanctum')
            ->getJson('/api/sync/bootstrap')
            ->assertOk()
            ->assertJsonCount(1, 'marcos')
            ->assertJsonCount(1, 'lunas')
            ->assertJsonCount(1, 'pacientes')
            ->assertJsonStructure([
                'server_time',
                'marcos' => [['id', 'nombre_completo', 'precio', 'stock']],
                'pacientes' => [['uuid', 'nombre_completo', 'numero_documento']],
            ]);
    }

    public function test_offline_patient_and_sale_are_uploaded_and_idempotent(): void
    {
        $vendedor = UserEloquentModel::factory()->vendedor()->create();
        $luna = LunaEloquentModel::factory()->create(['precio' => 40]);
        $marco = MarcoEloquentModel::factory()->create(['precio' => 60, 'stock' => 5]);

        $pacienteUuid = (string) Str::uuid();

        $this->actingAs($vendedor, 'sanctum')
            ->postJson('/api/sync/pacientes', [
                'pacientes' => [[
                    'uuid' => $pacienteUuid,
                    'nombres' => 'Carlos',
                    'apellidos' => 'Mendoza',
                    'numero_documento' => '1712345678',
                    'tipo_documento' => 'Cédula de identidad',
                ]],
            ])
            ->assertOk()
            ->assertJsonPath('resultados.0.status', 'created');

        $ventaUuid = (string) Str::uuid();
        $payload = [
            'ventas' => [[
                'uuid' => $ventaUuid,
                'paciente_uuid' => $pacienteUuid,
                'marco_id' => $marco->id,
                'luna_id' => $luna->id,
                'cantidad' => 1,
                'metodo_pago' => 'efectivo',
                'estado' => 'pendiente',
                'fecha' => now()->toDateString(),
            ]],
        ];

        $this->actingAs($vendedor, 'sanctum')
            ->postJson('/api/sync/ventas', $payload)
            ->assertOk()
            ->assertJsonPath('resultados.0.status', 'created');

        $paciente = PacienteEloquentModel::where('uuid', $pacienteUuid)->firstOrFail();
        $this->assertSame('Carlos Mendoza', $paciente->nombre_completo);
        $this->assertSame(4, $marco->fresh()->stock);

        $this->actingAs($vendedor, 'sanctum')
            ->postJson('/api/sync/ventas', $payload)
            ->assertOk()
            ->assertJsonPath('resultados.0.status', 'exists');

        $this->assertSame(1, VentaEloquentModel::query()->count());
        $this->assertSame(4, $marco->fresh()->stock);
        $this->assertSame(100.0, (float) VentaEloquentModel::query()->firstOrFail()->total);
    }

    public function test_sale_upload_is_blocked_for_optometrista(): void
    {
        $optometrista = UserEloquentModel::factory()->optometrista()->create();

        $this->actingAs($optometrista, 'sanctum')
            ->postJson('/api/sync/ventas', ['ventas' => []])
            ->assertStatus(403);
    }

    public function test_web_session_link_logs_the_user_into_the_web_app(): void
    {
        $user = UserEloquentModel::factory()->vendedor()->create();

        $url = $this->actingAs($user, 'sanctum')
            ->postJson('/api/web-session', ['to' => '/pacientes'])
            ->assertOk()
            ->json('url');

        $this->assertIsString($url);
        $this->assertStringContainsString('/movil/entrar', $url);

        $this->get($url)->assertRedirect('/pacientes');
        $this->assertAuthenticatedAs($user, 'web');
    }

    public function test_web_session_link_cannot_redirect_outside_the_app(): void
    {
        $user = UserEloquentModel::factory()->vendedor()->create();

        $url = $this->actingAs($user, 'sanctum')
            ->postJson('/api/web-session', ['to' => 'https://sitio-malicioso.com'])
            ->assertOk()
            ->json('url');

        $this->get($url)->assertRedirect('/dashboard');
    }

    public function test_web_session_link_requires_a_valid_signature(): void
    {
        $user = UserEloquentModel::factory()->vendedor()->create();

        $this->get('/movil/entrar?user='.$user->id.'&to=/dashboard')
            ->assertForbidden();
    }
}
