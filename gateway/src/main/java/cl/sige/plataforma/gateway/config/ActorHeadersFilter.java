package cl.sige.plataforma.gateway.config;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

/**
 * Propaga a los servicios quien llama, tomado del JWT ya validado:
 * X-Persona-Id = sub, X-Persona-Roles = "ROL=personaRolId,ROL=personaRolId".
 * Siempre borra los headers que traiga el cliente, para que no se puedan falsificar por el gateway.
 */
@Component
public class ActorHeadersFilter implements GlobalFilter, Ordered {

    public static final String HEADER_PERSONA_ID = "X-Persona-Id";
    public static final String HEADER_PERSONA_ROLES = "X-Persona-Roles";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
                .map(ctx -> ctx.getAuthentication().getPrincipal())
                .filter(principal -> principal instanceof Jwt)
                .map(principal -> Optional.of((Jwt) principal))
                .defaultIfEmpty(Optional.empty())
                .flatMap(jwt -> chain.filter(conIdentidad(exchange, jwt.orElse(null))));
    }

    @Override
    public int getOrder() {
        return -1;
    }

    private ServerWebExchange conIdentidad(ServerWebExchange exchange, Jwt jwt) {
        return exchange.mutate()
                .request(request -> request.headers(headers -> {
                    headers.remove(HEADER_PERSONA_ID);
                    headers.remove(HEADER_PERSONA_ROLES);
                    if (jwt != null) {
                        agregarIdentidad(headers, jwt);
                    }
                }))
                .build();
    }

    private void agregarIdentidad(HttpHeaders headers, Jwt jwt) {
        headers.set(HEADER_PERSONA_ID, jwt.getSubject());
        List<Map<String, Object>> roles = jwt.getClaim("roles");
        if (roles == null) {
            return;
        }
        String valor = roles.stream()
                .filter(r -> r.get("rol") != null && r.get("personaRolId") != null)
                .map(r -> r.get("rol") + "=" + r.get("personaRolId"))
                .collect(Collectors.joining(","));
        if (!valor.isEmpty()) {
            headers.set(HEADER_PERSONA_ROLES, valor);
        }
    }
}
