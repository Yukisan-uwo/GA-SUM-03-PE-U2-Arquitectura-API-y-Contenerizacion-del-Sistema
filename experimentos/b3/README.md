# Balanceo y preparación de B3

## Arquitectura

Se conserva el Gateway como punto de entrada con validación JWT y límite por
usuario. Nginx distribuye las solicitudes hacia Refuerzos con round-robin.
PostgreSQL y la validación JWT del microservicio no cambian. Refuerzos no
publica puertos del host ni utiliza nombres fijos de contenedor.

El archivo adicional `compose.escalado.yml` evita modificar el Compose base.
Nginx utiliza el DNS de Docker y actualiza las direcciones cada cinco segundos;
tras cambiar el número de réplicas debe esperarse a su disponibilidad y a la
actualización DNS antes de probar. Los logs identifican cada destino mediante
`upstream=IP:puerto`; no basta con observar tres contenedores para demostrar balanceo.

## Requisitos

Docker Engine o Docker Desktop con Compose, configuración `.env` del proyecto
y los archivos del bloque presentes en la raíz del repositorio.
Los comandos siguientes son compatibles con fish.

```fish
docker compose -f docker-compose.yml -f compose.escalado.yml config --quiet
docker compose -f docker-compose.yml -f compose.escalado.yml up -d --build --wait --wait-timeout 300 --scale servicio-refuerzos=1
docker compose -f docker-compose.yml -f compose.escalado.yml ps
```

Para pasar a tres réplicas:

```fish
docker compose -f docker-compose.yml -f compose.escalado.yml up -d --wait --wait-timeout 300 --scale servicio-refuerzos=3
```

El Gateway mantiene el puerto definido en `.env`. Los endpoints y el mecanismo
de obtención del token no cambian. Se deben comprobar una petición autenticada
exitosa y el rechazo sin token antes de medir.

## Límite experimental

El valor predeterminado es 60 solicitudes por usuario en una ventana de 60
segundos. El límite de inicio de sesión sigue siendo cinco intentos por IP;
no se modifica ni se debe solicitar un token por cada petición de carga.

Solo durante B3 se utiliza 10000 en ambas configuraciones. En fish:

```fish
env SGRA_RATE_LIMIT_USUARIO=10000 docker compose -f docker-compose.yml -f compose.escalado.yml up -d --build --wait --wait-timeout 300 --scale servicio-refuerzos=1
```

El mismo prefijo debe utilizarse para el despliegue con tres réplicas.
El valor se transmite al Gateway mediante el archivo adicional de Compose;
no requiere cambiar `.env.example`. Los valores inválidos o menores que uno
impiden iniciar el Gateway en lugar de desactivar el control.

Al terminar, si no se definió la variable en `.env` ni en el entorno:

```fish
docker compose -f docker-compose.yml -f compose.escalado.yml up -d --wait --wait-timeout 300 --scale servicio-refuerzos=1
```

Si se configuró en `.env`, debe restablecerse allí a 60. Puede comprobarse el valor
sin mostrar secretos:

```fish
docker compose -f docker-compose.yml -f compose.escalado.yml exec api-gateway printenv SGRA_RATE_LIMIT_USUARIO
```

## Comprobación de distribución

Identificar las IP de las réplicas:

```fish
for contenedor in (docker compose -f docker-compose.yml -f compose.escalado.yml ps -q servicio-refuerzos)
    docker inspect --format '{{.Name}} {{range $nombre, $red := .NetworkSettings.Networks}}{{$nombre}}={{$red.IPAddress}} {{end}}' $contenedor
end
docker compose -f docker-compose.yml -f compose.escalado.yml logs --no-color --since 2m balanceador-refuerzos
```

Después de enviar peticiones autenticadas, contrastar los destinos `upstream`
con las IP de la red `sgra-interna`. Deben observarse las tres IP y respuestas
exitosas. No registrar tokens ni subir `.env`, logs de autenticación o
configuraciones expandidas que contengan secretos.

## Estado

La integración local se comprobó con una y tres réplicas: login HTTP 200,
rechazo HTTP 401 sin token y con token inválido, y consulta HTTP 200 con JWT
válido. Con tres réplicas, 30 consultas autenticadas produjeron 30 respuestas
HTTP 200 y los logs de Nginx registraron 10 solicitudes hacia cada réplica.
Esta verificación no es el experimento B3 ni acredita el despliegue de RabbitMQ
y Portainer. La prueba de salud de Nginx solo verifica el balanceador.

El [protocolo B3](protocolo.md) fija la hipótesis, condiciones y orden de las
seis corridas antes de medir. `medir_b3.py` ejecuta una corrida con hey v0.1.5,
conserva sus salidas y genera el CSV compatible con el análisis del proyecto.
`test_medir_b3.py` comprueba el parser con entradas sintéticas, no experimentales.
Las mediciones B3 y sus conclusiones cuantificadas siguen pendientes.

## Uso de inteligencia artificial

Se utilizó asistencia de IA para preparar la configuración de balanceo, 
preparar el protocolo, el script de carga y el parser.
