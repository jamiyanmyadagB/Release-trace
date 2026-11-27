package com.releasetrace.identity;

import com.releasetrace.identity.AuthDtos.AuthResponse;
import com.releasetrace.identity.AuthDtos.LoginRequest;
import com.releasetrace.identity.AuthDtos.RegisterRequest;
import com.releasetrace.identity.AuthDtos.UserSummary;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private static final String REFRESH_COOKIE = "rt_refresh";
    private static final String REFRESH_PATH = "/api/v1/auth";

    private final AuthService authService;
    private final boolean secureCookie;
    private final long refreshTokenDays;

    public AuthController(AuthService authService,
                          @Value("${release-trace.auth.cookie-secure:false}") boolean secureCookie,
                          @Value("${release-trace.jwt.refresh-token-days:7}") long refreshTokenDays) {
        this.authService = authService;
        this.secureCookie = secureCookie;
        this.refreshTokenDays = refreshTokenDays;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthService.IssuedSession issued = authService.register(request);
        return withRefreshCookie(issued, HttpStatus.CREATED);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return withRefreshCookie(authService.login(request), HttpStatus.OK);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(HttpServletRequest request) {
        String token = readRefreshCookie(request);
        return withRefreshCookie(authService.refresh(token), HttpStatus.OK);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        ResponseCookie cleared = ResponseCookie.from(REFRESH_COOKIE, "")
                .httpOnly(true).secure(secureCookie).sameSite("Strict")
                .path(REFRESH_PATH).maxAge(0).build();
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cleared.toString()).build();
    }

    @GetMapping("/me")
    public UserSummary me(@AuthenticationPrincipal AuthenticatedUser principal) {
        return UserSummary.from(principal.getUser(), principal.getOrganizationId());
    }

    private ResponseEntity<AuthResponse> withRefreshCookie(AuthService.IssuedSession issued, HttpStatus status) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE, issued.refreshToken())
                .httpOnly(true).secure(secureCookie).sameSite("Strict")
                .path(REFRESH_PATH).maxAge(refreshTokenDays * 24 * 60 * 60).build();
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(issued.response());
    }

    private String readRefreshCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (REFRESH_COOKIE.equals(cookie.getName()) && !cookie.getValue().isBlank()) {
                    return cookie.getValue();
                }
            }
        }
        throw new org.springframework.security.authentication.BadCredentialsException("Refresh cookie is missing");
    }
}
