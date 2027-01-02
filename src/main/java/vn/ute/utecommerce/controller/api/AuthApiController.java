package vn.ute.utecommerce.controller.api;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.ute.utecommerce.security.JwtService;

@RestController
@RequestMapping("/api/auth")
public class AuthApiController {
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthApiController(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        String email = body == null ? "" : String.valueOf(body.getOrDefault("email", "")).trim();
        String password = body == null ? "" : String.valueOf(body.getOrDefault("password", ""));
        if (email.isBlank() || password.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", "Email và mật khẩu là bắt buộc."));
        }
        try {
            Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, password));
            String token = jwtService.generateToken(auth.getName(), auth.getAuthorities());
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("tokenType", "Bearer");
            result.put("accessToken", token);
            result.put("expiresIn", jwtService.expirationSeconds());
            result.put("email", auth.getName());
            result.put("roles", auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
            return ResponseEntity.ok(result);
        } catch (AuthenticationException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "Thông tin đăng nhập không hợp lệ hoặc tài khoản chưa xác thực."));
        }
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Chưa xác thực."));
        }
        return ResponseEntity.ok(Map.of(
            "email", auth.getName(),
            "roles", auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList()
        ));
    }
}
