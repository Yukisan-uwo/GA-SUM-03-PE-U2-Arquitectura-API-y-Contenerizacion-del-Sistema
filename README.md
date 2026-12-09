# GA-SUM-03 — PE-U2: Arquitectura, API y Contenerización del Sistema

## Datos generales

- **Asignatura:** Aplicaciones Distribuidas.
- **Equipo:** CGMZ.
- **Sistema:** Sistema de Gestión de Refuerzos Académicos (SGRA).
- **Semana:** 7.

## Integrantes

| Integrante | Responsabilidad |
|---|---|
| Zambrano Párraga Luis Mario | Implementación del microservicio y experimento B1 |
| Calderón Saltos Joseph Alexander | Infraestructura y experimento B2 |
| García Sangoquiza Roger Steven | Escalabilidad y experimento B3 |
| Mera Jumbo Allison Michelle | Validación del API y procesamiento de resultados |

## Código base

Se utiliza como punto de partida la implementación correspondiente a la entrega 2 del PFC-SGRA.

- Repositorio: https://github.com/Yukisan-uwo/PFC-SGRA
- Commit base: `7340cdd5ddfc9d43efe3e1d397d76b8ae26407d3`
- Contrato de referencia del PFC: https://github.com/Yukisan-uwo/PFC-SGRA/blob/7340cdd5ddfc9d43efe3e1d397d76b8ae26407d3/api/openapi.yaml 

## Experimentos

- B1: efecto del multi-stage build.
- B2: recuperación ante fallos.
- B3: escalado horizontal.

## Estructura del repositorio

- `src/`: código de los microservicios.
- `gateway/`: API Gateway.
- `docker/`: configuración de infraestructura.
- `experimentos/`: scripts experimentales.
- `data/`: datos crudos de los experimentos.
- `analysis/`: procesamiento de resultados, tablas y gráficos.
- `docs/`: contrato de la práctica e informe LaTeX.
- `evidencias/`: capturas de ejecución.