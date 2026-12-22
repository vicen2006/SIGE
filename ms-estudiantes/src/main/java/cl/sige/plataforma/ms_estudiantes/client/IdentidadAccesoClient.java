package cl.sige.plataforma.ms_estudiantes.client;

import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import cl.sige.plataforma.ms_estudiantes.client.dto.NombrePersonaClientResponse;
import cl.sige.plataforma.ms_estudiantes.client.dto.PersonaRolClientResponse;

@FeignClient(name = "ms-identidad-acceso")
public interface IdentidadAccesoClient {

    @GetMapping("/persona-roles/{id}")
    PersonaRolClientResponse obtenerPersonaRol(@PathVariable("id") Long id);

    @GetMapping("/personas/nombres")
    List<NombrePersonaClientResponse> obtenerNombres(@RequestParam("personaRolIds") List<Long> personaRolIds);
}