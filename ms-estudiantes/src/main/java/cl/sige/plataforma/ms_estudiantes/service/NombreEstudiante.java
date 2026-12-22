package cl.sige.plataforma.ms_estudiantes.service;

public record NombreEstudiante(
    Long estudianteId,
    Long personaRolId,
    Long personaId,
    String nombres,
    String apellidos
) {}
