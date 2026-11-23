package cl.sige.plataforma.ms_identidad_acceso.web.dto.persona;

public record PersonaPublicaResponse(
    Long id,
    String nombres,
    String apellidos,
    String usuario
) {}
