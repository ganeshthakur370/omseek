package com.omseek.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import java.util.Map;
import java.util.UUID;

@Service
public class auditservice {

    private final auditlogrepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public auditservice(auditlogrepository auditLogRepository, ObjectMapper objectMapper) {
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    public void log(UUID userId, String action, String entityType, UUID entityId,
                    Map<String, Object> oldValues, Map<String,Object> newValues,
                    HttpServletRequest request) {
        try {
            var log = new auditlog();
            log.setUserId(userId);
            log.setAction(action);
            log.setEntityType(entityType);
            log.setEntityId(entityId);
            log.setOldValues(oldValues != null ? objectMapper.writeValueAsString(oldValues) : null);
            log.setNewValues(newValues != null ? objectMapper.writeValueAsString(newValues) : null);
            log.setIpAddress(getClientIp(request));
            log.setUserAgent(request != null ? request.getHeader("User-Agent") : null);
            auditLogRepository.save(log);
        } catch (Exception e) {
                                                                 
        }
    }

    private String getClientIp(HttpServletRequest request) {
        if (request == null) return null;
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isBlank()) {
            return ip.split(",")[0].trim();
        }
        ip = request.getHeader("X-Real-IP");
        if (ip != null && !ip.isBlank()) {
            return ip;
        }
        return request.getRemoteAddr();
    }
}