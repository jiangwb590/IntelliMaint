package com.llmops.knowledge.service;

import com.llmops.knowledge.entity.FaultKnowledgeChunk;
import com.llmops.knowledge.repository.FaultKnowledgeChunkRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeExpiryService {

    private final FaultKnowledgeChunkRepository faultKnowledgeChunkRepository;

    /**
     * 每月1日凌晨2点扫描过期/即将过期的知识
     */
    @Scheduled(cron = "0 0 2 1 * *")
    public void scanExpiredKnowledge() {
        try {
            log.info("KnowledgeExpiryService: start scanning expired knowledge");
            List<FaultKnowledgeChunk> allEnabled = faultKnowledgeChunkRepository.findByEnabled(true);
            LocalDateTime now = LocalDateTime.now();
            List<FaultKnowledgeChunk> toUpdate = new ArrayList<>();

            for (FaultKnowledgeChunk chunk : allEnabled) {
                if (chunk.getCreatedAt() == null) {
                    continue;
                }
                int months = chunk.getValidPeriodMonths() != null ? chunk.getValidPeriodMonths() : 12;
                LocalDateTime expiryTime = chunk.getCreatedAt().plusMonths(months);
                long daysUntilExpiry = java.time.temporal.ChronoUnit.DAYS.between(now, expiryTime);

                if (daysUntilExpiry < 0) {
                    // 已过期
                    chunk.setVerificationStatus("expired");
                    toUpdate.add(chunk);
                    log.warn("Knowledge chunk expired: id={}, title={}, expiredAt={}",
                            chunk.getId(), chunk.getTitle(), expiryTime);
                } else if (daysUntilExpiry < 30) {
                    // 即将过期
                    chunk.setVerificationStatus("expiring_soon");
                    toUpdate.add(chunk);
                    log.warn("Knowledge chunk expiring soon: id={}, title={}, daysLeft={}, expiresAt={}",
                            chunk.getId(), chunk.getTitle(), daysUntilExpiry, expiryTime);
                }
            }

            if (!toUpdate.isEmpty()) {
                faultKnowledgeChunkRepository.saveAll(toUpdate);
                log.info("KnowledgeExpiryService: updated {} chunks", toUpdate.size());
            } else {
                log.info("KnowledgeExpiryService: no expiring knowledge found");
            }
        } catch (Exception e) {
            log.error("KnowledgeExpiryService: scanExpiredKnowledge failed", e);
        }
    }
}
