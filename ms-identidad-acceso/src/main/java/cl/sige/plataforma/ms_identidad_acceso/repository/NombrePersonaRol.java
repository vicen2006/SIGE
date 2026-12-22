package cl.sige.plataforma.ms_identidad_acceso.repository;

/**
 * Proyeccion con los datos publicos de la persona detras de un persona_rol.
 */
public record NombrePersonaRol(
    Long personaRolId,
    Long personaId,
    String nombres,
    String apellidos
) {}
