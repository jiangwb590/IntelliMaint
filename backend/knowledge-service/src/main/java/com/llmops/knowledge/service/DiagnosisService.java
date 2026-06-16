package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.DiagnosisRequestDTO;
import com.llmops.knowledge.entity.DiagnosisRequest;
import com.llmops.knowledge.entity.Equipment;
import com.llmops.knowledge.entity.FaultCase;
import com.llmops.knowledge.repository.DiagnosisRequestRepository;
import com.llmops.knowledge.repository.EquipmentRepository;
import com.llmops.knowledge.repository.FaultCaseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DiagnosisService {

    private final DiagnosisRequestRepository diagnosisRepository;
    private final FaultCaseRepository faultCaseRepository;
    private final EquipmentRepository equipmentRepository;
    private final FaultKnowledgeIndexService faultKnowledgeIndexService;
    private final RestTemplate restTemplate;
    
    @Value("${workflow.service.url:http://localhost:8085}")
    private String workflowServiceUrl;

    public List<DiagnosisRequestDTO> listByWorkspace(UUID workspaceId) {
        return diagnosisRepository.findByWorkspaceIdOrderByCreatedAtDesc(workspaceId)
            .stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    @Transactional
    public DiagnosisRequestDTO create(UUID workspaceId, DiagnosisRequestDTO dto) {
        // 1. 保存诊断请求
        DiagnosisRequest request = new DiagnosisRequest();
        request.setWorkspaceId(workspaceId);
        request.setEquipmentId(dto.getEquipmentId());
        request.setTitle(dto.getTitle());
        request.setDescription(dto.getDescription());
        if (dto.getImageUrls() != null) {
            request.setImageUrls(String.join(",", dto.getImageUrls()));
        }
        DiagnosisRequest saved = diagnosisRepository.save(request);
        
        // 2. 创建故障案例
        UUID faultCaseId = null;
        try {
            FaultCase faultCase = new FaultCase();
            faultCase.setWorkspaceId(workspaceId);
            faultCase.setEquipmentId(dto.getEquipmentId());
            faultCase.setDiagnosisRequestId(saved.getId());
            faultCase.setTitle(dto.getTitle() != null ? dto.getTitle() : "待诊断故障");
            faultCase.setDescription(dto.getDescription());
            faultCase.setStatus("PENDING_DIAGNOSIS");
            faultCase.setRiskLevel("MEDIUM");
            faultCase.setSopProgress(0);
            
            // 生成 SOP 步骤
            List<Map<String, Object>> sopSteps = generateSopSteps(workspaceId, dto.getEquipmentId(), dto.getTitle(), dto.getDescription());
            faultCase.setSopSteps(sopSteps);
            
            FaultCase savedCase = faultCaseRepository.save(faultCase);
            faultCaseId = savedCase.getId();
            log.info("Created fault case {} for diagnosis request {}", faultCaseId, saved.getId());
        } catch (Exception e) {
            log.error("Failed to create fault case for diagnosis request: {}", saved.getId(), e);
        }
        
        // 3. 索引诊断请求
        faultKnowledgeIndexService.indexDiagnosis(workspaceId, saved);
        
        // 4. 异步触发多智能体诊断（使用新线程确保执行）
        if (faultCaseId != null) {
            final UUID finalFaultCaseId = faultCaseId;
            final UUID finalWorkspaceId = workspaceId;
            final DiagnosisRequestDTO finalDto = dto;
            
            new Thread(() -> {
                try {
                    Thread.sleep(1000); // 等待事务提交
                    
                    Map<String, Object> diagnoseRequest = new LinkedHashMap<>();
                    diagnoseRequest.put("faultCaseId", finalFaultCaseId.toString());
                    diagnoseRequest.put("workspaceId", finalWorkspaceId.toString());
                    if (finalDto.getEquipmentId() != null) {
                        diagnoseRequest.put("equipmentId", finalDto.getEquipmentId().toString());
                    }
                    diagnoseRequest.put("faultTitle", finalDto.getTitle());
                    diagnoseRequest.put("faultDescription", finalDto.getDescription());
                    
                    // 获取设备型号
                    if (finalDto.getEquipmentId() != null) {
                        Equipment equipment = equipmentRepository.findById(finalDto.getEquipmentId()).orElse(null);
                        if (equipment != null) {
                            diagnoseRequest.put("equipmentModel", equipment.getModel());
                        }
                    }
                    
                    String url = workflowServiceUrl + "/multi-agent/diagnose";
                    log.info("[DiagnosisService] Triggering multi-agent diagnosis: url={}, faultCaseId={}", url, finalFaultCaseId);
                    
                    // 设置 JSON Content-Type
                    org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
                    headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
                    org.springframework.http.HttpEntity<Map<String, Object>> entity = 
                            new org.springframework.http.HttpEntity<>(diagnoseRequest, headers);
                    
                    restTemplate.postForEntity(url, entity, Map.class);
                    
                    log.info("[DiagnosisService] Multi-agent diagnosis triggered successfully for faultCaseId: {}", finalFaultCaseId);
                } catch (Exception e) {
                    log.error("[DiagnosisService] Failed to trigger multi-agent diagnosis for faultCaseId: {}", finalFaultCaseId, e);
                }
            }).start();
        }
        
        return toDTO(saved);
    }

    /**
     * 生成 SOP 步骤
     * 优先级：知识库复盘数据 > 设备类型模板 > 通用模板
     */
    private List<Map<String, Object>> generateSopSteps(UUID workspaceId, UUID equipmentId, String title, String description) {
        // 1. 从知识库检索相关复盘数据
        String query = title != null ? title : (description != null ? description : "");
        
        log.info("[SOP] Generating SOP steps: workspaceId={}, equipmentId={}, query={}", workspaceId, equipmentId, query);
        
        if (query.length() > 0) {
            try {
                // 增加检索数量，确保能找到 case_review
                List<com.llmops.knowledge.dto.FaultRagSearchResultDTO> searchResults = 
                        faultKnowledgeIndexService.search(workspaceId, equipmentId, query, 10, "hybrid");
                
                log.info("[SOP] Search returned {} results", searchResults != null ? searchResults.size() : 0);
                
                if (searchResults != null && !searchResults.isEmpty()) {
                    // 查找 case_review 类型的知识
                    for (com.llmops.knowledge.dto.FaultRagSearchResultDTO result : searchResults) {
                        String sourceType = result.getSourceType();
                        log.info("[SOP] Found result: sourceType={}, title={}", sourceType, result.getTitle());
                        
                        if ("case_review".equals(sourceType)) {
                            // 优先从 metadata 获取结构化 SOP 步骤
                            Map<String, Object> metadata = result.getMetadata();
                            if (metadata != null && metadata.containsKey("sopSteps")) {
                                Object sopStepsObj = metadata.get("sopSteps");
                                if (sopStepsObj instanceof List) {
                                    @SuppressWarnings("unchecked")
                                    List<Map<String, Object>> stepsFromMetadata = (List<Map<String, Object>>) sopStepsObj;
                                    if (!stepsFromMetadata.isEmpty()) {
                                        log.info("[SOP] Found {} steps in metadata, returning", stepsFromMetadata.size());
                                        return stepsFromMetadata;
                                    }
                                }
                            }
                            
                            // 备用：从 content 解析
                            String content = result.getContent();
                            log.info("[SOP] No sopSteps in metadata, trying to parse content");
                            if (content != null && content.length() > 50) {
                                List<Map<String, Object>> steps = extractSopFromReview(content);
                                if (!steps.isEmpty()) {
                                    log.info("[SOP] Extracted {} steps from content", steps.size());
                                    return steps;
                                }
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("[SOP] Failed to search knowledge: {}", e.getMessage());
            }
        }
        
        // 2. 使用设备类型模板
        String equipmentType = getEquipmentType(equipmentId);
        log.info("[SOP] Using default template for equipment type: {}", equipmentType);
        return getDefaultSopSteps(equipmentType);
    }
    
    /**
     * 从复盘内容提取 SOP 步骤
     */
    private List<Map<String, Object>> extractSopFromReview(String content) {
        List<Map<String, Object>> steps = new ArrayList<>();
        
        log.info("[SOP] extractSopFromReview: content length={}", content.length());
        log.info("[SOP] content preview: {}", content.substring(0, Math.min(300, content.length())));
        
        // 使用正则匹配: 可选空格 + 数字 + 点 + 内容 (到下一个数字点或结尾)
        // 匹配格式如: "   1. 立即降负荷至70%..." 
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\\s*(\\d+)\\.\\s*([^\\d]+?)(?=\\s*\\d+\\.|$)");
        java.util.regex.Matcher matcher = pattern.matcher(content);
        
        while (matcher.find()) {
            String stepText = matcher.group(2).trim();
            // 去掉末尾分号
            if (stepText.endsWith("；") || stepText.endsWith(";")) {
                stepText = stepText.substring(0, stepText.length() - 1).trim();
            }
            // 过滤太短的内容
            if (stepText.length() >= 5) {
                Map<String, Object> step = new LinkedHashMap<>();
                step.put("text", stepText);
                step.put("done", false);
                step.put("source", "REVIEW");
                steps.add(step);
                log.info("[SOP] Extracted step {}: {}", steps.size(), stepText.substring(0, Math.min(50, stepText.length())));
            }
        }
        
        // 如果没提取到足够的步骤，清空并返回
        if (steps.size() < 2) {
            log.info("[SOP] Only {} steps extracted (< 2), will use template", steps.size());
            steps.clear();
        }
        
        return steps;
    }
    
    /**
     * 从内容中提取指定部分
     */
    private String extractSection(String content, String sectionName) {
        if (content == null) return null;
        
        // 尝试多种格式匹配
        String[] patterns = {sectionName + ":", sectionName + "：", sectionName};
        for (String pattern : patterns) {
            int start = content.indexOf(pattern);
            if (start >= 0) {
                start += pattern.length();
                int end = content.indexOf(";", start);
                if (end < 0) end = content.indexOf("；", start);
                if (end < 0) end = content.indexOf("\n", start);
                if (end < 0) end = content.length();
                String result = content.substring(start, end).trim();
                log.info("[SOP] extractSection: pattern={}, found={}", pattern, result.substring(0, Math.min(50, result.length())));
                return result;
            }
        }
        log.info("[SOP] extractSection: section {} not found", sectionName);
        return null;
    }
    
    /**
     * 获取设备类型
     */
    private String getEquipmentType(UUID equipmentId) {
        if (equipmentId == null) return "default";
        Equipment equipment = equipmentRepository.findById(equipmentId).orElse(null);
        if (equipment == null || equipment.getName() == null) return "default";
        
        String name = equipment.getName().toLowerCase();
        if (name.contains("泵")) return "pump";
        if (name.contains("压缩")) return "compressor";
        if (name.contains("电机")) return "motor";
        if (name.contains("减速")) return "gearbox";
        return "default";
    }
    
    /**
     * 根据设备类型获取默认 SOP 模板
     */
    private List<Map<String, Object>> getDefaultSopSteps(String equipmentType) {
        List<Map<String, Object>> steps = new ArrayList<>();
        
        String[] actions = switch (equipmentType) {
            case "pump" -> new String[]{
                "检查泵进出口压力是否正常",
                "检查轴承温度和振动值",
                "检查密封状态，确认无泄漏",
                "检查电机电流是否在额定范围内",
                "检查润滑油液位和油质",
                "停机检查叶轮和密封环磨损情况",
                "更换磨损部件，恢复运行",
                "记录维修过程和更换部件"
            };
            case "compressor" -> new String[]{
                "检查进气压力和排气压力",
                "检查排气温度是否超标",
                "检查冷却水流量和温度",
                "检查油位和油压是否正常",
                "检查各级气阀工作状态",
                "检查轴承振动和温度",
                "停机检查磨损部件并更换",
                "恢复运行并记录维修情况"
            };
            case "motor" -> new String[]{
                "检查电机绕组温度",
                "检查轴承温度和振动",
                "测量绝缘电阻",
                "检查三相电流平衡度",
                "检查冷却风扇工作状态",
                "检查接线端子紧固情况",
                "处理故障点并更换损坏部件",
                "绝缘测试合格后恢复运行"
            };
            case "gearbox" -> new String[]{
                "检查齿轮箱油温和油位",
                "检查输入/输出轴振动",
                "检查齿轮啮合声音是否异常",
                "检查轴承温度",
                "检查密封状态，确认无泄漏",
                "停机检查齿轮磨损和点蚀情况",
                "更换损坏齿轮和轴承",
                "加注新油，试运行并记录"
            };
            default -> new String[]{
                "现场确认故障现象",
                "检查设备运行状态和参数",
                "查阅设备操作手册和相关文档",
                "初步判断故障原因",
                "制定维修方案",
                "执行维修操作",
                "验证维修效果",
                "记录故障处理过程"
            };
        };
        
        for (int i = 0; i < actions.length; i++) {
            Map<String, Object> step = new LinkedHashMap<>();
            step.put("text", actions[i]);
            step.put("done", false);
            step.put("source", "TEMPLATE");
            steps.add(step);
        }
        
        return steps;
    }

    public DiagnosisRequestDTO getById(UUID id, UUID workspaceId) {
        return diagnosisRepository.findByIdAndWorkspaceId(id, workspaceId).map(this::toDTO).orElse(null);
    }

    private DiagnosisRequestDTO toDTO(DiagnosisRequest request) {
        DiagnosisRequestDTO dto = new DiagnosisRequestDTO();
        dto.setId(request.getId());
        dto.setEquipmentId(request.getEquipmentId());
        dto.setTitle(request.getTitle());
        dto.setDescription(request.getDescription());
        if (request.getImageUrls() != null) {
            dto.setImageUrls(Arrays.asList(request.getImageUrls().split(",")));
        }
        dto.setStatus(request.getStatus());
        dto.setDiagnosis(request.getDiagnosis());
        dto.setSolution(request.getSolution());
        return dto;
    }
}
