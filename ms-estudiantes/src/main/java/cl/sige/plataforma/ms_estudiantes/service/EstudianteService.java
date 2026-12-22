package cl.sige.plataforma.ms_estudiantes.service;

import cl.sige.plataforma.ms_estudiantes.event.AuditoriaEvent;
import cl.sige.plataforma.ms_estudiantes.event.EstudianteCreadoEvent;
import cl.sige.plataforma.ms_estudiantes.event.EventPublisher;
import feign.FeignException;
import feign.RetryableException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.sige.plataforma.ms_estudiantes.client.IdentidadAccesoClient;
import cl.sige.plataforma.ms_estudiantes.client.dto.NombrePersonaClientResponse;
import cl.sige.plataforma.ms_estudiantes.client.dto.PersonaRolClientResponse;
import cl.sige.plataforma.ms_estudiantes.domain.Estudiante;
import cl.sige.plataforma.ms_estudiantes.exception.PersonaRolInvalidoException;
import cl.sige.plataforma.ms_estudiantes.exception.RecursoDuplicadoException;
import cl.sige.plataforma.ms_estudiantes.exception.RecursoInvalidoException;
import cl.sige.plataforma.ms_estudiantes.exception.RecursoNoEncontradoException;
import cl.sige.plataforma.ms_estudiantes.exception.ServicioExternoException;
import cl.sige.plataforma.ms_estudiantes.repository.EstudianteRepository;

@Service
@RequiredArgsConstructor
@Slf4j
public class EstudianteService {

    private static final int MAX_IDS_POR_LOTE = 100;

    private final EventPublisher eventPublisher;
    private final EstudianteRepository estudianteRepository;
    private final IdentidadAccesoClient identidadAccesoClient;

    @Transactional
    public Estudiante crear(Long personaRolId) {
        if (estudianteRepository.existsByPersonaRolId(personaRolId)) {
            throw new RecursoDuplicadoException("personaRolId", personaRolId);
        }

        validarPersonaRol(personaRolId, "ESTUDIANTE");

        Estudiante estudiante = estudianteRepository.save(new Estudiante(personaRolId));

        eventPublisher.publicarEstudianteCreado(new EstudianteCreadoEvent(
            estudiante.getId(), personaRolId));

        eventPublisher.publicarAuditoria(new AuditoriaEvent(
             personaRolId, personaRolId, "CREAR", "Estudiante", estudiante.getId(),
             null, "personaRolId=" + personaRolId, null, Instant.now()));

        log.info("Estudiante creado: id={}, personaRolId={}", estudiante.getId(), personaRolId);
        return estudiante;
    }

    @Transactional(readOnly = true)
    public Estudiante obtenerPorId(Long id) {
        return estudianteRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Estudiante", id));
    }

    @Transactional(readOnly = true)
    public Estudiante obtenerPorPersonaRolId(Long personaRolId) {
        return estudianteRepository.findByPersonaRolId(personaRolId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "El personaRolId " + personaRolId + " no corresponde a un estudiante registrado"));
    }

    /**
     * Nombres por lote: una consulta a la BD propia y una sola llamada a ms-identidad-acceso.
     * Los ids inexistentes se omiten y la respuesta respeta el orden pedido (sin duplicados).
     */
    @Transactional(readOnly = true)
    public List<NombreEstudiante> obtenerNombres(List<Long> estudianteIds) {
        if (estudianteIds == null || estudianteIds.isEmpty()) {
            throw new RecursoInvalidoException("Debe indicar al menos un id de estudiante");
        }
        if (estudianteIds.size() > MAX_IDS_POR_LOTE) {
            throw new RecursoInvalidoException(
                    "No se pueden consultar mas de " + MAX_IDS_POR_LOTE + " estudiantes a la vez");
        }
        Set<Long> ids = new LinkedHashSet<>();
        estudianteIds.stream().filter(Objects::nonNull).forEach(ids::add);
        if (ids.isEmpty()) {
            throw new RecursoInvalidoException("Debe indicar al menos un id de estudiante");
        }

        Map<Long, Estudiante> estudiantes = estudianteRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Estudiante::getId, Function.identity()));
        if (estudiantes.isEmpty()) {
            return List.of();
        }

        List<Long> personaRolIds = estudiantes.values().stream().map(Estudiante::getPersonaRolId).toList();
        Map<Long, NombrePersonaClientResponse> nombres = obtenerNombresDeIdentidad(personaRolIds).stream()
                .collect(Collectors.toMap(NombrePersonaClientResponse::personaRolId, Function.identity(),
                        (a, b) -> a));

        return ids.stream()
                .map(estudiantes::get)
                .filter(Objects::nonNull)
                .filter(e -> nombres.containsKey(e.getPersonaRolId()))
                .map(e -> {
                    NombrePersonaClientResponse n = nombres.get(e.getPersonaRolId());
                    return new NombreEstudiante(e.getId(), e.getPersonaRolId(), n.personaId(),
                            n.nombres(), n.apellidos());
                })
                .toList();
    }

    private List<NombrePersonaClientResponse> obtenerNombresDeIdentidad(List<Long> personaRolIds) {
        try {
            return identidadAccesoClient.obtenerNombres(personaRolIds);
        } catch (RetryableException | FeignException.ServiceUnavailable e) {
            log.warn("ms-identidad-acceso no disponible al obtener nombres: {}", e.getMessage());
            throw new ServicioExternoException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El servicio de identidad no esta disponible, intente mas tarde");
        } catch (FeignException e) {
            log.warn("ms-identidad-acceso respondio {} al obtener nombres: {}", e.status(), e.getMessage());
            throw new ServicioExternoException(HttpStatus.BAD_GATEWAY,
                    "El servicio de identidad respondio con un error");
        }
    }

    private void validarPersonaRol(Long personaRolId, String rolEsperado) {
        PersonaRolClientResponse personaRol;
        try {
            personaRol = identidadAccesoClient.obtenerPersonaRol(personaRolId);
        } catch (FeignException.NotFound e) {
            throw new PersonaRolInvalidoException(
                    "No existe un PersonaRol con id=" + personaRolId + " en ms-identidad-acceso");
        }

        if (!"ACTIVO".equals(personaRol.estado())) {
            throw new PersonaRolInvalidoException(
                    "El PersonaRol id=" + personaRolId + " no esta ACTIVO (estado actual: "
                            + personaRol.estado() + ")");
        }

        if (!rolEsperado.equals(personaRol.nombreRol())) {
            throw new PersonaRolInvalidoException(
                    "El PersonaRol id=" + personaRolId + " tiene rol " + personaRol.nombreRol()
                            + ", se esperaba " + rolEsperado);
        }
    }
}