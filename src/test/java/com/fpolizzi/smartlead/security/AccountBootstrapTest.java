package com.fpolizzi.smartlead.security;

import com.fpolizzi.smartlead.entity.enums.Role;
import com.fpolizzi.smartlead.repository.AppUserRepository;
import com.fpolizzi.smartlead.service.UserAccountService;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountBootstrapTest {

    private final AppUserRepository users = mock(AppUserRepository.class);
    private final UserAccountService accounts = mock(UserAccountService.class);

    private AccountBootstrap bootstrap(BootstrapProperties.Account demo) {
        when(users.existsByRoleAndEnabledTrue(Role.ADMIN)).thenReturn(true);
        BootstrapProperties properties = new BootstrapProperties(
                new BootstrapProperties.Account("admin", "admin-password"), null, demo);
        return new AccountBootstrap(properties, users, accounts);
    }

    @Test
    void createsTheDemoAccountWhenItsPasswordIsSet() {
        bootstrap(new BootstrapProperties.Account("demo", "demo-password")).run(null);

        verify(accounts).create("demo", "demo-password", Role.DEMO);
    }

    @Test
    void createsNoDemoAccountWithoutAPassword() {
        bootstrap(new BootstrapProperties.Account("demo", "")).run(null);

        verify(accounts, never()).create(anyString(), anyString(), any());
    }

    @Test
    void doesNotCreateTheDemoAccountTwice() {
        AccountBootstrap bootstrap = bootstrap(new BootstrapProperties.Account("demo", "demo-password"));
        when(users.existsByUsername("demo")).thenReturn(true);

        bootstrap.run(null);

        verify(accounts, never()).create("demo", "demo-password", Role.DEMO);
    }
}
