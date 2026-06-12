package com.ainxy.aibusinesshelper.repository;

import com.ainxy.aibusinesshelper.entity.KnowledgeDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KnowledgeDocumentRepository extends JpaRepository<KnowledgeDocument, Long> {

    Optional<KnowledgeDocument> findByDocIdAndDeletedFalse(String docId);

    Optional<KnowledgeDocument> findByDocId(String docId);

    List<KnowledgeDocument> findByUserIdAndDeletedFalseOrderByCreatedAtDesc(String userId);

    List<KnowledgeDocument> findByUserIdOrderByCreatedAtDesc(String userId);

    List<KnowledgeDocument> findByStatusAndDeletedFalse(String status);

    int countByUserIdAndDeletedFalse(String userId);

    boolean existsByDocId(String docId);

    boolean existsByUserIdAndDocNameAndDeletedFalse(String userId, String docName);
}