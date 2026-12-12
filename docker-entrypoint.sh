#!/bin/sh
set -e

if [ -z "$APP_KEY" ]; then
    echo "ERROR: falta la variable APP_KEY." >&2
    exit 1
fi

if [ -z "$APP_URL" ] && [ -n "$RENDER_EXTERNAL_URL" ]; then
    export APP_URL="$RENDER_EXTERNAL_URL"
fi

php artisan config:cache

echo "Esperando la base de datos..."
intentos=0
until php artisan migrate --force --no-interaction; do
    intentos=$((intentos + 1))

    if [ "$intentos" -ge 15 ]; then
        echo "ERROR: no se pudo conectar a la base de datos." >&2
        exit 1
    fi

    echo "Reintentando en 4 segundos (intento $intentos)..."
    sleep 4
done

php artisan db:seed --class=UserSeeder --force --no-interaction

exec "$@"
