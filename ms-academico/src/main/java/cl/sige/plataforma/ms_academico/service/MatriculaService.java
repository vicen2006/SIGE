package cl.sige.plataforma.ms_academico.service;

import cl.sige.plataforma.ms_academico.client.EstudiantesClient;
import cl.sige.plataforma.ms_academico.domain.Curso;
import cl.sige.plataforma.ms_academico.domain.Matricula;
import cl.sige.plataforma.ms_academico.domain.enums.EstadoMatricula;
import cl.sige.plataforma.ms_academico.event.AuditoriaEvent;
import cl.sige.plataforma.ms_academico.event.EventPublisher;
import cl.sige.plataforma.ms_academico.event.MatriculaEvent;
import cl.sige.plataforma.ms_academico.exception.RecursoDuplicadoException;
import cl.sige.plataforma.ms_academico.exception.RecursoInvalidoException;
import cl.sige.plataforma.ms_academico.exception.RecursoNoEncontradoException;
import cl.sige.plataforma.ms_academico.repository.MatriculaRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class MatriculaService {

    private final MatriculaRepository matriculaRepository;
    private final CursoService cursoService;
    private final EstudiantesClient estudiantesClient;

    private final EventPublisher eventPublisher;    

    @Transactional
    public Matricula crear(Long estudianteId, Long cursoId, LocalDate fechaInicioVigencia,
                           Long actorPersonaId, Long actorPersonaRolId) {
        validarEstudiante(estudianteId);
        Curso curso = cursoService.obtenerPorId(cursoId);

        matriculaRepository.findByEstudianteIdAndEstado(estudianteId, EstadoMatricula.ACTIVA)
                .ifPresent(m -> {
                    throw new RecursoDuplicadoException(
                            "El estudiante id=" + estudianteId + " ya tiene una matricula ACTIVA (id="
                                    + m.getId() + "). Use cambiarCurso() en vez de crear una nueva.");
                });

        Matricula matricula = matriculaRepository.save(
                new Matricula(estudianteId, curso, fechaInicioVigencia));
        log.info("Matricula creada: id={}, estudianteId={}, cursoId={}",
                matricula.getId(), estudianteId, cursoId);

        eventPublisher.publicarMatricula(new MatriculaEvent(
                matricula.getId(), estudianteId, cursoId, "ACTIVA", fechaInicioVigencia));
        
        eventPublisher.publicarAuditoria(new AuditoriaEvent(
                actorPersonaId, actorPersonaRolId, "CREAR", "Matricula", matricula.getId(),
                null, "estudianteId=" + estudianteId + ",cursoId=" + cursoId, null, Instant.now()
        ));

        return matricula;
    }

    @Transactional
    public Matricula cambiarCurso(Long matriculaActivaId, Long nuevoCursoId, String motivo,
                                  Long actorPersonaId, Long actorPersonaRolId) {
        Matricula matriculaActual = matriculaRepository.findById(matriculaActivaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Matricula", matriculaActivaId));

        if (matriculaActual.getEstado() != EstadoMatricula.ACTIVA) {
            throw new RecursoInvalidoException(
                    "La matricula id=" + matriculaActivaId + " no esta ACTIVA (estado actual: "
                            + matriculaActual.getEstado() + ")");
        }

        Curso nuevoCurso = cursoService.obtenerPorId(nuevoCursoId);

        matriculaActual.finalizar(motivo);

        Matricula nuevaMatricula = matriculaRepository.save(
                new Matricula(matriculaActual.getEstudianteId(), nuevoCurso, LocalDate.now()));

        log.info("Cambio de curso: matricula anterior id={} finalizada, nueva matricula id={}",
                matriculaActivaId, nuevaMatricula.getId());
        
        eventPublisher.publicarMatricula(new MatriculaEvent(
                nuevaMatricula.getId(), matriculaActual.getEstudianteId(), nuevoCursoId, "ACTIVA", LocalDate.now()));
        
        eventPublisher.publicarAuditoria(new AuditoriaEvent(
                actorPersonaId, actorPersonaRolId, "CAMBIAR_CURSO", "Matricula", matriculaActivaId,
                "ACTIVA", "FINALIZADA", motivo, Instant.now()));

        return nuevaMatricula;
    }

    @Transactional
    public void retirar(Long matriculaId, String motivo, Long actorPersonaId, Long actorPersonaRolId) {
        if (motivo == null || motivo.isBlank()) {
                throw new RecursoInvalidoException("El motivo del retiro es obligatorio");
        }

        Matricula matricula = matriculaRepository.findById(matriculaId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Matricual", matriculaId));

        if (matricula.getEstado() != EstadoMatricula.ACTIVA) {
                throw new RecursoInvalidoException(
                    "La matricula id=" + matriculaId + " no esta ACTIVA (estado actual: "
                            + matricula.getEstado() + "). Para reincorporar al estudiante cree una nueva matricula.");
        } 

        matricula.retirar(motivo);
        log.info("Matricula retirada: id={}", matriculaId);

        eventPublisher.publicarMatricula(new MatriculaEvent(
                matriculaId, matricula.getEstudianteId(), matricula.getCurso().getId(), "RETIRADA", LocalDate.now()));

        eventPublisher.publicarAuditoria(new AuditoriaEvent(
                actorPersonaId, actorPersonaRolId, "RETIRAR", "Matricula", matriculaId,
                "ACTIVA", "RETIRADA", motivo, Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<Matricula> listar(Long cursoId, Long estudianteId, EstadoMatricula estado) {
        if (cursoId == null && estudianteId == null) {
            throw new RecursoInvalidoException("Debe indicar al menos cursoId o estudianteId");
        }
        return matriculaRepository.buscar(cursoId, estudianteId, estado);
    }

    private void validarEstudiante(Long estudianteId) {
        try {
            estudiantesClient.obtenerEstudiante(estudianteId);
        } catch (FeignException.NotFound e) {
            throw new RecursoInvalidoException(
                    "No existe un Estudiante con id=" + estudianteId + " en ms-estudiantes");
        }
    }
}