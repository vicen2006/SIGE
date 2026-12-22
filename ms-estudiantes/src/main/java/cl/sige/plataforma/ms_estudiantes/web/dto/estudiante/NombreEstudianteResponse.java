package cl.sige.plataforma.ms_estudiantes.web.dto.estudiante;

public record NombreEstudianteResponse(
    Long estudianteId,
    Long personaRolId,
    Long personaId,
    String nombres,
    String apellidos
) {}
