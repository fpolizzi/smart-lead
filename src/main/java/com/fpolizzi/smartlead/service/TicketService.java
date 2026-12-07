package com.fpolizzi.smartlead.service;

import com.fpolizzi.smartlead.dto.LeadAnalysisResponse;
import com.fpolizzi.smartlead.dto.LeadFilter;
import com.fpolizzi.smartlead.entity.Comment;
import com.fpolizzi.smartlead.entity.Ticket;
import com.fpolizzi.smartlead.exception.LeadNotFoundException;
import com.fpolizzi.smartlead.repository.TicketRepository;
import com.fpolizzi.smartlead.repository.TicketSpecifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
        log.debug("Creating ticket: type={}, urgency={}, supportCategory={}",
                analysis.type(), analysis.urgency(), analysis.supportCategory());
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

    @Transactional(readOnly = true)
    public Ticket getById(Long leadId) {
        log.debug("Fetching lead id={}", leadId);
        return ticketRepository.findById(leadId).orElseThrow(() -> {
            log.warn("Lead id={} not found", leadId);
            return new LeadNotFoundException(leadId);
        });
    }
}
