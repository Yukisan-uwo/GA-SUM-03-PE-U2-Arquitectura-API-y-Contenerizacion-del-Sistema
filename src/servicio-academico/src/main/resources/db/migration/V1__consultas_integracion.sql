CREATE TABLE consultas_integracion (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    correlacion_id uuid NOT NULL,
    operacion text NOT NULL,
    estudiante_academico_id bigint,
    asignatura_academica_id bigint,
    periodo_academico_id bigint,
    fecha_ejecucion timestamptz NOT NULL DEFAULT clock_timestamp(),
    resultado text NOT NULL
);

CREATE INDEX consultas_integracion_correlacion_idx ON consultas_integracion (correlacion_id);
