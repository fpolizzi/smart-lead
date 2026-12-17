package com.fpolizzi.smartlead.controller.web;

import com.fpolizzi.smartlead.exception.UserAccountException;
import com.fpolizzi.smartlead.security.LoginAttemptLimiter;
import com.fpolizzi.smartlead.service.UserAccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Lets the logged-in account change its own password. */
@Controller
@RequestMapping("/ui/account/password")
public class AccountWebController {

    private static final String VIEW = "account/password";

    private final UserAccountService accounts;
    private final LoginAttemptLimiter limiter;

    public AccountWebController(UserAccountService accounts, LoginAttemptLimiter limiter) {
        this.accounts = accounts;
        this.limiter = limiter;
    }

    @GetMapping
    public String form(@ModelAttribute("passwordForm") PasswordForm form) {
        return VIEW;
    }

    @PostMapping
    public String change(@Valid @ModelAttribute("passwordForm") PasswordForm form,
                         BindingResult binding,
                         HttpServletRequest request,
                         RedirectAttributes redirect) {
        if (!binding.hasFieldErrors("newPassword") && !form.getNewPassword().equals(form.getConfirmation())) {
            binding.rejectValue("confirmation", "mismatch", "the two new passwords differ");
        }
        if (binding.hasErrors()) {
            return VIEW;
        }
        try {
            if (!accounts.changeOwnPassword(form.getCurrentPassword(), form.getNewPassword(),
                    request.getSession().getId())) {
                limiter.recordFailure(request.getRemoteAddr());
                binding.rejectValue("currentPassword", "wrong", "is not your current password");
                return VIEW;
            }
        } catch (UserAccountException e) {
            binding.rejectValue("newPassword", "rejected", e.getMessage());
            return VIEW;
        }
        redirect.addFlashAttribute("success", "Password changed.");
        return "redirect:/ui/account/password";
    }
}
