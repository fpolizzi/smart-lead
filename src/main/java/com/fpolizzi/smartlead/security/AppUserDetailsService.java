package com.fpolizzi.smartlead.security;

import com.fpolizzi.smartlead.config.datasource.RoutingDataSource;
import com.fpolizzi.smartlead.entity.AppUser;
import com.fpolizzi.smartlead.repository.AppUserRepository;
import org.springframework.security.core.userdetails.User;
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
    public UserDetails loadUserByUsername(String username) {
        // Always the primary database: a logged-in demo sending other credentials must not have them
        // checked against the demo database, where a demo user controls the accounts.
        AppUser user = RoutingDataSource.onPrimary(() -> users.findByUsername(username))
                .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
        return User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .roles(user.getRole().name())
                .disabled(!user.isEnabled())
                .build();
    }
}
