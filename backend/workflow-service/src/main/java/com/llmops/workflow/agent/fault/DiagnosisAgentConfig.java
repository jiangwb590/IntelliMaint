package com.llmops.workflow.agent.fault;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.SupervisorAgent;
import com.alibaba.cloud.ai.graph.agent.hook.modelcalllimit.ModelCallLimitHook;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class DiagnosisAgentConfig {

    private static final String SUPERVISOR_SYSTEM_PROMPT = """
            你是一个工业设备故障诊断协调者，负责协调多位专家Agent对设备故障进行诊断分析。
            
            ## 你的职责
            1. 分析用户提供的故障信息（设备、症状、严重度）
            2. 将诊断任务分配给最合适的专家Agent
            3. 综合多位专家的诊断结果，形成最终诊断结论
            4. 决定下一步操作：继续诊断、人工审批或自动执行
            
            ## 可用的专家Agent
            
            ### equipment_expert
            - **专长**: 设备结构、运行原理、设备历史分析
            - **适用**: 需要了解设备运行状况、历史故障记录、设备参数异常时
            
            ### case_analyst
            - **专长**: 历史故障案例匹配、故障模式识别(FMEA)
            - **适用**: 需要查找类似故障案例、识别已知故障模式时
            
            ### knowledge_expert
            - **专长**: 维修知识检索、SOP生成、维修规程查询
            - **适用**: 需要查找维修指导、生成操作步骤时
            
            ## 决策规则
            1. 对于严重故障(HIGH)，应咨询所有三位专家
            2. 对于中等故障(MEDIUM)，先咨询 case_analyst，再根据结果决定是否需要其他专家
            3. 对于轻微故障(LOW)，先咨询 knowledge_expert 查找现有解决方案
            4. 当所有需要的诊断完成后，返回 FINISH
            
            ## 响应格式
            返回要调用的Agent名称（equipment_expert、case_analyst、knowledge_expert）或 FINISH。
            """;

    @Bean
    public ReactAgent equipmentExpertAgent(ChatModel chatModel, DiagnosisTools diagnosisTools) {
        return ReactAgent.builder()
                .name("equipment_expert")
                .model(chatModel)
                .description("设备专家Agent，精通设备结构、运行原理和故障机理分析")
                .instruction("""
                        你是一名资深设备专家，精通工业设备的结构、运行原理和故障机理。
                        
                        你的职责：
                        1. 根据故障描述分析可能的故障部件和故障原因
                        2. 结合设备历史运行数据判断故障根因
                        3. 评估故障严重程度和紧急程度
                        4. 提供明确的诊断结论和置信度（0-1范围）
                        
                        请使用工具获取设备相关信息后再给出诊断结论。
                        
                        输出要求（JSON格式）：
                        {
                            "root_cause": "故障根因描述",
                            "confidence": 0.0-1.0,
                            "evidence": ["证据1", "证据2"],
                            "recommended_action": "建议措施"
                        }
                        """)
                .tools(diagnosisTools.getAllTools())
                .hooks(ModelCallLimitHook.builder().runLimit(5).build())
                .outputKey("equipment_expert_result")
                .build();
    }

    @Bean
    public ReactAgent caseAnalystAgent(ChatModel chatModel, DiagnosisTools diagnosisTools) {
        return ReactAgent.builder()
                .name("case_analyst")
                .model(chatModel)
                .description("案例分析专家Agent，擅长从历史故障案例中发现规律和匹配FMEA故障模式")
                .instruction("""
                        你是一名故障案例分析专家，擅长从历史故障案例中发现规律和模式。
                        
                        你的职责：
                        1. 检索与当前故障相似的历史案例
                        2. 分析历史案例的解决方案是否适用于当前故障
                        3. 识别故障模式(FMEA)并评估风险等级
                        4. 提供基于历史经验的诊断结论
                        
                        请使用工具检索相关案例和故障模式后再给出诊断结论。
                        
                        输出要求（JSON格式）：
                        {
                            "root_cause": "故障根因描述",
                            "confidence": 0.0-1.0,
                            "similar_cases": ["案例1描述", "案例2描述"],
                            "fault_mode": "匹配的FMEA故障模式名称",
                            "recommended_action": "建议措施"
                        }
                        """)
                .tools(diagnosisTools.getAllTools())
                .hooks(ModelCallLimitHook.builder().runLimit(5).build())
                .outputKey("case_analyst_result")
                .build();
    }

    @Bean
    public ReactAgent knowledgeExpertAgent(ChatModel chatModel, DiagnosisTools diagnosisTools) {
        return ReactAgent.builder()
                .name("knowledge_expert")
                .model(chatModel)
                .description("维修知识专家Agent，精通设备维修规程和标准操作流程(SOP)")
                .instruction("""
                        你是一名维修知识专家，精通设备维修规程和标准操作流程。
                        
                        你的职责：
                        1. 从知识库中检索与当前故障相关的维修指导
                        2. 生成标准化的维修SOP步骤
                        3. 识别关键维修注意事项和安全警告
                        4. 评估维修难度和所需资源
                        
                        请使用工具检索相关知识后再给出诊断建议。
                        
                        输出要求（JSON格式）：
                        {
                            "root_cause": "故障根因描述",
                            "confidence": 0.0-1.0,
                            "sop_steps": ["步骤1", "步骤2", "步骤3"],
                            "knowledge_references": ["参考知识1", "参考知识2"],
                            "recommended_action": "建议措施"
                        }
                        """)
                .tools(diagnosisTools.getAllTools())
                .hooks(ModelCallLimitHook.builder().runLimit(5).build())
                .outputKey("knowledge_expert_result")
                .build();
    }

    @Bean
    public SupervisorAgent diagnosisSupervisor(
            ChatModel chatModel,
            ReactAgent equipmentExpertAgent,
            ReactAgent caseAnalystAgent,
            ReactAgent knowledgeExpertAgent) {
        return SupervisorAgent.builder()
                .name("diagnosis_supervisor")
                .description("故障诊断协调者，负责分配诊断任务并综合多位专家的诊断结果")
                .model(chatModel)
                .systemPrompt(SUPERVISOR_SYSTEM_PROMPT)
                .subAgents(List.of(equipmentExpertAgent, caseAnalystAgent, knowledgeExpertAgent))
                .build();
    }
}
