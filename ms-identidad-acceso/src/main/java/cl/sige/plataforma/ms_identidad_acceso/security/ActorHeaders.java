package cl.sige.plataforma.ms_identidad_acceso.security;

import java.util.HashMap;
import java.util.Map;

/**
 * Quien llama, segun los headers que agrega el gateway a partir del JWT:
 * X-Persona-Id y X-Persona-Roles ("ROL=personaRolId,ROL=personaRolId").
 * Si faltan (llamada directa al servicio) el actor queda sin identidad.
 */
public record ActorHeaders(Long personaId, Map<String, Long> personaRolIdPorRol) {

    public static final String HEADER_PERSONA_ID = "X-Persona-Id";
    public static final String HEADER_PERSONA_ROLES = "X-Persona-Roles";

    public static ActorHeaders desde(String personaId, String roles) {
        Map<String, Long> porRol = new HashMap<>();
        if (roles != null) {
            for (String entrada : roles.split(",")) {
                String[] partes = entrada.trim().split("=");
                Long id = partes.length == 2 ? aLong(partes[1]) : null;
                if (id != null) {
                    porRol.put(partes[0].trim(), id);
                }
            }
        }
        return new ActorHeaders(aLong(personaId), porRol);
    }

    public Long personaRolId(String rol) {
        return personaRolIdPorRol.get(rol);
    }

    public boolean tieneAlgunRol(String... roles) {
        for (String rol : roles) {
            if (personaRolIdPorRol.containsKey(rol)) {
                return true;
            }
        }
        return false;
    }

    private static Long aLong(String valor) {
        if (valor == null) {
            return null;
        }
        try {
            return Long.valueOf(valor.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
