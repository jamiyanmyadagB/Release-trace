package com.releasetrace.identity;

import java.util.List;
import java.util.UUID;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AppUserDetailsService implements UserDetailsService {
    private final AppUserRepository users;

    public AppUserDetailsService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        List<AppUser> matches = users.findAllByEmailIgnoreCase(email);
        if (matches.isEmpty()) {
            throw new UsernameNotFoundException("Account not found");
        }
        // When several stakeholders share one inbox (demo setup), log in as the
        // ADMIN account (koorkon) so release/notification triggers still work.
        AppUser chosen = matches.stream()
                .filter(u -> u.getRole() == Role.ADMIN)
                .findFirst()
                .orElse(matches.get(0));
        return new AuthenticatedUser(chosen);
    }

    public AuthenticatedUser loadById(UUID id) {
        return users.findById(id)
                .map(AuthenticatedUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("Account not found"));
    }
}
