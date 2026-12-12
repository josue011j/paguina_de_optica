<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('marcos', function (Blueprint $table): void {
            $table->boolean('tiene_foto')->default(false)->after('foto');
        });

        Schema::create('marco_fotos', function (Blueprint $table): void {
            $table->id();
            $table->foreignId('marco_id')->unique()->constrained('marcos')->cascadeOnDelete();
            $table->string('mime', 100);
            $table->longText('contenido');
            $table->timestamps();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('marco_fotos');

        Schema::table('marcos', function (Blueprint $table): void {
            $table->dropColumn('tiene_foto');
        });
    }
};
