CREATE TABLE solicitudes_refuerzo (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    solicitante_id bigint NOT NULL CHECK (solicitante_id > 0),
    estudiante_academico_id bigint NOT NULL CHECK (estudiante_academico_id > 0),
    asignatura_id bigint NOT NULL CHECK (asignatura_id > 0),
    periodo_academico_id bigint NOT NULL CHECK (periodo_academico_id > 0),
    docente_id bigint NOT NULL CHECK (docente_id > 0),
    docente_academico_id bigint NOT NULL CHECK (docente_academico_id > 0),
    motivo text NOT NULL CHECK (char_length(motivo) >= 10),
    tipo_sesion text NOT NULL,
    modalidad_preferida text NOT NULL,
    fecha_preferencia date NOT NULL,
    hora_inicio time NOT NULL,
    hora_fin time NOT NULL CHECK (hora_fin > hora_inicio),
    estado text NOT NULL DEFAULT 'PENDIENTE',
    fecha_solicitud timestamptz NOT NULL DEFAULT transaction_timestamp(),
    fecha_modificacion timestamptz NOT NULL DEFAULT transaction_timestamp()
);

CREATE INDEX solicitudes_solicitante_fecha_idx
    ON solicitudes_refuerzo (solicitante_id, fecha_solicitud DESC, id DESC);

CREATE TABLE outbox_refuerzos (
    mensaje_id uuid PRIMARY KEY,
    solicitud_id bigint NOT NULL REFERENCES solicitudes_refuerzo (id),
    correlacion_id uuid NOT NULL,
    exchange text NOT NULL,
    routing_key text NOT NULL,
    mensaje jsonb NOT NULL,
    fecha_creacion timestamptz NOT NULL DEFAULT transaction_timestamp(),
    fecha_publicacion timestamptz
);
