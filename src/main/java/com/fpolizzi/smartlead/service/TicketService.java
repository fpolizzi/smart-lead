package com.fpolizzi.smartlead.service;

import com.fpolizzi.smartlead.dto.LeadAnalysisResponse;
import com.fpolizzi.smartlead.dto.LeadFilter;
import com.fpolizzi.smartlead.entity.Comment;
import com.fpolizzi.smartlead.entity.Ticket;
import com.fpolizzi.smartlead.entity.enums.Category;
import com.fpolizzi.smartlead.entity.enums.LeadType;
import com.fpolizzi.smartlead.entity.enums.Priority;
import com.fpolizzi.smartlead.entity.enums.Role;
import com.fpolizzi.smartlead.exception.LeadNotFoundException;
import com.fpolizzi.smartlead.repository.TicketRepository;
import com.fpolizzi.smartlead.repository.TicketSpecifications;
import com.fpolizzi.smartlead.security.CurrentUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketService.class);

    private final TicketRepository ticketRepository;
    private final LeadAnalysisMapper mapper;

    public TicketService(TicketRepository ticketRepository, LeadAnalysisMapper mapper) {
        this.ticketRepository = ticketRepository;
        this.mapper = mapper;
    }

    @Transactional
    public Ticket createFromAnalysis(LeadAnalysisResponse analysis, Comment comment) {
        log.debug("Creating ticket: type={}, urgency={}, category={}",
                analysis.type(), analysis.urgency(), analysis.category());
        return ticketRepository.save(mapper.toTicket(analysis, comment));
    }

    @Transactional(readOnly = true)
    public Page<Ticket> findAll(Pageable pageable) {
        log.debug("Listing leads: page={}, size={}", pageable.getPageNumber(), pageable.getPageSize());
        return ticketRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Page<Ticket> search(LeadFilter filter, Pageable pageable) {
        log.debug("Searching leads: page={}, size={}, filtered={}",
                pageable.getPageNumber(), pageable.getPageSize(), !filter.isEmpty());
        return ticketRepository.findAll(TicketSpecifications.from(filter), pageable);
    }

    /**
     * Administrators and demo accounts can read any lead, everyone else only a lead opened from their own message.
     * A lead the caller may not read is reported as not found, so that ids cannot be probed.
     */
    @Transactional(readOnly = true)
    public Ticket getById(Long leadId) {
        log.debug("Fetching lead id={}", leadId);
        return ticketRepository.findById(leadId).filter(TicketService::isReadable).orElseThrow(() -> {
            log.warn("Lead id={} not found", leadId);
            return new LeadNotFoundException(leadId);
        });
    }

    private static boolean isReadable(Ticket ticket) {
        if (CurrentUser.hasRole(Role.ADMIN) || CurrentUser.hasRole(Role.DEMO)) {
            return true;
        }
        String owner = ticket.getComment().getOwnerUsername();
        return owner != null && owner.equals(CurrentUser.username());
    }

    /** A category that does not fit the lead type is dropped, as Ticket does not allow it. */
    @Transactional
    public Ticket update(Long leadId, String title, LeadType leadType, Category category,
                         Priority priority, String summary) {
        Ticket ticket = getById(leadId);
        ticket.setTitle(title);
        ticket.setLeadType(leadType);
        ticket.setCategory(category != null && category.appliesTo(leadType) ? category : null);
        ticket.setPriority(priority);
        ticket.setSummary(summary);
        log.debug("Updated lead id={}", leadId);
        return ticket;
    }

    /**
     * Deletes the leads that exist among the given ids and returns how many that was.
     * Their source messages are kept.
     */
    @Transactional
    public int delete(List<Long> leadIds) {
        List<Ticket> tickets = ticketRepository.findAllById(leadIds);
        ticketRepository.deleteAll(tickets);
        log.info("Deleted {} lead(s)", tickets.size());
        return tickets.size();
    }
}
