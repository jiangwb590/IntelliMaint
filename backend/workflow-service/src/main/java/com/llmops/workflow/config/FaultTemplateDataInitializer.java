package com.llmops.workflow.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.entity.WorkflowTemplate;
import com.llmops.workflow.repository.WorkflowTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 故障工作流模板预置数据初始化
 * 服务启动后自动检查并插入预设模板
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FaultTemplateDataInitializer implements ApplicationRunner {

    private final WorkflowTemplateRepository templateRepository;
    private final ObjectMapper objectMapper;

    // 所有工作空间共享的预置模板使用此工作空间 ID（与 knowledge-service 数据一致）
    private static final UUID DEFAULT_WORKSPACE_ID =
            UUID.fromString("4425f619-0708-4616-8a3a-5a60eaf708f3");

    @Override
    public void run(ApplicationArguments args) {
        initTemplates();
    }

    private void initTemplates() {
        List<TemplateSpec> specs = List.of(
                buildCoolingLubricationTemplate(),
                buildElectricalFaultTemplate(),
                buildMechanicalFaultTemplate()
        );

        for (TemplateSpec spec : specs) {
            boolean exists = templateRepository
                    .findByWorkspaceIdAndFaultTypeAndEnabledTrue(DEFAULT_WORKSPACE_ID, spec.faultType)
                    .stream()
                    .anyMatch(t -> t.getName().equals(spec.name));
            if (exists) {
                // 已存在时确保 autoTrigger=true（修正历史数据）
                templateRepository
                        .findByWorkspaceIdAndFaultTypeAndEnabledTrue(DEFAULT_WORKSPACE_ID, spec.faultType)
                        .stream()
                        .filter(t -> t.getName().equals(spec.name) && !Boolean.TRUE.equals(t.getAutoTrigger()))
                        .forEach(t -> {
                            t.setAutoTrigger(true);
                            templateRepository.save(t);
                            log.info("预置故障模板 autoTrigger 已更新为 true: {}", t.getName());
                        });
                log.info("预置故障模板已存在，跳过插入: {}", spec.name);
                continue;
            }
            try {
                WorkflowTemplate tpl = new WorkflowTemplate();
                tpl.setName(spec.name);
                tpl.setDescription(spec.description);
                tpl.setCategory("fault");
                tpl.setFaultType(spec.faultType);
                tpl.setSeverity(spec.severity);
                tpl.setAutoTrigger(true);  // 预置模板默认自动触发
                tpl.setVersion(1);
                tpl.setEnabled(true);
                tpl.setIsPublic(false);
                tpl.setStatus("published");
                tpl.setWorkspaceId(DEFAULT_WORKSPACE_ID);
                tpl.setCreatedByName("系统预置");
                tpl.setDefinition(objectMapper.writeValueAsString(spec.definition));
                tpl.setNodeCount(((List<?>) ((Map<?, ?>) spec.definition).get("nodes")).size());
                templateRepository.save(tpl);
                log.info("预置故障模板创建成功: {}", spec.name);
            } catch (Exception e) {
                log.error("预置故障模板创建失败: {}", spec.name, e);
            }
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 模板1：冷却润滑系统故障处理流程
    // ──────────────────────────────────────────────────────────────────────────
    private TemplateSpec buildCoolingLubricationTemplate() {
        Map<String, Object> definition = Map.of(
            "nodes", List.of(
                node("start", "start", "开始",  "故障诊断流程入口", 100, 300,
                    Map.of("inputFields", List.of(
                        Map.of("name", "equipmentId",   "type", "string", "label", "设备ID",   "required", true),
                        Map.of("name", "faultType",     "type", "string", "label", "故障类型", "required", true),
                        Map.of("name", "alarmMessage",  "type", "string", "label", "告警信息", "required", false)
                    ))
                ),
                node("fault_diagnosis", "fault_diagnosis", "多智能体故障诊断",
                    "调用多智能体协同诊断，输出置信度与SOP建议", 350, 300,
                    Map.of(
                        "description", "并行召唤设备专家、案例分析师、知识检索三路 Agent，经投票+辩论机制输出最终诊断"
                    )
                ),
                node("confidence_decision", "confidence_decision", "置信度决策",
                    "根据置信度自动路由：高置信→自动执行，中置信→人工审批，低置信→复诊", 650, 300,
                    Map.of(
                        "autoThreshold",  0.8,
                        "humanThreshold", 0.5
                    )
                ),
                node("llm", "auto_sop", "自动生成SOP",
                    "置信度高时自动生成并下发标准作业程序", 950, 150,
                    Map.of(
                        "prompt", "根据以下故障诊断结果，生成详细的冷却润滑系统故障处理SOP：\n故障类型：{{faultType}}\n诊断根因：{{diagnosisRootCause}}\n诊断说明：{{diagnosisExplanation}}\n诊断置信度：{{diagnosisConfidence}}\n请输出结构化的SOP步骤，包含操作步骤、注意事项和验收标准。",
                        "model", "qwen-max"
                    )
                ),
                node("human_approval", "human_approval", "人工审批",
                    "中置信度时提交人工专家审核诊断结论", 950, 300,
                    Map.of(
                        "approvalType",  "DIAGNOSIS_CONFIRM",
                        "timeout",       3600,
                        "description",   "请审核多智能体诊断结论，确认后自动执行SOP"
                    )
                ),
                node("llm", "re_diagnosis_prompt", "补充信息请求",
                    "置信度过低时，向运维人员请求补充现场信息后重新诊断", 950, 450,
                    Map.of(
                        "prompt", "当前故障诊断置信度不足（{{diagnosisConfidence}}），请补充以下信息以辅助判断：\n诊断根因：{{diagnosisRootCause}}\n1. 设备最近的维保记录\n2. 告警发生时的环境温度\n3. 当前冷却液液位和压力读数",
                        "model", "qwen-max"
                    )
                ),
                node("end", "end_auto",    "结束（自动）",    "自动执行SOP完成",    1250, 150,  Map.of()),
                node("end", "end_manual",  "结束（人工）",    "人工处理完成",        1250, 300,  Map.of()),
                node("end", "end_rediag",  "结束（复诊）",    "等待补充信息后复诊",  1250, 450,  Map.of())
            ),
            "edges", List.of(
                edge("e1", "start",               "fault_diagnosis",    null,      null),
                edge("e2", "fault_diagnosis",     "confidence_decision",null,      null),
                edge("e3", "confidence_decision", "auto_sop",           "auto",    null),
                edge("e4", "confidence_decision", "human_approval",     "approval",null),
                edge("e5", "confidence_decision", "re_diagnosis_prompt","rediagnose",null),
                edge("e6", "auto_sop",            "end_auto",           null,      null),
                edge("e7", "human_approval",      "end_manual",         null,      null),
                edge("e8", "re_diagnosis_prompt", "end_rediag",         null,      null)
            )
        );
        return new TemplateSpec(
            "冷却润滑系统故障处理流程",
            "适用于冷却润滑系统异常的多智能体诊断与SOP自动下发流程",
            "COOLING_LUBRICATION_SYSTEM", "HIGH", definition
        );
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 模板2：电气系统故障处理流程
    // ──────────────────────────────────────────────────────────────────────────
    private TemplateSpec buildElectricalFaultTemplate() {
        Map<String, Object> definition = Map.of(
            "nodes", List.of(
                node("start", "start", "开始", "电气故障诊断入口", 100, 300,
                    Map.of("inputFields", List.of(
                        Map.of("name", "equipmentId",  "type", "string", "label", "设备ID",   "required", true),
                        Map.of("name", "faultType",    "type", "string", "label", "故障类型", "required", true),
                        Map.of("name", "alarmMessage", "type", "string", "label", "告警信息", "required", false)
                    ))
                ),
                node("fault_diagnosis", "fault_diagnosis", "多智能体故障诊断",
                    "电气系统专项诊断", 350, 300,
                    Map.of("description", "针对电气系统故障进行多维度分析")
                ),
                node("confidence_decision", "confidence_decision", "置信度决策",
                    "路由到自动处理或人工介入", 650, 300,
                    Map.of("autoThreshold", 0.8, "humanThreshold", 0.5)
                ),
                node("llm", "safety_check", "安全隔离确认",
                    "自动下发安全隔离SOP前，先确认安全措施", 950, 150,
                    Map.of(
                        "prompt", "电气故障处理前必须确认安全隔离措施。\n故障类型：{{faultType}}\n诊断根因：{{diagnosisRootCause}}\n诊断说明：{{diagnosisExplanation}}\n诊断置信度：{{diagnosisConfidence}}\n\n请根据以上诊断结果，生成针对本次故障的安全隔离与处理SOP，包含必要的安全警告步骤、断电操作顺序和验收标准。",
                        "model", "qwen-max"
                    )
                ),
                node("human_approval", "human_approval", "电气专家审批",
                    "电气故障需电气专家确认处理方案", 950, 300,
                    Map.of(
                        "approvalType", "ELECTRICAL_EXPERT_CONFIRM",
                        "timeout", 1800,
                        "description", "电气故障风险较高，需专业电气工程师审核"
                    )
                ),
                node("llm", "info_request", "请求补充检测数据", "请求仪表读数等补充数据", 950, 450,
                    Map.of(
                        "prompt", "电气故障置信度不足（{{diagnosisConfidence}}），请补充：\n诊断根因：{{diagnosisRootCause}}\n1. 各相电压/电流读数\n2. 绝缘阻值测量结果\n3. 保护装置动作记录",
                        "model", "qwen-max"
                    )
                ),
                node("end", "end_auto",   "结束（自动）", "安全处置完成", 1250, 150, Map.of()),
                node("end", "end_expert", "结束（专家）", "专家介入处理", 1250, 300, Map.of()),
                node("end", "end_check",  "结束（待检）", "等待补充检测", 1250, 450, Map.of())
            ),
            "edges", List.of(
                edge("e1", "start",               "fault_diagnosis", null,         null),
                edge("e2", "fault_diagnosis",     "confidence_decision", null,     null),
                edge("e3", "confidence_decision", "safety_check",    "auto",       null),
                edge("e4", "confidence_decision", "human_approval",  "approval",   null),
                edge("e5", "confidence_decision", "info_request",    "rediagnose", null),
                edge("e6", "safety_check",        "end_auto",        null,         null),
                edge("e7", "human_approval",      "end_expert",      null,         null),
                edge("e8", "info_request",        "end_check",       null,         null)
            )
        );
        return new TemplateSpec(
            "电气系统故障处理流程",
            "适用于电气系统异常的多智能体诊断流程，含安全隔离与专家审批环节",
            "ELECTRICAL_FAULT", "HIGH", definition
        );
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 模板3：机械故障通用处理流程
    // ──────────────────────────────────────────────────────────────────────────
    private TemplateSpec buildMechanicalFaultTemplate() {
        Map<String, Object> definition = Map.of(
            "nodes", List.of(
                node("start", "start", "开始", "机械故障诊断入口", 100, 300,
                    Map.of("inputFields", List.of(
                        Map.of("name", "equipmentId",  "type", "string", "label", "设备ID",   "required", true),
                        Map.of("name", "faultType",    "type", "string", "label", "故障类型", "required", true),
                        Map.of("name", "alarmMessage", "type", "string", "label", "告警信息", "required", false)
                    ))
                ),
                node("fault_diagnosis", "fault_diagnosis", "多智能体故障诊断",
                    "机械系统专项诊断分析", 350, 300,
                    Map.of("description", "综合振动、温度、磨损数据进行机械故障分析")
                ),
                node("confidence_decision", "confidence_decision", "置信度决策",
                    "决策路由", 650, 300,
                    Map.of("autoThreshold", 0.75, "humanThreshold", 0.45)
                ),
                node("llm", "auto_sop", "自动生成维修SOP",
                    "高置信度时自动生成维修作业指导书", 950, 150,
                    Map.of(
                        "prompt", "根据机械故障诊断结果生成标准维修SOP：\n故障类型：{{faultType}}\n诊断根因：{{diagnosisRootCause}}\n诊断说明：{{diagnosisExplanation}}\n诊断置信度：{{diagnosisConfidence}}\n请包含所需工具、预计工时、操作步骤和验收标准。",
                        "model", "qwen-max"
                    )
                ),
                node("human_approval", "human_approval", "维修方案审批",
                    "需要维修主管审核处理方案", 950, 300,
                    Map.of(
                        "approvalType", "MAINTENANCE_PLAN_CONFIRM",
                        "timeout", 7200,
                        "description", "请确认维修方案的合理性及备件准备情况"
                    )
                ),
                node("llm", "inspection_guide", "引导现场检查",
                    "置信度不足时引导现场人员执行针对性检查", 950, 450,
                    Map.of(
                        "prompt", "当前诊断置信度{{diagnosisConfidence}}不足，请指导现场人员补充以下检查：\n诊断根因：{{diagnosisRootCause}}\n1. 目视检查异常部位\n2. 测量关键部位温度与振动\n3. 检查润滑状态与磨损情况",
                        "model", "qwen-max"
                    )
                ),
                node("end", "end_auto",    "结束（自动）", "自动生成SOP下发", 1250, 150, Map.of()),
                node("end", "end_approve", "结束（审批）", "等待人工审批",    1250, 300, Map.of()),
                node("end", "end_inspect", "结束（检查）", "等待现场补充检查",1250, 450, Map.of())
            ),
            "edges", List.of(
                edge("e1", "start",               "fault_diagnosis",    null,         null),
                edge("e2", "fault_diagnosis",     "confidence_decision",null,         null),
                edge("e3", "confidence_decision", "auto_sop",           "auto",       null),
                edge("e4", "confidence_decision", "human_approval",     "approval",   null),
                edge("e5", "confidence_decision", "inspection_guide",   "rediagnose", null),
                edge("e6", "auto_sop",            "end_auto",           null,         null),
                edge("e7", "human_approval",      "end_approve",        null,         null),
                edge("e8", "inspection_guide",    "end_inspect",        null,         null)
            )
        );
        return new TemplateSpec(
            "机械故障通用处理流程",
            "适用于各类机械设备故障的多智能体诊断流程，支持自动维修SOP生成",
            "MECHANICAL_FAULT", "MEDIUM", definition
        );
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 工具方法
    // ──────────────────────────────────────────────────────────────────────────

    private Map<String, Object> node(String type, String id, String name,
                                     String description, double x, double y,
                                     Map<String, Object> config) {
        return Map.of(
            "id",          id,
            "type",        type,
            "name",        name,
            "description", description,
            "position",    Map.of("x", x, "y", y),
            "config",      config
        );
    }

    private Map<String, Object> edge(String id, String source, String target,
                                     String sourceHandle, String targetHandle) {
        var map = new java.util.LinkedHashMap<String, Object>();
        map.put("id",     id);
        map.put("source", source);
        map.put("target", target);
        map.put("type",   "default");
        if (sourceHandle != null) map.put("sourceHandle", sourceHandle);
        if (targetHandle != null) map.put("targetHandle", targetHandle);
        return map;
    }

    private record TemplateSpec(
        String name,
        String description,
        String faultType,
        String severity,
        Map<String, Object> definition
    ) {}
}
