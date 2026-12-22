package cl.sige.plataforma.ms_identidad_acceso.web.dto.persona;

public record NombrePersonaResponse(
    Long personaRolId,
    Long personaId,
    String nombres,
    String apellidos
) {}
