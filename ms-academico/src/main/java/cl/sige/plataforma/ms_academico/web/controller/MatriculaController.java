package cl.sige.plataforma.ms_academico.web.controller;

import cl.sige.plataforma.ms_academico.domain.Matricula;
import cl.sige.plataforma.ms_academico.domain.enums.EstadoMatricula;
import cl.sige.plataforma.ms_academico.service.MatriculaService;
import cl.sige.plataforma.ms_academico.web.ActorHeaders;
import cl.sige.plataforma.ms_academico.web.dto.matricula.*;
import lombok.RequiredArgsConstructor;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/matriculas")
@RequiredArgsConstructor
public class MatriculaController {

    private final MatriculaService matriculaService;

    @PostMapping
    public ResponseEntity<MatriculaResponse> crear(
            @RequestBody CrearMatriculaRequest request,
            @RequestHeader(value = ActorHeaders.HEADER_PERSONA_ID, required = false) String personaIdHeader,
            @RequestHeader(value = ActorHeaders.HEADER_PERSONA_ROLES, required = false) String rolesHeader) {
        ActorHeaders actor = ActorHeaders.desde(personaIdHeader, rolesHeader);
        Matricula matricula = matriculaService.crear(
                request.estudianteId(), request.cursoId(), request.fechaInicioVigencia(),
                actor.personaId(), actor.personaRolId("ADMINISTRATIVO"));
        return ResponseEntity.status(HttpStatus.CREATED).body(aResponse(matricula));
    }

    @GetMapping
    public ResponseEntity<List<MatriculaResponse>> listar(
            @RequestParam(required = false) Long cursoId,
            @RequestParam(required = false) Long estudianteId,
            @RequestParam(required = false) EstadoMatricula estado) {
        return ResponseEntity.ok(matriculaService.listar(cursoId, estudianteId, estado).stream()
                .map(this::aResponse)
                .toList());
    }

    @PatchMapping("/{id}/cambiar-curso")
    public ResponseEntity<MatriculaResponse> cambiarCurso(
            @PathVariable Long id,
            @RequestBody CambiarCursoRequest request,
            @RequestHeader(value = ActorHeaders.HEADER_PERSONA_ID, required = false) String personaIdHeader,
            @RequestHeader(value = ActorHeaders.HEADER_PERSONA_ROLES, required = false) String rolesHeader) {
        ActorHeaders actor = ActorHeaders.desde(personaIdHeader, rolesHeader);
        Matricula nueva = matriculaService.cambiarCurso(id, request.nuevoCursoId(), request.motivo(),
                actor.personaId(), actor.personaRolId("ADMINISTRATIVO"));
        return ResponseEntity.status(HttpStatus.CREATED).body(aResponse(nueva));
    }

    @PatchMapping("/{id}/retirar")
    public ResponseEntity<Void> retirar(
            @PathVariable Long id,
            @RequestBody RetirarMatriculaRequest request,
            @RequestHeader(value = ActorHeaders.HEADER_PERSONA_ID, required = false) String personaIdHeader,
            @RequestHeader(value = ActorHeaders.HEADER_PERSONA_ROLES, required = false) String rolesHeader) {
        ActorHeaders actor = ActorHeaders.desde(personaIdHeader, rolesHeader);
        matriculaService.retirar(id, request.motivo(), actor.personaId(), actor.personaRolId("ADMINISTRATIVO"));
        return ResponseEntity.noContent().build();
    }

    private MatriculaResponse aResponse(Matricula m) {
        return new MatriculaResponse(
                m.getId(), m.getEstudianteId(), m.getCurso().getId(), m.getEstado(),
                m.getMotivo(), m.getFechaInicioVigencia(), m.getFechaTerminoVigencia());
    }
}