package com.fpolizzi.smartlead.controller.web;

import com.fpolizzi.smartlead.service.UserAccountService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Form backing object for changing the own password. */
public class PasswordForm {

    @NotBlank
    private String currentPassword;

    @NotNull
    @Size(min = UserAccountService.MIN_PASSWORD_LENGTH, max = UserAccountService.MAX_PASSWORD_BYTES)
    private String newPassword;

    @NotNull
    private String confirmation;

    public String getCurrentPassword() {
        return currentPassword;
    }

    public void setCurrentPassword(String currentPassword) {
        this.currentPassword = currentPassword;
    }

    public String getNewPassword() {
        return newPassword;
    }

    public void setNewPassword(String newPassword) {
        this.newPassword = newPassword;
    }

    public String getConfirmation() {
        return confirmation;
    }

    public void setConfirmation(String confirmation) {
        this.confirmation = confirmation;
    }
}
