package com.fpolizzi.smartlead.service;

import com.fpolizzi.smartlead.entity.Comment;
import com.fpolizzi.smartlead.entity.enums.Role;
import com.fpolizzi.smartlead.exception.MessageNotFoundException;
import com.fpolizzi.smartlead.repository.CommentRepository;
import com.fpolizzi.smartlead.security.CurrentUser;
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
        return commentRepository.save(new Comment(senderEmail, content, CurrentUser.username()));
    }

    /** Administrators and demo accounts see every message, everyone else only their own. */
    @Transactional(readOnly = true)
    public Page<Comment> findAll(Pageable pageable) {
        log.debug("Listing messages: page={}, size={}", pageable.getPageNumber(), pageable.getPageSize());
        return seesAllMessages()
                ? commentRepository.findAll(pageable)
                : commentRepository.findByOwnerUsername(CurrentUser.username(), pageable);
    }

    /** The message, if the current account may change it. */
    @Transactional(readOnly = true)
    public Comment getForEdit(Long messageId) {
        return editable(messageId);
    }

    /** Changes the stored message only: it is not analyzed again, and a lead opened from it stays as it is. */
    @Transactional
    public Comment update(Long messageId, String senderEmail, String content) {
        Comment comment = editable(messageId);
        comment.setSenderEmail(senderEmail);
        comment.setContent(content);
        log.debug("Updated message id={}", messageId);
        return comment;
    }

    private Comment editable(Long messageId) {
        return commentRepository.findById(messageId)
                .filter(comment -> seesAllMessages()
                        || comment.getOwnerUsername() != null
                        && comment.getOwnerUsername().equals(CurrentUser.username()))
                .orElseThrow(() -> new MessageNotFoundException(messageId));
    }

    private static boolean seesAllMessages() {
        return CurrentUser.hasRole(Role.ADMIN) || CurrentUser.hasRole(Role.DEMO);
    }
}
