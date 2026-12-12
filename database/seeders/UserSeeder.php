<?php

namespace Database\Seeders;

use Illuminate\Database\Seeder;
use Src\Auth\Domain\Enums\Role;
use Src\Auth\Infrastructure\Models\UserEloquentModel;

class UserSeeder extends Seeder
{
    /**
     * Crea las cuentas base del sistema sin sobrescribir las existentes.
     */
    public function run(): void
    {
        $usuarios = [
            [
                'name' => 'JOSUE SALVADOR',
                'email' => 'programador@optica.com',
                'role' => Role::Programador->value,
                'telefono' => '0988770909',
                'activo' => true,
                'password' => '$2y$12$vuPycoieCs.T5NDUKmN.2OdqE8Q0VGkXS2HnHsa/ojBl/kCC4im96',
            ],
            [
                'name' => 'ROGER PINARGOTE',
                'email' => 'roger@r-optic.com',
                'role' => Role::Dueno->value,
                'telefono' => '09878948488',
                'activo' => true,
                'password' => '$2y$12$wB6Ll9wb06Hq5nNwwTno2u.BMCAZnVUhTEsNPlrZy7qC327jVthSK',
            ],
            [
                'name' => 'JOSUE SALVADOR',
                'email' => 'josuesalvador@r-opctic.com',
                'role' => Role::Vendedor->value,
                'telefono' => null,
                'activo' => true,
                'password' => '$2y$12$6ahethBP17O.FL9IumbcH.5d.yOjjTgj9Nh1C6KoXgK8M9RNWUIVa',
            ],
        ];

        foreach ($usuarios as $usuario) {
            $datos = $usuario;
            unset($datos['email']);

            UserEloquentModel::query()->firstOrCreate(
                ['email' => $usuario['email']],
                $datos,
            );
        }
    }
}
