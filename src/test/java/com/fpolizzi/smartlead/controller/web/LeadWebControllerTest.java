package com.fpolizzi.smartlead.controller.web;

import com.fpolizzi.smartlead.dto.LeadFilter;
import com.fpolizzi.smartlead.entity.Comment;
import com.fpolizzi.smartlead.entity.Ticket;
import com.fpolizzi.smartlead.entity.enums.LeadType;
import com.fpolizzi.smartlead.entity.enums.Priority;
import com.fpolizzi.smartlead.exception.LeadNotFoundException;
import com.fpolizzi.smartlead.service.TicketService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LeadWebControllerTest {

    @Test
    void listRendersPagedLeads() throws Exception {
        TicketService tickets = mock(TicketService.class);
        Ticket ticket = ticket(42L, comment(7L));
        when(tickets.search(any(), any())).thenReturn(
            new PageImpl<>(List.of(ticket), PageRequest.of(0, 20), 1));

        mvc(tickets).perform(get("/ui/leads"))
            .andExpect(status().isOk())
            .andExpect(view().name("leads/list"))
            .andExpect(model().attributeExists("leads"));
    }

    @Test
    void detailRendersLead() throws Exception {
        TicketService tickets = mock(TicketService.class);
        when(tickets.getById(42L)).thenReturn(ticket(42L, comment(7L)));

        mvc(tickets).perform(get("/ui/leads/42"))
            .andExpect(status().isOk())
            .andExpect(view().name("leads/detail"))
            .andExpect(model().attributeExists("lead"));
    }

    @Test
    void unknownLeadRendersErrorPageWith404() throws Exception {
        TicketService tickets = mock(TicketService.class);
        when(tickets.getById(999L)).thenThrow(new LeadNotFoundException(999L));

        mvc(tickets).perform(get("/ui/leads/999"))
            .andExpect(status().isNotFound())
            .andExpect(view().name("error"))
            .andExpect(model().attribute("message", "Lead 999 not found"));
    }

    @Test
    void sortByTitleAscendingIsPassedToService() throws Exception {
        TicketService tickets = mock(TicketService.class);
        when(tickets.search(any(), any())).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        mvc(tickets).perform(get("/ui/leads").param("sort", "title,asc"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("sortProperty", "title"))
            .andExpect(model().attribute("sortDirection", "asc"));

        Pageable sent = sentPageable(tickets);
        assertThat(sent.getSort().getOrderFor("title").isAscending()).isTrue();
    }

    @Test
    void unknownSortColumnFallsBackToCreatedAtDescending() throws Exception {
        TicketService tickets = mock(TicketService.class);
        when(tickets.search(any(), any())).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        mvc(tickets).perform(get("/ui/leads").param("sort", "bogus,asc"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("sortProperty", "createdAt"))
            .andExpect(model().attribute("sortDirection", "desc"));

        assertThat(sentPageable(tickets).getSort().getOrderFor("createdAt").isDescending()).isTrue();
    }

    @Test
    void defaultSortIsCreatedAtDescending() throws Exception {
        TicketService tickets = mock(TicketService.class);
        when(tickets.search(any(), any())).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        mvc(tickets).perform(get("/ui/leads"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("sortProperty", "createdAt"))
            .andExpect(model().attribute("sortDirection", "desc"));
    }

    @Test
    void filterParametersAreBoundAndPassedToService() throws Exception {
        TicketService tickets = mock(TicketService.class);
        when(tickets.search(any(), any())).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        mvc(tickets).perform(get("/ui/leads")
                .param("searchString", "  demo ").param("priority", "HIGH").param("leadType", "SUPPORT")
                .param("createdFrom", "2026-01-02"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("filtered", true));

        ArgumentCaptor<LeadFilter> captor = ArgumentCaptor.forClass(LeadFilter.class);
        verify(tickets).search(captor.capture(), any());
        LeadFilter filter = captor.getValue();
        assertThat(filter.searchString()).isEqualTo("demo");
        assertThat(filter.priority()).isEqualTo(Priority.HIGH);
        assertThat(filter.leadType()).isEqualTo(LeadType.SUPPORT);
        assertThat(filter.createdFrom()).hasToString("2026-01-02");
    }

    @Test
    void invalidFilterValuesAreIgnored() throws Exception {
        TicketService tickets = mock(TicketService.class);
        when(tickets.search(any(), any())).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        mvc(tickets).perform(get("/ui/leads").param("priority", "NOPE").param("createdTo", "not-a-date"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("filtered", false));

        ArgumentCaptor<LeadFilter> captor = ArgumentCaptor.forClass(LeadFilter.class);
        verify(tickets).search(captor.capture(), any());
        assertThat(captor.getValue().isEmpty()).isTrue();
    }

    @Test
    void editFormIsPrefilled() throws Exception {
        TicketService tickets = mock(TicketService.class);
        when(tickets.getById(42L)).thenReturn(ticket(42L, comment(7L)));

        mvc(tickets).perform(get("/ui/leads/42/edit"))
            .andExpect(status().isOk())
            .andExpect(view().name("leads/edit"))
            .andExpect(model().attributeExists("leadForm"));
    }

    @Test
    void editingUnknownLeadRenders404() throws Exception {
        TicketService tickets = mock(TicketService.class);
        when(tickets.getById(999L)).thenThrow(new LeadNotFoundException(999L));

        mvc(tickets).perform(get("/ui/leads/999/edit"))
            .andExpect(status().isNotFound());
    }

    @Test
    void validEditIsSavedAndRedirectsToDetail() throws Exception {
        TicketService tickets = mock(TicketService.class);
        when(tickets.update(any(), any(), any(), any(), any(), any())).thenReturn(ticket(42L, comment(7L)));

        mvc(tickets).perform(post("/ui/leads/42/edit")
                .param("title", "New title").param("leadType", "PARTNERSHIP").param("category", "")
                .param("priority", "LOW").param("summary", "line one\r\nline two"))
            .andExpect(redirectedUrl("/ui/leads/42"))
            .andExpect(flash().attributeExists("success"));

        verify(tickets).update(42L, "New title", LeadType.PARTNERSHIP, null, Priority.LOW, "line one\nline two");
    }

    @Test
    void invalidEditRedisplaysFormWithoutSaving() throws Exception {
        TicketService tickets = mock(TicketService.class);

        mvc(tickets).perform(post("/ui/leads/42/edit")
                .param("title", " ").param("leadType", "SUPPORT").param("priority", "LOW").param("summary", ""))
            .andExpect(status().isOk())
            .andExpect(view().name("leads/edit"))
            .andExpect(model().attributeHasFieldErrors("leadForm", "title", "summary"));

        verifyNoInteractions(tickets);
    }

    @Test
    void deleteRemovesSelectedLeadsAndKeepsListState() throws Exception {
        TicketService tickets = mock(TicketService.class);
        when(tickets.delete(List.of(1L, 2L))).thenReturn(2);

        mvc(tickets).perform(post("/ui/leads/delete")
                .param("ids", "1", "2").param("priority", "HIGH").param("createdFrom", "2026-01-02")
                .param("size", "10").param("sort", "title,asc"))
            .andExpect(redirectedUrl("/ui/leads?priority=HIGH&createdFrom=2026-01-02&size=10&sort=title%2Casc"))
            .andExpect(flash().attribute("success", "Deleted 2 lead(s)."));
    }

    @Test
    void deleteWithNothingSelectedWarns() throws Exception {
        TicketService tickets = mock(TicketService.class);

        mvc(tickets).perform(post("/ui/leads/delete"))
            .andExpect(status().is3xxRedirection())
            .andExpect(flash().attribute("warning", "No leads selected."));

        verifyNoInteractions(tickets);
    }

    private static Pageable sentPageable(TicketService tickets) {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(tickets).search(any(), captor.capture());
        return captor.getValue();
    }

    private MockMvc mvc(TicketService tickets) {
        return MockMvcBuilders.standaloneSetup(new LeadWebController(tickets))
            .setControllerAdvice(new WebExceptionHandler())
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .build();
    }

    private static Comment comment(Long id) {
        Comment comment = new Comment("alice@example.com", "Need a demo for 100 users");
        ReflectionTestUtils.setField(comment, "id", id);
        return comment;
    }

    private static Ticket ticket(Long id, Comment comment) {
        Ticket ticket = new Ticket("Enterprise Demo Request", LeadType.DEMO_REQUEST, null, Priority.HIGH,
            "Inquiry for 100 users", comment);
        ReflectionTestUtils.setField(ticket, "id", id);
        return ticket;
    }
}
