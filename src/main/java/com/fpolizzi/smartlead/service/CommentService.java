package com.fpolizzi.smartlead.service;

import com.fpolizzi.smartlead.entity.Comment;
import com.fpolizzi.smartlead.repository.CommentRepository;
import com.fpolizzi.smartlead.util.LogSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommentService {

    private static final Logger log = LoggerFactory.getLogger(CommentService.class);

    private final CommentRepository commentRepository;

    public CommentService(CommentRepository commentRepository) {
        this.commentRepository = commentRepository;
    }

    /** Stores the raw inbound message. The sender email may be null when the form does not provide one. */
    @Transactional
    public Comment record(String senderEmail, String content) {
        log.debug("Storing comment: sender={}, contentLength={}",
                LogSanitizer.maskEmail(senderEmail), content == null ? 0 : content.length());
        return commentRepository.save(new Comment(senderEmail, content));
    }

    @Transactional(readOnly = true)
    public Page<Comment> findAll(Pageable pageable) {
        log.debug("Listing messages: page={}, size={}", pageable.getPageNumber(), pageable.getPageSize());
        return commentRepository.findAll(pageable);
    }
}
