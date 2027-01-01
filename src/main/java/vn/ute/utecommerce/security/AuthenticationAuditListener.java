package vn.ute.utecommerce.security;

import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

import vn.ute.utecommerce.service.SecurityAuditService;

@Component
public class AuthenticationAuditListener {
    private final SecurityAuditService audit;
    public AuthenticationAuditListener(SecurityAuditService audit) { this.audit = audit; }

    @EventListener
    public void success(AuthenticationSuccessEvent event) {
        audit.record(event.getAuthentication().getName(), "LOGIN", "SUCCESS", "AUTH", null, "authenticated");
    }

    @EventListener
    public void failure(AuthenticationFailureBadCredentialsEvent event) {
        audit.record(event.getAuthentication().getName(), "LOGIN", "FAIL", "AUTH", null, "bad_credentials");
    }
}
