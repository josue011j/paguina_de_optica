<?php

namespace Src\Marco\Infrastructure\Models;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class MarcoFotoEloquentModel extends Model
{
    protected $table = 'marco_fotos';

    protected $fillable = [
        'marco_id',
        'mime',
        'contenido',
    ];

    protected $hidden = [
        'contenido',
    ];

    public function marco(): BelongsTo
    {
        return $this->belongsTo(MarcoEloquentModel::class, 'marco_id');
    }
}
