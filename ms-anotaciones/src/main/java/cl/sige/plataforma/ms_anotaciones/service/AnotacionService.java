package cl.sige.plataforma.ms_anotaciones.service;

import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.sige.plataforma.ms_anotaciones.client.EstudiantesClient;
import cl.sige.plataforma.ms_anotaciones.client.IdentidadAccesoClient;
import cl.sige.plataforma.ms_anotaciones.client.dto.PersonaRolClientResponse;
import cl.sige.plataforma.ms_anotaciones.domain.Anotacion;
import cl.sige.plataforma.ms_anotaciones.domain.enums.CategoriaAnotacion;
import cl.sige.plataforma.ms_anotaciones.domain.enums.EstadoAnotacion;
import cl.sige.plataforma.ms_anotaciones.domain.enums.GravedadAnotacion;
import cl.sige.plataforma.ms_anotaciones.event.AnotacionCreadaEvent;
import cl.sige.plataforma.ms_anotaciones.event.AuditoriaEvent;
import cl.sige.plataforma.ms_anotaciones.event.EventPublisher;
import cl.sige.plataforma.ms_anotaciones.exception.RecursoInvalidoException;
import cl.sige.plataforma.ms_anotaciones.exception.RecursoNoEncontradoException;
import cl.sige.plataforma.ms_anotaciones.repository.AnotacionRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnotacionService {
    
    private static final Set<String> ROLES_AUTORIZADOS = Set.of("DOCENTE", "INSPECTOR");

    private final AnotacionRepository anotacionRepository;
    private final EstudiantesClient estudiantesClient;
    private final IdentidadAccesoClient identidadAccesoClient;

    private final EventPublisher eventPublisher;

    private static final int MAX_TAMANO_PAGINA = 100;

    @Transactional
    public Anotacion crear(Long estudianteId, Long autorPersonaRolId, CategoriaAnotacion categoria, GravedadAnotacion gravedad, String descripcion) {
        
        validarEstudiante(estudianteId);
        validarActor(autorPersonaRolId, "crear");
        validarGravedad(categoria, gravedad);
        
        Anotacion anotacion = anotacionRepository.save(
            new Anotacion(estudianteId, autorPersonaRolId, categoria, gravedad, descripcion));

        eventPublisher.publicarAnotacionCreada(new AnotacionCreadaEvent(
            anotacion.getId(), estudianteId, autorPersonaRolId,
            categoria.name(), gravedad != null ? gravedad.name() : null, anotacion.getFechaCreacion()));

        eventPublisher.publicarAuditoria(new AuditoriaEvent(
            autorPersonaRolId, autorPersonaRolId, "CREAR", "Anotacion", anotacion.getId(),
            null, descripcion, null, Instant.now()));

        log.info("Anotacion creada: id={}, estudianteId={}, categoria={}", anotacion.getId(), estudianteId, categoria);
        return anotacion;
    }

    @Transactional
    public void modificar(Long id, Long modificadorPersonaRolId, String nuevaDescripcion) {
        if (nuevaDescripcion == null || nuevaDescripcion.isBlank()) {
            throw new RecursoInvalidoException("La descripcion es obligatoria");
        }

        Anotacion anotacion = obtenerPorId(id);
        if (anotacion.getEstado() == EstadoAnotacion.ANULADA) {
            throw new RecursoInvalidoException("La Anotacion con id=" + id + " esta ANULADA y no se puede modificar");
        }
        validarActor(modificadorPersonaRolId, "modificar");

        String descripcionAnterior = anotacion.getDescripcion();
        anotacion.modificar(nuevaDescripcion);

        eventPublisher.publicarAuditoria(new AuditoriaEvent(
            modificadorPersonaRolId, modificadorPersonaRolId, "MODIFICAR", "Anotacion", id,
            descripcionAnterior, nuevaDescripcion, null, Instant.now()));

        log.info("Anotacion modificada: id={}, por personaRolId={}", id, modificadorPersonaRolId);
    }

    @Transactional
    public void anular(Long id, Long anuladorPersonaRolId, String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new RecursoInvalidoException("Para anular una anotacion se debe indicar el motivo");
        }

        Anotacion anotacion = obtenerPorId(id);
        if(anotacion.getEstado() == EstadoAnotacion.ANULADA) {
            throw new RecursoInvalidoException("La Anotacion con id=" + id + " ya esta ANULADA");
        }
        validarActor(anuladorPersonaRolId,"anular");

        anotacion.anular(anuladorPersonaRolId, motivo);

        eventPublisher.publicarAuditoria(new AuditoriaEvent(
            anuladorPersonaRolId, anuladorPersonaRolId, "ANULAR", "Anotacion", id,
            "VIGENTE", "ANULADA", motivo, Instant.now()));

        log.info("Anotacion anulada: id={}, por personaRolId={}", id, anuladorPersonaRolId);

    }

    @Transactional(readOnly = true)
    public Anotacion obtenerPorId(Long id) {
        return anotacionRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Anotacion", id));
    }

    @Transactional(readOnly = true)
    public List<Anotacion> obtenerPorEstudiante(Long estudianteId) {
        return anotacionRepository.findByEstudianteId(estudianteId);
    }

    @Transactional(readOnly = true)
    public Page<Anotacion> buscar(EstadoAnotacion estado, CategoriaAnotacion categoria, GravedadAnotacion gravedad, 
        Long estudianteId, LocalDate desde, LocalDate hasta, int page, int size) {

        if (page < 0) {
            throw new RecursoInvalidoException("El parametro page debe ser 0 o mayor");
        }

        if (size < 1 || size > MAX_TAMANO_PAGINA) {
            throw new RecursoInvalidoException("El parametro size debe estar entre 1 y " + MAX_TAMANO_PAGINA);
        }

        if (desde != null && hasta != null && hasta.isBefore(desde)) {
            throw new RecursoInvalidoException("La fecha 'hasta' no puede ser anterior a 'desde'");
        }

        Specification<Anotacion> spec = (root, query, cb) -> cb.conjunction();

        if (estado != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("estado"), estado));
        }

        if (categoria != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("categoria"), categoria));
        }

        if (gravedad != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("gravedad"), gravedad));
        }

        if (estudianteId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("estudianteId"), estudianteId));
        }

        if (desde != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("fechaCreacion"), desde.atStartOfDay()));
        }

        if (hasta != null) {
            spec = spec.and((root, query, cb) -> cb.lessThan(root.get("fechaCreacion"), hasta.plusDays(1).atStartOfDay()));
        }

        // Desempate por id: con fechas iguales el orden queda estable y la paginacion no repite ni salta filas.
        Sort orden = Sort.by(Sort.Direction.DESC, "fechaCreacion").and(Sort.by(Sort.Direction.DESC, "id"));
        return anotacionRepository.findAll(spec, PageRequest.of(page, size, orden));

    }



    private void validarEstudiante(Long estudianteId) {
        try {
            estudiantesClient.obtenerEstudiante(estudianteId);
        } catch (FeignException.NotFound e) {
            throw new RecursoInvalidoException("No existe Estudiante con id=" + estudianteId + " en ms-estudiantes");
        }
    }

    private void validarActor(Long personaRolId, String accion) {
        PersonaRolClientResponse personaRol;
        try {
            personaRol = identidadAccesoClient.obtenerPersonaRol(personaRolId);
        } catch (FeignException.NotFound e) {
            throw new RecursoInvalidoException("No existe PersonaRol con id=" + personaRolId);
        }
        if (!"ACTIVO".equals(personaRol.estado())) {
            throw new RecursoInvalidoException("El personaRol con id=" + personaRolId + " no esta ACTIVO");
        }

        if (!ROLES_AUTORIZADOS.contains(personaRol.nombreRol())) {
            throw new RecursoInvalidoException("El rol " + personaRol.nombreRol() + " no esta autorizado para " + accion + " anotaciones (solo DOCENTE o INSPECTOR)");
        }
    }


    private void validarGravedad(CategoriaAnotacion categoria, GravedadAnotacion gravedad) {
        if (categoria == CategoriaAnotacion.NEGATIVA && gravedad == null) {
            throw new RecursoInvalidoException("Las anotaciones de categoria NEGATIVA requiren especificar gravedad");
        }

        if (categoria != CategoriaAnotacion.NEGATIVA && gravedad != null) {
            throw new RecursoInvalidoException("Solo las anotaciones de categoria NEGATIVA pueden tener gravedad");
        }
    }


}
