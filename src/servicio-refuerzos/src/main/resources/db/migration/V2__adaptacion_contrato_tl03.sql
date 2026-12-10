ALTER TABLE solicitudes_refuerzo
    ADD COLUMN tema text,
    ADD COLUMN comentario text;

-- Adaptación de registros procedentes del modelo anterior.
UPDATE solicitudes_refuerzo
SET tema = LEFT(motivo, 200)
WHERE tema IS NULL;

ALTER TABLE solicitudes_refuerzo
    ALTER COLUMN tema SET NOT NULL,
    ALTER COLUMN fecha_preferencia DROP NOT NULL,
    ALTER COLUMN hora_inicio DROP NOT NULL,
    ALTER COLUMN hora_fin DROP NOT NULL;

ALTER TABLE solicitudes_refuerzo
    DROP CONSTRAINT solicitudes_refuerzo_motivo_check,
    ADD CONSTRAINT solicitud_motivo_valido
        CHECK (char_length(motivo) BETWEEN 1 AND 1000),
    ADD CONSTRAINT solicitud_tema_valido
        CHECK (char_length(tema) BETWEEN 1 AND 200),
    ADD CONSTRAINT solicitud_comentario_valido
        CHECK (comentario IS NULL OR
               char_length(comentario) BETWEEN 1 AND 500);

CREATE TABLE solicitud_participantes (
    solicitud_id bigint NOT NULL
        REFERENCES solicitudes_refuerzo(id),
    estudiante_id bigint NOT NULL
        CHECK (estudiante_id > 0),
    PRIMARY KEY (solicitud_id, estudiante_id)
);

INSERT INTO solicitud_participantes (
    solicitud_id,
    estudiante_id
)
SELECT id, solicitante_id
FROM solicitudes_refuerzo;