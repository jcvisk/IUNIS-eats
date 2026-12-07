
-- Agregar el tipo de servicio a cada periodo.
ALTER TABLE public.periodo_servicio
    ADD COLUMN tipo_servicio VARCHAR(20);

-- Clasificar el periodo existente como ALMUERZO.
UPDATE public.periodo_servicio
SET tipo_servicio = 'ALMUERZO'
WHERE id_periodo = 1;

-- Hacer obligatorio el tipo de servicio.
ALTER TABLE public.periodo_servicio
    ALTER COLUMN tipo_servicio SET NOT NULL;

-- Permitir únicamente DESAYUNO o ALMUERZO.
ALTER TABLE public.periodo_servicio
    ADD CONSTRAINT chk_periodo_tipo_servicio
        CHECK (tipo_servicio IN ('DESAYUNO', 'ALMUERZO'));

-- Evitar dos periodos del mismo tipo en una fecha.
ALTER TABLE public.periodo_servicio
    ADD CONSTRAINT uq_periodo_fecha_tipo
        UNIQUE (fecha, tipo_servicio);
