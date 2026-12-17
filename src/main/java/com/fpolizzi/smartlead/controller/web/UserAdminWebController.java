package com.fpolizzi.smartlead.controller.web;

import com.fpolizzi.smartlead.entity.enums.Role;
import com.fpolizzi.smartlead.exception.UserAccountException;
import com.fpolizzi.smartlead.service.UserAccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.RequestContextUtils;

@Controller
@RequestMapping("/ui/admin/users")
public class UserAdminWebController {

    private static final String REDIRECT = "redirect:/ui/admin/users";

    private final UserAccountService accounts;

    public UserAdminWebController(UserAccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("userForm", new UserForm());
        return view(model);
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("userForm") UserForm form,
                         BindingResult binding,
                         Model model,
                         RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            return view(model);
        }
        accounts.create(form.getUsername(), form.getPassword(), form.getRole());
        redirect.addFlashAttribute("success", "Account " + form.getUsername() + " created.");
        return REDIRECT;
    }

    @PostMapping("/{userId}/role")
    public String changeRole(@PathVariable Long userId, @RequestParam Role role, RedirectAttributes redirect) {
        accounts.changeRole(userId, role);
        redirect.addFlashAttribute("success", "Role saved.");
        return REDIRECT;
    }

    @PostMapping("/{userId}/enabled")
    public String setEnabled(@PathVariable Long userId, @RequestParam boolean enabled, RedirectAttributes redirect) {
        accounts.setEnabled(userId, enabled);
        redirect.addFlashAttribute("success", enabled ? "Account enabled." : "Account disabled.");
        return REDIRECT;
    }

    @PostMapping("/{userId}/password")
    public String resetPassword(@PathVariable Long userId, @RequestParam String password, RedirectAttributes redirect) {
        accounts.resetPassword(userId, password);
        redirect.addFlashAttribute("success", "Password changed.");
        return REDIRECT;
    }

    @ExceptionHandler(UserAccountException.class)
    public String rejected(UserAccountException e, HttpServletRequest request) {
        RequestContextUtils.getOutputFlashMap(request).put("warning", e.getMessage());
        return REDIRECT;
    }

    private String view(Model model) {
        model.addAttribute("users", accounts.findAll());
        model.addAttribute("roles", Role.values());
        return "admin/users";
    }
}
