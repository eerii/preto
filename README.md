# Preto

API REST de autoconsumo colectivo de proximidade, feita para a materia de Enxeñaría de Servizos.
É un traballo académico e nada do que hai aquí vale como asesoramento xurídico.

## Arranque

```sh
ns bin/pg start
ns ./gradlew bootRun
```

O perfil `dev` crea a comunidade de exemplo con 25 puntos e os seus códigos. Cando a API
estea lista, abren estes dous:

- `/mapa/` para o plano en UTM 29N
- `/scalar` para probar as operacións

Tamén responden `/actuator/health` e `/v3/api-docs`.

O cálculo opcional vai nun módulo aparte, `ns ./gradlew :calc:bootRun`, no porto 8081. Se non
está a correr, o reparto queda en `EN_COLA` e a API calcula un respaldo local.

## Como se entra

Non hai usuarios nin contrasinais. Cada comunidade ten tres códigos opacos e cada punto de
subministro ten o seu. O seed crea estes:

| Código | Serve para |
|---|---|
| `xestion-demo` | ler e escribir na comunidade de exemplo |
| `consulta-demo` | só lectura |
| `recuperacion-demo` | rotar os códigos da comunidade |
| `punto01` … `punto25` | ver un punto e as súas lecturas |

O xeito curto é mandar o código en cada petición:

```sh
curl -H 'Authorization: Codigo xestion-demo' localhost:8080/comunidades
```

Para Scalar ou para calquera cliente é máis cómodo cambialo por un token de dúas horas:

```sh
curl -X POST localhost:8080/codigos/sesion \
  -H 'Content-Type: application/json' \
  -d '{"codigo": "xestion-demo"}'
```

A resposta trae o token. Úsao como `Authorization: Bearer <token>`.

Se un código se filtra, rótao con
`POST /comunidades/{id}/codigos/{tipo}/rotacion` e a clave de recuperación. Os tokens do
código vello deixan de valer.

## Tests

```sh
ns bin/pg start
ns ./gradlew test
ns bin/pg stop
```

Usan `preto_test`, que crea `bin/pg init`. Cada test vai nunha transacción, así que non
deixan nada detrás.
