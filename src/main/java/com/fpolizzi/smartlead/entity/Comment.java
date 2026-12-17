package com.fpolizzi.smartlead.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Created by fpolizzi on 10/25/26
 */
@Entity
public class Comment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column
    private String senderEmail;

    @Column(length = 2000)
    private String content;

    /** Username of the account that submitted the message; null for messages older than logins. */
    @Column(updatable = false, length = 50)
    private String ownerUsername;

    @Column(updatable = false)
    @CreationTimestamp
    private LocalDateTime createdAt;

    public Comment() {
    }

    public Comment(String senderEmail, String content) {
        this.senderEmail = senderEmail;
        this.content = content;
    }

    public Comment(String senderEmail, String content, String ownerUsername) {
        this(senderEmail, content);
        this.ownerUsername = ownerUsername;
    }

    public Long getId() {
        return id;
    }


    public String getSenderEmail() {
        return senderEmail;
    }

    public void setSenderEmail(String senderEmail) {
        this.senderEmail = senderEmail;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getOwnerUsername() {
        return ownerUsername;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
