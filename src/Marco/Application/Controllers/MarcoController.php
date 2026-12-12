<?php

namespace Src\Marco\Application\Controllers;

use App\Http\Controllers\Controller;
use Illuminate\Http\RedirectResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Storage;
use Inertia\Inertia;
use Inertia\Response as InertiaResponse;
use Src\Marco\Infrastructure\Models\MarcoEloquentModel;
use Src\Marco\Infrastructure\Requests\StoreMarcoRequest;
use Src\Marco\Infrastructure\Requests\UpdateMarcoRequest;

class MarcoController extends Controller
{
    public function index(Request $request): InertiaResponse
    {
        $search = trim((string) $request->input('search'));
        $marca = (string) $request->input('marca');
        $estado = (string) $request->input('estado');

        $marcos = MarcoEloquentModel::query()
            ->when($search !== '', function ($query) use ($search): void {
                $query->where(function ($query) use ($search): void {
                    $query->where('codigo', 'like', "%{$search}%")
                        ->orWhere('marca', 'like', "%{$search}%")
                        ->orWhere('modelo', 'like', "%{$search}%")
                        ->orWhere('color', 'like', "%{$search}%");
                });
            })
            ->when($marca !== '', fn ($query) => $query->where('marca', $marca))
            ->when($estado === 'activo', fn ($query) => $query->where('activo', true))
            ->when($estado === 'inactivo', fn ($query) => $query->where('activo', false))
            ->when($estado === 'bajo', fn ($query) => $query->whereColumn('stock', '<=', 'stock_minimo'))
            ->when($estado === 'agotado', fn ($query) => $query->where('stock', 0))
            ->orderBy('marca')
            ->orderBy('modelo')
            ->paginate(12)
            ->withQueryString();

        return Inertia::render('Marcos/Index', [
            'marcos' => $marcos,
            'filters' => [
                'search' => $search,
                'marca' => $marca,
                'estado' => $estado,
            ],
            'marcas' => MarcoEloquentModel::query()
                ->select('marca')
                ->distinct()
                ->orderBy('marca')
                ->pluck('marca'),
            'stats' => [
                'total' => MarcoEloquentModel::count(),
                'activos' => MarcoEloquentModel::where('activo', true)->count(),
                'stock' => (int) MarcoEloquentModel::sum('stock'),
                'bajos' => MarcoEloquentModel::whereColumn('stock', '<=', 'stock_minimo')->count(),
            ],
        ]);
    }

    public function create(): InertiaResponse
    {
        return Inertia::render('Marcos/Create');
    }

    public function store(StoreMarcoRequest $request): RedirectResponse
    {
        $marco = MarcoEloquentModel::create(
            $request->safe()->except(['foto', 'eliminar_foto'])
        );

        if ($request->hasFile('foto')) {
            $this->guardarFoto($marco, $request->file('foto'));
        }

        return redirect()
            ->route('marcos.index')
            ->with('success', 'Marco agregado al inventario.');
    }

    public function edit(MarcoEloquentModel $marco): InertiaResponse
    {
        return Inertia::render('Marcos/Edit', [
            'marco' => $marco,
        ]);
    }

    public function update(UpdateMarcoRequest $request, MarcoEloquentModel $marco): RedirectResponse
    {
        $marco->update(
            $request->safe()->except(['foto', 'eliminar_foto'])
        );

        if ($request->hasFile('foto')) {
            $this->guardarFoto($marco, $request->file('foto'));
        } elseif ($request->boolean('eliminar_foto')) {
            $this->eliminarFoto($marco);
        }

        return redirect()
            ->route('marcos.index')
            ->with('success', 'Marco actualizado correctamente.');
    }

    public function destroy(MarcoEloquentModel $marco): RedirectResponse
    {
        if ($marco->ventas()->exists()) {
            return redirect()
                ->back()
                ->with('error', 'No se puede eliminar un marco con ventas registradas. Puedes marcarlo como inactivo.');
        }

        $this->eliminarFoto($marco, guardar: false);

        $marco->delete();

        return redirect()
            ->route('marcos.index')
            ->with('success', 'Marco eliminado del inventario.');
    }

    public function foto(MarcoEloquentModel $marco): Response
    {
        $foto = $marco->fotoArchivo;

        abort_if($foto === null, 404, 'Este marco no tiene foto.');

        return response(base64_decode($foto->contenido), 200, [
            'Content-Type' => $foto->mime,
            'Cache-Control' => 'private, max-age=86400',
        ]);
    }

    /**
     * Guarda la foto del marco en la base de datos.
     */
    private function guardarFoto(MarcoEloquentModel $marco, UploadedFile $archivo): void
    {
        $marco->fotoArchivo()->updateOrCreate([], [
            'mime' => $archivo->getMimeType() ?: 'image/jpeg',
            'contenido' => base64_encode((string) $archivo->get()),
        ]);

        if ($marco->foto) {
            Storage::disk('public')->delete($marco->foto);
        }

        $marco->forceFill([
            'foto' => null,
            'tiene_foto' => true,
        ])->save();
    }

    /**
     * Quita la foto del marco de la base de datos y del disco.
     */
    private function eliminarFoto(MarcoEloquentModel $marco, bool $guardar = true): void
    {
        $marco->fotoArchivo()->delete();

        if ($marco->foto) {
            Storage::disk('public')->delete($marco->foto);
        }

        if ($guardar) {
            $marco->forceFill([
                'foto' => null,
                'tiene_foto' => false,
            ])->save();
        }
    }
}
