package com.fpolizzi.smartlead.controller.web;

import com.fpolizzi.smartlead.dto.LeadFilter;
import com.fpolizzi.smartlead.dto.LeadResponse;
import com.fpolizzi.smartlead.entity.Ticket;
import com.fpolizzi.smartlead.entity.enums.Category;
import com.fpolizzi.smartlead.entity.enums.LeadType;
import com.fpolizzi.smartlead.entity.enums.Priority;
import com.fpolizzi.smartlead.service.TicketService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Set;

@Controller
@RequestMapping("/ui/leads")
public class LeadWebController {

    private static final Logger log = LoggerFactory.getLogger(LeadWebController.class);
    private static final Set<String> SORTABLE = Set.of("id", "title", "leadType", "priority", "createdAt");

    private final TicketService ticketService;

    public LeadWebController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping
    public String list(@PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
                       // Unparseable filter values leave that filter unset instead of failing the page.
                       @ModelAttribute("filter") LeadFilter filter,
                       BindingResult ignored,
                       Model model) {
        Pageable sorted = SortSupport.sanitize(pageable, SORTABLE);
        model.addAttribute("leads", ticketService.search(filter, sorted).map(LeadResponse::from));
        model.addAttribute("filterParams", filter.toParams());
        model.addAttribute("filtered", !filter.isEmpty());
        model.addAttribute("leadTypes", LeadType.values());
        model.addAttribute("priorities", Priority.values());
        model.addAttribute("categories", Category.values());
        SortSupport.addSortAttributes(model, sorted.getSort());
        return "leads/list";
    }

    /** A missing lead is rendered as a 404-page by WebExceptionHandler. */
    @GetMapping("/{leadId}")
    public String detail(@PathVariable Long leadId, Model model) {
        log.debug("GET /ui/leads/{}", leadId);
        model.addAttribute("lead", LeadResponse.from(ticketService.getById(leadId)));
        return "leads/detail";
    }

    @GetMapping("/{leadId}/edit")
    public String editForm(@PathVariable Long leadId, Model model) {
        model.addAttribute("leadForm", LeadForm.from(ticketService.getById(leadId)));
        return editView(leadId, model);
    }

    @PostMapping("/{leadId}/edit")
    public String update(@PathVariable Long leadId,
                         @Valid @ModelAttribute("leadForm") LeadForm form,
                         BindingResult bindingResult,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return editView(leadId, model);
        }
        Ticket ticket = ticketService.update(leadId, form.getTitle(), form.getLeadType(), form.getCategory(),
                form.getPriority(), form.getSummary());
        redirectAttributes.addFlashAttribute("success", "Lead " + leadId + " saved.");
        log.debug("Saved lead id={}, type={}", leadId, ticket.getLeadType());
        return "redirect:/ui/leads/" + leadId;
    }

    /**
     * Deletes the selected leads and returns to the first page of the list,
     * keeping the filters, sort and page size the request came with.
     */
    @PostMapping("/delete")
    public String delete(@RequestParam(required = false) List<Long> ids,
                         @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
                         @ModelAttribute("filter") LeadFilter filter,
                         BindingResult ignored,
                         RedirectAttributes redirectAttributes) {
        if (ids == null || ids.isEmpty()) {
            redirectAttributes.addFlashAttribute("warning", "No leads selected.");
        } else {
            int deleted = ticketService.delete(ids);
            redirectAttributes.addFlashAttribute("success", "Deleted " + deleted + " lead(s).");
        }
        Pageable sorted = SortSupport.sanitize(pageable, SORTABLE);
        Sort.Order order = sorted.getSort().iterator().next();
        filter.toParams().forEach((name, value) -> redirectAttributes.addAttribute(name, value.toString()));
        redirectAttributes.addAttribute("size", sorted.getPageSize());
        redirectAttributes.addAttribute("sort", order.getProperty() + "," + (order.isAscending() ? "asc" : "desc"));
        return "redirect:/ui/leads";
    }

    private String editView(Long leadId, Model model) {
        model.addAttribute("leadId", leadId);
        model.addAttribute("leadTypes", LeadType.values());
        model.addAttribute("priorities", Priority.values());
        model.addAttribute("categories", Category.values());
        return "leads/edit";
    }
}
