package com.ainxy.aibusinesshelper.controller;

import com.ainxy.aibusinesshelper.util.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final JwtUtil jwtUtil;

    @PostMapping("/documents")
    public ResponseEntity<?> uploadDocument(
            @RequestParam("file") MultipartFile file,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(value = "userId", required = false) String userId) {
        
        String effectiveUserId = extractUserId(authorization, userId);
        
        log.info("Uploading document: fileName={}, userId={}", file.getOriginalFilename(), effectiveUserId);
        
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body("文件不能为空");
        }
        
        String docType = getFileType(file.getOriginalFilename());
        
        Map<String, Object> response = new HashMap<>();
        response.put("docId", "doc-" + System.currentTimeMillis());
        response.put("fileName", file.getOriginalFilename());
        response.put("fileType", docType);
        response.put("status", "UPLOADED");
        response.put("message", "文件上传成功，正在处理中");
        
        return ResponseEntity.ok(response);
    }

    @GetMapping("/documents")
    public ResponseEntity<?> listDocuments(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(value = "userId", required = false) String userId) {
        
        String effectiveUserId = extractUserId(authorization, userId);
        log.info("Listing documents for user: {}", effectiveUserId);
        
        return ResponseEntity.ok(java.util.Collections.emptyList());
    }

    @GetMapping("/documents/{docId}")
    public ResponseEntity<?> getDocument(@PathVariable String docId) {
        log.info("Getting document: {}", docId);
        
        Map<String, Object> response = new HashMap<>();
        response.put("docId", docId);
        response.put("status", "NOT_FOUND");
        
        return ResponseEntity.notFound().build();
    }

    @DeleteMapping("/documents/{docId}")
    public ResponseEntity<?> deleteDocument(@PathVariable String docId) {
        log.info("Deleting document: {}", docId);
        
        return ResponseEntity.ok().build();
    }

    @PostMapping("/query")
    public ResponseEntity<?> queryKnowledge(
            @RequestParam String query,
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestParam(value = "userId", required = false) String userId) {
        
        String effectiveUserId = extractUserId(authorization, userId);
        log.info("Querying knowledge: query={}, userId={}", query, effectiveUserId);
        
        Map<String, Object> response = new HashMap<>();
        response.put("query", query);
        response.put("results", java.util.Collections.emptyList());
        
        return ResponseEntity.ok(response);
    }

    private String getFileType(String fileName) {
        if (fileName == null) {
            return "unknown";
        }
        String extension = fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();
        return switch (extension) {
            case "txt" -> "TEXT";
            case "pdf" -> "PDF";
            case "doc", "docx" -> "DOCUMENT";
            case "xls", "xlsx" -> "SPREADSHEET";
            case "ppt", "pptx" -> "PRESENTATION";
            default -> "OTHER";
        };
    }

    private String extractUserId(String authorization, String requestUserId) {
        if (authorization != null && authorization.startsWith("Bearer ")) {
            String token = authorization.substring(7);
            String userId = jwtUtil.extractUserId(token);
            if (userId != null) {
                return userId;
            }
        }
        
        if (requestUserId != null && !requestUserId.isEmpty()) {
            return requestUserId;
        }
        
        return "anonymous";
    }
}