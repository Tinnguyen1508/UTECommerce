package vn.ute.utecommerce.security;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import vn.ute.utecommerce.service.SecurityAuditService;

@Component
public class AuditAccessDeniedHandler implements AccessDeniedHandler {
    private final SecurityAuditService audit;
    public AuditAccessDeniedHandler(SecurityAuditService audit) { this.audit = audit; }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception)
            throws IOException, ServletException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String email = auth == null || "anonymousUser".equals(auth.getName()) ? null : auth.getName();
        audit.record(email, "ACCESS", "DENIED", "ROUTE", request.getRequestURI(), "insufficient_role");
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
    }
}
