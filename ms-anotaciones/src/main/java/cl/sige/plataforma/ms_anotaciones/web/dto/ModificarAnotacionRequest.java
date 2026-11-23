package cl.sige.plataforma.ms_anotaciones.web.dto;

public record ModificarAnotacionRequest(
    Long modificadorPersonaRolId,
    String descripcion
) {}
