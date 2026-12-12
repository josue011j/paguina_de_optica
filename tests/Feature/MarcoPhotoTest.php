<?php

namespace Tests\Feature;

use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Storage;
use Src\Auth\Infrastructure\Models\UserEloquentModel;
use Src\Marco\Infrastructure\Models\MarcoEloquentModel;
use Tests\TestCase;

class MarcoPhotoTest extends TestCase
{
    use RefreshDatabase;

    protected function setUp(): void
    {
        parent::setUp();

        Storage::fake('public');
    }

    /**
     * @return array<string, mixed>
     */
    private function marcoPayload(array $overrides = []): array
    {
        return [
            'codigo' => 'M-9001',
            'marca' => 'Ray-Ban',
            'modelo' => 'RB2140',
            'color' => 'Negro',
            'material' => 'Acetato',
            'forma' => 'Rectangular',
            'talla' => 'Adulto',
            'precio' => 499,
            'stock' => 5,
            'stock_minimo' => 2,
            'descripcion' => 'Marco de prueba',
            'activo' => true,
            ...$overrides,
        ];
    }

    private function foto(string $name = 'marco.png'): UploadedFile
    {
        return UploadedFile::fake()->createWithContent($name, $this->pngBytes());
    }

    private function pngBytes(): string
    {
        return base64_decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==');
    }

    public function test_admin_can_upload_a_photo_when_creating_a_marco(): void
    {
        $admin = UserEloquentModel::factory()->dueno()->create();

        $this->actingAs($admin)
            ->post(route('marcos.store'), $this->marcoPayload([
                'foto' => $this->foto('marco.png'),
            ]))
            ->assertRedirect(route('marcos.index'));

        $marco = MarcoEloquentModel::query()->firstOrFail();

        $this->assertTrue($marco->tiene_foto);
        $this->assertNull($marco->foto);
        $this->assertStringContainsString("/marcos/{$marco->id}/foto", (string) $marco->foto_url);

        $this->assertDatabaseHas('marco_fotos', [
            'marco_id' => $marco->id,
            'mime' => 'image/png',
        ]);
        $this->assertSame($this->pngBytes(), base64_decode($marco->fotoArchivo()->firstOrFail()->contenido));
    }

    public function test_the_photo_is_served_from_the_database(): void
    {
        $admin = UserEloquentModel::factory()->dueno()->create();

        $this->actingAs($admin)->post(route('marcos.store'), $this->marcoPayload([
            'foto' => $this->foto('marco.png'),
        ]));

        $marco = MarcoEloquentModel::query()->firstOrFail();

        $response = $this->actingAs($admin)->get(route('marcos.foto', $marco));

        $response->assertOk();
        $response->assertHeader('Content-Type', 'image/png');
        $this->assertSame($this->pngBytes(), $response->getContent());
    }

    public function test_guests_cannot_see_the_photo(): void
    {
        $admin = UserEloquentModel::factory()->dueno()->create();

        $this->actingAs($admin)->post(route('marcos.store'), $this->marcoPayload([
            'foto' => $this->foto('marco.png'),
        ]));

        $marco = MarcoEloquentModel::query()->firstOrFail();

        auth()->logout();

        $this->get(route('marcos.foto', $marco))->assertRedirect(route('login'));
    }

    public function test_marco_without_photo_returns_not_found(): void
    {
        $admin = UserEloquentModel::factory()->dueno()->create();

        $this->actingAs($admin)->post(route('marcos.store'), $this->marcoPayload());

        $marco = MarcoEloquentModel::query()->firstOrFail();

        $this->actingAs($admin)->get(route('marcos.foto', $marco))->assertNotFound();
        $this->assertNull($marco->foto_url);
    }

    public function test_replacing_the_photo_overwrites_the_stored_image(): void
    {
        $admin = UserEloquentModel::factory()->dueno()->create();

        $this->actingAs($admin)->post(route('marcos.store'), $this->marcoPayload([
            'foto' => $this->foto('original.png'),
        ]));

        $marco = MarcoEloquentModel::query()->firstOrFail();

        $this->actingAs($admin)->put(route('marcos.update', $marco), $this->marcoPayload([
            'foto' => UploadedFile::fake()->createWithContent('nueva.png', $this->pngBytes().'nueva'),
        ]))->assertRedirect(route('marcos.index'));

        $this->assertDatabaseCount('marco_fotos', 1);
        $this->assertTrue($marco->fresh()->tiene_foto);
    }

    public function test_admin_can_remove_the_photo(): void
    {
        $admin = UserEloquentModel::factory()->dueno()->create();

        $this->actingAs($admin)->post(route('marcos.store'), $this->marcoPayload([
            'foto' => $this->foto('marco.png'),
        ]));

        $marco = MarcoEloquentModel::query()->firstOrFail();

        $this->actingAs($admin)->put(route('marcos.update', $marco), $this->marcoPayload([
            'eliminar_foto' => true,
        ]))->assertRedirect(route('marcos.index'));

        $marco->refresh();

        $this->assertFalse($marco->tiene_foto);
        $this->assertNull($marco->foto_url);
        $this->assertDatabaseCount('marco_fotos', 0);
    }

    public function test_only_images_are_accepted_as_photo(): void
    {
        $admin = UserEloquentModel::factory()->dueno()->create();

        $this->actingAs($admin)
            ->post(route('marcos.store'), $this->marcoPayload([
                'foto' => UploadedFile::fake()->create('documento.pdf', 120, 'application/pdf'),
            ]))
            ->assertSessionHasErrors('foto');

        $this->assertDatabaseCount('marcos', 0);
    }

    public function test_vendedor_cannot_upload_frame_photos(): void
    {
        $vendedor = UserEloquentModel::factory()->vendedor()->create();

        $this->actingAs($vendedor)
            ->post(route('marcos.store'), $this->marcoPayload([
                'foto' => $this->foto('marco.png'),
            ]))
            ->assertForbidden();

        $this->assertDatabaseCount('marcos', 0);
    }
}
