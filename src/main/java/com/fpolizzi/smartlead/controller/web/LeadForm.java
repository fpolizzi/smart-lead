package com.fpolizzi.smartlead.controller.web;

import com.fpolizzi.smartlead.entity.Ticket;
import com.fpolizzi.smartlead.entity.enums.Category;
import com.fpolizzi.smartlead.entity.enums.LeadType;
import com.fpolizzi.smartlead.entity.enums.Priority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Form backing object for editing a lead. The constraints mirror Ticket.
 * Only these fields can be changed; the id, creation date and source message cannot.
 */
public class LeadForm {

    @NotBlank
    @Size(max = 255)
    private String title;

    @NotNull
    private LeadType leadType;

    /** Ignored unless leadType is SUPPORT. */
    private Category category;

    @NotNull
    private Priority priority;

    @NotBlank
    @Size(max = 1000)
    private String summary;

    public static LeadForm from(Ticket ticket) {
        LeadForm form = new LeadForm();
        form.setTitle(ticket.getTitle());
        form.setLeadType(ticket.getLeadType());
        form.setCategory(ticket.getCategory());
        form.setPriority(ticket.getPriority());
        form.setSummary(ticket.getSummary());
        return form;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public LeadType getLeadType() {
        return leadType;
    }

    public void setLeadType(LeadType leadType) {
        this.leadType = leadType;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public String getSummary() {
        return summary;
    }

    /** Browsers submit line breaks as CRLF, which would count twice against the length limit. */
    public void setSummary(String summary) {
        this.summary = summary == null ? null : summary.replace("\r\n", "\n");
    }
}
