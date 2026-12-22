package cl.sige.plataforma.ms_estudiantes.client.dto;

public record NombrePersonaClientResponse(
    Long personaRolId,
    Long personaId,
    String nombres,
    String apellidos
) {}
