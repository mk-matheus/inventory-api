package com.mkmateus.inventory_api.security;

import io.jsonwebtoken.Claims;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mkmateus.inventory_api.dto.response.ErrorResponse;
import com.mkmateus.inventory_api.entity.Role;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            Claims claims = jwtService.parse(authorization.substring(7));
            String tenant = claims.get("tenant", String.class);
            Role role = Role.valueOf(claims.get("role", String.class));
            String headerTenant = request.getHeader("X-Tenant-ID");
            String path = request.getRequestURI();

            if (claims.getSubject() == null || claims.getSubject().isBlank()
                    || tenant == null || tenant.isBlank()) {
                writeError(response, HttpStatus.UNAUTHORIZED, "JWT inválido");
                return;
            }

            boolean platformPath = path.equals("/api/tenants")
                    || path.startsWith("/api/tenants/");
            if (role == Role.PLATFORM_ADMIN && !platformPath) {
                writeError(response, HttpStatus.FORBIDDEN,
                        "Token da plataforma não pode acessar dados de tenant");
                return;
            }
            if (role != Role.PLATFORM_ADMIN && platformPath) {
                writeError(response, HttpStatus.FORBIDDEN,
                        "Acesso restrito ao administrador da plataforma");
                return;
            }
            if (role != Role.PLATFORM_ADMIN
                    && (headerTenant == null || !tenant.equals(headerTenant))) {
                writeError(response, HttpStatus.FORBIDDEN,
                        "O tenant do token não corresponde ao X-Tenant-ID");
                return;
            }

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            claims.getSubject(), null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (Exception ex) {
            SecurityContextHolder.clearContext();
            writeError(response, HttpStatus.UNAUTHORIZED, "JWT inválido ou expirado");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void writeError(HttpServletResponse response, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(),
                new ErrorResponse(status.value(), message, LocalDateTime.now()));
    }
}
