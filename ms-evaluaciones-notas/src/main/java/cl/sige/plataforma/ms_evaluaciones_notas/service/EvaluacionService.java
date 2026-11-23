package cl.sige.plataforma.ms_evaluaciones_notas.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.sige.plataforma.ms_evaluaciones_notas.client.AcademicoClient;
import cl.sige.plataforma.ms_evaluaciones_notas.client.dto.AsignacionDocenteClientResponse;
import cl.sige.plataforma.ms_evaluaciones_notas.client.dto.SubperiodoAcademicoClientResponse;
import cl.sige.plataforma.ms_evaluaciones_notas.domain.Evaluacion;
import cl.sige.plataforma.ms_evaluaciones_notas.event.AuditoriaEvent;
import cl.sige.plataforma.ms_evaluaciones_notas.event.EvaluacionCreadaEvent;
import cl.sige.plataforma.ms_evaluaciones_notas.event.EventPublisher;
import cl.sige.plataforma.ms_evaluaciones_notas.exception.RecursoInvalidoException;
import cl.sige.plataforma.ms_evaluaciones_notas.exception.RecursoNoEncontradoException;
import cl.sige.plataforma.ms_evaluaciones_notas.repository.EvaluacionRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class EvaluacionService {
    
    private final EvaluacionRepository evaluacionRepository;
    private final AcademicoClient academicoClient;

    private final EventPublisher eventPublisher;

    @Transactional
    public Evaluacion crear(Long asignacionDocenteId, Long subperiodoAcademicoId, String nombre, LocalDate fecha, Integer ponderacion) {

        if (ponderacion == null || ponderacion < 1 || ponderacion > 100) {
            throw new RecursoInvalidoException("La ponderacion debe ser un entero entre 1 y 100");
        }

        AsignacionDocenteClientResponse asignacion = validarAsignacionDocente(asignacionDocenteId);
        SubperiodoAcademicoClientResponse subperiodo = obtenerSubperiodo(subperiodoAcademicoId);

        if(!"ABIERTO".equals(subperiodo.estado())) {
            throw new RecursoInvalidoException("El SubperiodoAcademico con id=" + subperiodoAcademicoId + " esta CERRADO, no se pueden crear evaluaciones");
        }

        validarFechaEnSubperiodo(fecha, subperiodo);

        Evaluacion evaluacion = Evaluacion.builder()
            .asignacionDocenteId(asignacionDocenteId)
            .subperiodoAcademicoId(subperiodoAcademicoId)
            .nombre(nombre)
            .fecha(fecha)
            .ponderacion(ponderacion)
            .build();

        evaluacion = evaluacionRepository.save(evaluacion);
        log.info("Evaluacion creada: id={}, nombre={}", evaluacion.getId(), evaluacion.getNombre());

        eventPublisher.publicarEvaluacionCreada(new EvaluacionCreadaEvent(
            evaluacion.getId(), asignacionDocenteId, subperiodoAcademicoId, nombre, fecha));

        eventPublisher.publicarAuditoria(new AuditoriaEvent(
            asignacion.docentePersonaRolId(), asignacion.docentePersonaRolId(), "CREAR", "Evaluacion", evaluacion.getId(),
            null, nombre, null, Instant.now()));

        return evaluacion;
    }

    @Transactional(readOnly = true)
    public Evaluacion obtenerPorId(Long id) {
        return evaluacionRepository.findById(id)
            .orElseThrow(() -> new RecursoNoEncontradoException("Evaluacion", id));
    }

    @Transactional(readOnly = true)
    public List<Evaluacion> listar(Long asignacionDocenteId, Long subperiodoAcademicoId) {
        if (asignacionDocenteId == null && subperiodoAcademicoId == null) {
            throw new RecursoInvalidoException(
                "Debe indicar al menos asignacionDocenteId o subperiodoAcademicoId");
        }
        if (subperiodoAcademicoId == null) {
            return evaluacionRepository.findByAsignacionDocenteIdOrderByFechaAsc(asignacionDocenteId);
        }
        if (asignacionDocenteId == null) {
            return evaluacionRepository.findBySubperiodoAcademicoIdOrderByFechaAsc(subperiodoAcademicoId);
        }
        return evaluacionRepository.findByAsignacionDocenteIdAndSubperiodoAcademicoIdOrderByFechaAsc(
            asignacionDocenteId, subperiodoAcademicoId);
    }

    private void validarFechaEnSubperiodo(LocalDate fecha, SubperiodoAcademicoClientResponse subperiodo) {
        if (fecha == null) {
            throw new RecursoInvalidoException("La fecha de la evaluacion es obligatoria");
        }
        if (subperiodo.fechaInicio() == null || subperiodo.fechaTermino() == null) {
            log.warn("SubperiodoAcademico id={} sin fechas en la respuesta de ms-academico; se omite la validacion de fecha",
                subperiodo.id());
            return;
        }
        if (fecha.isBefore(subperiodo.fechaInicio()) || fecha.isAfter(subperiodo.fechaTermino())) {
            throw new RecursoInvalidoException("La fecha de la evaluacion debe estar entre "
                + subperiodo.fechaInicio() + " y " + subperiodo.fechaTermino()
                + " (subperiodo id=" + subperiodo.id() + ")");
        }
    }

    private AsignacionDocenteClientResponse validarAsignacionDocente(Long id) {
        try {
            AsignacionDocenteClientResponse asignacion = academicoClient.obtenerAsignacionDocente(id);
            
            if(!"VIGENTE".equals(asignacion.estado())) {
                throw new RecursoInvalidoException("La AsignacionDocente con id=" + id + " no esta VIGENTE");
            }
            
            return asignacion;
        } catch (FeignException.NotFound e) {
            throw new RecursoInvalidoException("No existe AsignacionDocente con id=" + id + " en ms-academico");
        }
    }

    private SubperiodoAcademicoClientResponse obtenerSubperiodo(Long id) {
        try {
            return academicoClient.obtenerSubperiodo(id);
        } catch (FeignException.NotFound e) {
            throw new RecursoInvalidoException("No existe SubperiodoAcademico con id=" + id + " en ms-academico");
        }
    }




}
