package com.fpolizzi.smartlead.controller.web;

import com.fpolizzi.smartlead.entity.enums.Role;
import com.fpolizzi.smartlead.service.UserAccountService;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Form backing object for creating an account. */
public class UserForm {

    @NotNull
    @Pattern(regexp = "[A-Za-z0-9._-]{3,50}", message = "use 3 to 50 letters, digits, dots, dashes or underscores")
    private String username;

    @NotNull
    @Size(min = UserAccountService.MIN_PASSWORD_LENGTH, max = UserAccountService.MAX_PASSWORD_BYTES)
    private String password;

    @NotNull
    private Role role = Role.USER;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }
}
