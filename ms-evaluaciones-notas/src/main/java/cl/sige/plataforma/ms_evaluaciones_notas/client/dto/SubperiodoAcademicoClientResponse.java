package cl.sige.plataforma.ms_evaluaciones_notas.client.dto;

import java.time.LocalDate;

public record SubperiodoAcademicoClientResponse(
    Long id,
    Long periodoAcademicoId,
    String nombre,
    LocalDate fechaInicio,
    LocalDate fechaTermino,
    String estado
) {}
