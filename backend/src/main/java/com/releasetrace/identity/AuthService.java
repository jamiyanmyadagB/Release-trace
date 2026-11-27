package com.releasetrace.identity;

import com.releasetrace.identity.AuthDtos.AuthResponse;
import com.releasetrace.identity.AuthDtos.LoginRequest;
import com.releasetrace.identity.AuthDtos.RegisterRequest;
import com.releasetrace.identity.AuthDtos.UserSummary;
import java.util.UUID;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final OrganizationRepository organizations;
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(OrganizationRepository organizations, AppUserRepository users,
                       PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager,
                       JwtService jwtService) {
        this.organizations = organizations;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public IssuedSession register(RegisterRequest request) {
        if (users.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateEmailException();
        }
        Organization organization = organizations.save(new Organization(request.organizationName()));
        AppUser admin = users.save(new AppUser(organization, request.fullName(), request.email(),
                passwordEncoder.encode(request.password()), Role.ADMIN, request.stakeholderType(), true));
        return issue(admin);
    }

    @Transactional(readOnly = true)
    public IssuedSession login(LoginRequest request) {
        var authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.email(), request.password()));
        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        return issue(principal.getUser());
    }

    @Transactional(readOnly = true)
    public IssuedSession refresh(String refreshToken) {
        try {
            UUID userId = jwtService.readRefreshUserId(refreshToken);
            AppUser user = users.findById(userId)
                    .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));
            return issue(user);
        } catch (BadCredentialsException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new BadCredentialsException("Invalid refresh token", exception);
        }
    }

    private IssuedSession issue(AppUser user) {
        AuthResponse response = new AuthResponse(jwtService.createAccessToken(user), "Bearer",
                jwtService.getAccessLifetimeSeconds(), UserSummary.from(user));
        return new IssuedSession(response, jwtService.createRefreshToken(user));
    }

    public record IssuedSession(AuthResponse response, String refreshToken) { }
}
