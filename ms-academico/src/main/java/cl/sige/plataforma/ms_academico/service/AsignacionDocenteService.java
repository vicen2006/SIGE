package cl.sige.plataforma.ms_academico.service;

import cl.sige.plataforma.ms_academico.event.AsignacionDocenteEvent;
import cl.sige.plataforma.ms_academico.event.AuditoriaEvent;
import cl.sige.plataforma.ms_academico.event.EventPublisher;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.sige.plataforma.ms_academico.client.IdentidadAccesoClient;
import cl.sige.plataforma.ms_academico.client.dto.PersonaRolClientResponse;
import cl.sige.plataforma.ms_academico.repository.AsignacionDocenteRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import cl.sige.plataforma.ms_academico.domain.AsignacionDocente;
import cl.sige.plataforma.ms_academico.domain.Asignatura;
import cl.sige.plataforma.ms_academico.domain.Curso;
import cl.sige.plataforma.ms_academico.exception.RecursoInvalidoException;
import cl.sige.plataforma.ms_academico.exception.RecursoNoEncontradoException;

@Service
@RequiredArgsConstructor
@Slf4j
public class AsignacionDocenteService {
    
    private final EventPublisher eventPublisher;
    private final AsignacionDocenteRepository asignacionDocenteRepository;
    private final AsignaturaService asignaturaService;
    private final CursoService cursoService;
    private final IdentidadAccesoClient identidadAccesoClient;

    @Transactional
    public AsignacionDocente crear(Long docentePersonaRolId, Long asignaturaId, Long cursoId, LocalDate fechaIncioVigencia) {
        
        Asignatura asignatura = asignaturaService.obtenerPorId(asignaturaId);
        Curso curso = cursoService.obtenerPorId(cursoId);

        PersonaRolClientResponse personaRol;

        try {
            personaRol = identidadAccesoClient.obtenerPersonaRol(docentePersonaRolId);
        } catch (FeignException e) {
            throw new RecursoInvalidoException("No existe un PersonaRol con id=" + docentePersonaRolId + " en ms-identidad-acceso");
        }

        if (!"ACTIVO".equals(personaRol.estado()) || !"DOCENTE".equals(personaRol.nombreRol())) {
            throw new RecursoInvalidoException("El PersonaRol id=" + docentePersonaRolId + " no es un Docente activo valido");
        }

        AsignacionDocente asignacion = asignacionDocenteRepository.save(
            new AsignacionDocente(docentePersonaRolId, asignatura, curso, fechaIncioVigencia));
        log.info("AsignacionDocente creada: id={}", asignacion.getId());

        eventPublisher.publicarAsignacionDocente(new AsignacionDocenteEvent(
            asignacion.getId(), docentePersonaRolId, asignaturaId, cursoId,
            "CREADA", fechaIncioVigencia));

        eventPublisher.publicarAuditoria(new AuditoriaEvent(
            docentePersonaRolId, docentePersonaRolId, "CREAR", "AsignacionDocente", asignacion.getId(),
            null, "docentePersonaRolId=" + docentePersonaRolId, null, Instant.now()));

        return asignacion;

    }

    @Transactional
    public void finalizarVigencia(Long id, LocalDate fechaTermino) {
        AsignacionDocente asignacion = asignacionDocenteRepository.findById(id)
            .orElseThrow(() -> new RecursoNoEncontradoException("AsignacionDocente", id));
        asignacion.finalizarVigencia(fechaTermino);
        log.info("AsignacionDocente finalizada: id={}", id);

        eventPublisher.publicarAsignacionDocente(new AsignacionDocenteEvent(
            id, asignacion.getDocentePersonaRolId(), asignacion.getAsignatura().getId(),
            asignacion.getCurso().getId(), "FINALIZADA", fechaTermino));

        eventPublisher.publicarAuditoria(new AuditoriaEvent(
            null, null, "FINALIZAR", "AsignacionDocente", id,
            "VIGENTE", "NO_VIGENTE", null, Instant.now()));

    }

    @Transactional(readOnly = true)
    public AsignacionDocente obtenerPorId(Long id) {
        return asignacionDocenteRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("AsignacionDocente", id));
    }

    @Transactional(readOnly = true)
    public List<AsignacionDocente> buscar(Long docentePersonaRolId, Long cursoId) {
        if (docentePersonaRolId == null && cursoId == null) {
            throw new RecursoInvalidoException("Debe indicar al menos docentePersonaRolId o cursoId");
        }
        if (docentePersonaRolId == null) {
            return asignacionDocenteRepository.findByCursoId(cursoId);
        }
        if (cursoId == null) {
            return asignacionDocenteRepository.findByDocentePersonaRolId(docentePersonaRolId);
        }
        return asignacionDocenteRepository.findByDocentePersonaRolIdAndCursoId(docentePersonaRolId, cursoId);
    }

}
