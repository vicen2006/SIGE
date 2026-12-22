package cl.sige.plataforma.ms_estudiantes.web.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.sige.plataforma.ms_estudiantes.domain.Estudiante;
import cl.sige.plataforma.ms_estudiantes.service.ApoderadoEstudianteService;
import cl.sige.plataforma.ms_estudiantes.service.EstudianteService;
import cl.sige.plataforma.ms_estudiantes.web.dto.estudiante.CrearEstudianteRequest;
import cl.sige.plataforma.ms_estudiantes.web.dto.estudiante.EstudianteResponse;
import cl.sige.plataforma.ms_estudiantes.web.dto.estudiante.NombreEstudianteResponse;
import cl.sige.plataforma.ms_estudiantes.web.dto.relacion.ApoderadoRelacionResponse;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/estudiantes")
@RequiredArgsConstructor
public class EstudianteController {

    private final EstudianteService estudianteService;
    private final ApoderadoEstudianteService apoderadoEstudianteService;

    @PostMapping
    public ResponseEntity<EstudianteResponse> crear(@RequestBody CrearEstudianteRequest request) {
        Estudiante estudiante = estudianteService.crear(request.personaRolId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new EstudianteResponse(estudiante.getId(), estudiante.getPersonaRolId()));
    }

    // Ruta literal: Spring la prioriza sobre /{id}, por lo que no hay choque.
    // required = false para que la ausencia responda 422 desde el servicio y no 400.
    @GetMapping("/nombres")
    public ResponseEntity<List<NombreEstudianteResponse>> obtenerNombres(
            @RequestParam(required = false) List<Long> ids) {
        List<NombreEstudianteResponse> response = estudianteService.obtenerNombres(ids).stream()
                .map(n -> new NombreEstudianteResponse(
                        n.estudianteId(), n.personaRolId(), n.personaId(), n.nombres(), n.apellidos()))
                .toList();
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<EstudianteResponse> obtener(@PathVariable Long id) {
        Estudiante estudiante = estudianteService.obtenerPorId(id);
        return ResponseEntity.ok(new EstudianteResponse(estudiante.getId(), estudiante.getPersonaRolId()));
    }

    @GetMapping("/por-persona-rol/{personaRolId}")
    public ResponseEntity<EstudianteResponse> obtenerPorPersonaRol(@PathVariable Long personaRolId) {
        Estudiante estudiante = estudianteService.obtenerPorPersonaRolId(personaRolId);
        return ResponseEntity.ok(new EstudianteResponse(estudiante.getId(), estudiante.getPersonaRolId()));
    }

    @GetMapping("/{estudianteId}/apoderados")
    public ResponseEntity<List<ApoderadoRelacionResponse>> obtenerApoderados(@PathVariable Long estudianteId) {
        List<ApoderadoRelacionResponse> response = apoderadoEstudianteService
                .obtenerApoderadosDeEstudiante(estudianteId).stream()
                .map(ae -> new ApoderadoRelacionResponse(
                        ae.getApoderado().getId(), 
                        ae.getApoderado().getPersonaRolId(), 
                        ae.getTipoRelacion()))
                .toList();
        return ResponseEntity.ok(response);
    }


}