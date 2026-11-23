package cl.sige.plataforma.ms_academico.web.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import cl.sige.plataforma.ms_academico.domain.PeriodoAcademico;
import cl.sige.plataforma.ms_academico.domain.enums.EstadoPeriodo;
import cl.sige.plataforma.ms_academico.service.PeriodoAcademicoService;
import cl.sige.plataforma.ms_academico.web.dto.periodo_academico.CrearPeriodoAcademicoRequest;
import cl.sige.plataforma.ms_academico.web.dto.periodo_academico.PeriodoAcademicoResponse;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/periodos-academicos")
@RequiredArgsConstructor
public class PeriodoAcademicoController {
    
    private final PeriodoAcademicoService periodoAcademicoService;

    @PostMapping
    public ResponseEntity<PeriodoAcademicoResponse> crear(@RequestBody CrearPeriodoAcademicoRequest request) {
        
        PeriodoAcademico periodo = periodoAcademicoService.crear(
            request.nombreAnio(), request.fechaInicio(), request.fechaTermino());
        return ResponseEntity.status(HttpStatus.CREATED).body(aResponse(periodo));
    }

    @GetMapping
    public ResponseEntity<List<PeriodoAcademicoResponse>> listar(
            @RequestParam(required = false) EstadoPeriodo estado) {
        return ResponseEntity.ok(periodoAcademicoService.listar(estado).stream()
                .map(this::aResponse)
                .toList());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PeriodoAcademicoResponse> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(aResponse(periodoAcademicoService.obtenerPorId(id)));
    }

    private PeriodoAcademicoResponse aResponse(PeriodoAcademico periodo) {
        return new PeriodoAcademicoResponse(
                periodo.getId(), periodo.getNombreAnio(), periodo.getFechaInicio(),
                periodo.getFechaTermino(), periodo.getEstado());
    }



}
