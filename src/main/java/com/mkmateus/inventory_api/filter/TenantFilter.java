package com.mkmateus.inventory_api.filter;

import com.mkmateus.inventory_api.entity.Tenant;
import com.mkmateus.inventory_api.repository.TenantRepository;
import com.mkmateus.inventory_api.tenant.TenantContext;
import com.mkmateus.inventory_api.dto.response.ErrorResponse;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class TenantFilter implements Filter {

    private final TenantRepository tenantRepository;
    private final ObjectMapper objectMapper;

    private static final String TENANT_HEADER = "X-Tenant-ID";

    @Override
    public void doFilter(
            ServletRequest request,
            ServletResponse response,
            FilterChain chain
    ) throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String path = httpRequest.getRequestURI();
        if ("OPTIONS".equalsIgnoreCase(httpRequest.getMethod())
                || isPlatformPath(path)
                || isInfrastructurePath(path)) {
            chain.doFilter(request, response);
            return;
        }

        String slug = httpRequest.getHeader(TENANT_HEADER);

        if (slug == null || slug.isBlank()) {
            writeError(httpResponse, HttpStatus.BAD_REQUEST, "Header X-Tenant-ID is required");
            return;
        }

        Optional<Tenant> tenant = tenantRepository.findBySlugAndActiveTrue(slug);

        if (tenant.isEmpty()) {
            writeError(httpResponse, HttpStatus.UNAUTHORIZED, "Invalid or inactive tenant");
            return;
        }

        try {
            // seta o schemaName (não o slug) — é o que o banco usa
            TenantContext.setTenant(tenant.get().getSchemaName());
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private boolean isPlatformPath(String path) {
        return path.equals("/api/tenants")
                || path.startsWith("/api/tenants/")
                || path.equals("/api/auth/platform/login");
    }

    private boolean isInfrastructurePath(String path) {
        return path.startsWith("/actuator")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs");
    }

    private void writeError(HttpServletResponse response, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(),
                new ErrorResponse(status.value(), message, java.time.LocalDateTime.now()));
    }
}