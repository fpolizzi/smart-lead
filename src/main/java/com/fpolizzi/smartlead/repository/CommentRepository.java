package com.fpolizzi.smartlead.repository;

import com.fpolizzi.smartlead.entity.Comment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    Page<Comment> findByOwnerUsername(String ownerUsername, Pageable pageable);
}
