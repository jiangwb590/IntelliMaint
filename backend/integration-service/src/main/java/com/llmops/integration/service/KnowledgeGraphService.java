package com.llmops.integration.service;

import com.llmops.integration.dto.KnowledgeGraphDTO;
import com.llmops.integration.entity.KnowledgeGraphEdgeEntity;
import com.llmops.integration.entity.KnowledgeGraphNodeEntity;
import com.llmops.integration.repository.KnowledgeGraphEdgeRepository;
import com.llmops.integration.repository.KnowledgeGraphNodeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeGraphService {

    private final KnowledgeGraphNodeRepository nodeRepository;
    private final KnowledgeGraphEdgeRepository edgeRepository;

    /** 实体类型 -> 分类颜色和索引 */
    private static final Map<String, CategoryInfo> TYPE_CATEGORY_MAP = new LinkedHashMap<>();
    static {
        TYPE_CATEGORY_MAP.put("EQUIPMENT", new CategoryInfo("设备", "#6366f1"));
        TYPE_CATEGORY_MAP.put("FAULT", new CategoryInfo("故障", "#ef4444"));
        TYPE_CATEGORY_MAP.put("SYMPTOM", new CategoryInfo("症状", "#f59e0b"));
        TYPE_CATEGORY_MAP.put("CAUSE", new CategoryInfo("原因", "#8b5cf6"));
        TYPE_CATEGORY_MAP.put("SOLUTION", new CategoryInfo("解决方案", "#10b981"));
        TYPE_CATEGORY_MAP.put("PART", new CategoryInfo("备件", "#3b82f6"));
        TYPE_CATEGORY_MAP.put("PERSON", new CategoryInfo("人员", "#06b6d4"));
        TYPE_CATEGORY_MAP.put("KNOWLEDGE", new CategoryInfo("知识", "#64748b"));
    }

    /**
     * 获取知识图谱数据
     */
    public KnowledgeGraphDTO.GraphData getGraph(UUID workspaceId) {
        List<KnowledgeGraphNodeEntity> nodes = nodeRepository.findByWorkspaceId(workspaceId);
        List<KnowledgeGraphEdgeEntity> edges = edgeRepository.findByWorkspaceId(workspaceId);

        // 如果没有数据，返回空图谱（不再返回演示数据）
        if (nodes.isEmpty()) {
            List<KnowledgeGraphDTO.CategoryInfo> categories = TYPE_CATEGORY_MAP.entrySet().stream()
                    .map(e -> KnowledgeGraphDTO.CategoryInfo.builder()
                            .name(e.getValue().name)
                            .color(e.getValue().color)
                            .build())
                    .collect(Collectors.toList());
            return KnowledgeGraphDTO.GraphData.builder()
                    .nodes(Collections.emptyList())
                    .edges(Collections.emptyList())
                    .categories(categories)
                    .build();
        }

        List<KnowledgeGraphDTO.CategoryInfo> categories = TYPE_CATEGORY_MAP.entrySet().stream()
                .map(e -> KnowledgeGraphDTO.CategoryInfo.builder()
                        .name(e.getValue().name)
                        .color(e.getValue().color)
                        .build())
                .collect(Collectors.toList());

        List<KnowledgeGraphDTO.GraphNode> graphNodes = nodes.stream()
                .map(n -> KnowledgeGraphDTO.GraphNode.builder()
                        .id(n.getId())
                        .name(n.getName())
                        .entityType(n.getEntityType())
                        .description(n.getDescription())
                        .referenceId(n.getReferenceId())
                        .symbolSize(getSymbolSize(n.getEntityType()))
                        .category(getCategoryIndex(n.getEntityType()))
                        .build())
                .collect(Collectors.toList());

        List<KnowledgeGraphDTO.GraphEdge> graphEdges = edges.stream()
                .map(e -> KnowledgeGraphDTO.GraphEdge.builder()
                        .id(e.getId())
                        .sourceId(e.getSourceId())
                        .targetId(e.getTargetId())
                        .relationType(e.getRelationType())
                        .label(e.getLabel())
                        .weight(e.getWeight())
                        .build())
                .collect(Collectors.toList());

        return KnowledgeGraphDTO.GraphData.builder()
                .nodes(graphNodes)
                .edges(graphEdges)
                .categories(categories)
                .build();
    }

    /**
     * 创建节点
     */
    @Transactional
    public KnowledgeGraphDTO.GraphNode createNode(UUID workspaceId, KnowledgeGraphDTO.CreateNodeRequest request) {
        KnowledgeGraphNodeEntity entity = KnowledgeGraphNodeEntity.builder()
                .workspaceId(workspaceId)
                .name(request.getName())
                .entityType(request.getEntityType())
                .description(request.getDescription())
                .referenceId(request.getReferenceId())
                .properties(request.getProperties())
                .build();
        entity = nodeRepository.save(entity);
        return KnowledgeGraphDTO.GraphNode.builder()
                .id(entity.getId())
                .name(entity.getName())
                .entityType(entity.getEntityType())
                .description(entity.getDescription())
                .referenceId(entity.getReferenceId())
                .symbolSize(getSymbolSize(entity.getEntityType()))
                .category(getCategoryIndex(entity.getEntityType()))
                .build();
    }

    /**
     * 创建关系
     */
    @Transactional
    public KnowledgeGraphDTO.GraphEdge createEdge(UUID workspaceId, KnowledgeGraphDTO.CreateEdgeRequest request) {
        KnowledgeGraphEdgeEntity entity = KnowledgeGraphEdgeEntity.builder()
                .workspaceId(workspaceId)
                .sourceId(request.getSourceId())
                .targetId(request.getTargetId())
                .relationType(request.getRelationType())
                .label(request.getLabel())
                .weight(request.getWeight() != null ? request.getWeight() : 1.0)
                .build();
        entity = edgeRepository.save(entity);
        return KnowledgeGraphDTO.GraphEdge.builder()
                .id(entity.getId())
                .sourceId(entity.getSourceId())
                .targetId(entity.getTargetId())
                .relationType(entity.getRelationType())
                .label(entity.getLabel())
                .weight(entity.getWeight())
                .build();
    }

    /**
     * 删除节点及其关联关系
     */
    @Transactional
    public void deleteNode(UUID nodeId) {
        edgeRepository.findBySourceId(nodeId).forEach(e -> edgeRepository.deleteById(e.getId()));
        edgeRepository.findByTargetId(nodeId).forEach(e -> edgeRepository.deleteById(e.getId()));
        nodeRepository.deleteById(nodeId);
    }

    // ==================== 私有方法 ====================

    private int getSymbolSize(String entityType) {
        return switch (entityType) {
            case "EQUIPMENT" -> 50;
            case "FAULT", "SOLUTION" -> 35;
            case "SYMPTOM", "CAUSE" -> 28;
            default -> 24;
        };
    }

    private int getCategoryIndex(String entityType) {
        int i = 0;
        for (String key : TYPE_CATEGORY_MAP.keySet()) {
            if (key.equals(entityType)) return i;
            i++;
        }
        return TYPE_CATEGORY_MAP.size() - 1;
    }

    /**
     * 生成演示图谱数据
     */
    private KnowledgeGraphDTO.GraphData generateDemoGraph(UUID workspaceId) {
        List<KnowledgeGraphDTO.CategoryInfo> categories = TYPE_CATEGORY_MAP.entrySet().stream()
                .map(e -> KnowledgeGraphDTO.CategoryInfo.builder()
                        .name(e.getValue().name)
                        .color(e.getValue().color)
                        .build())
                .collect(Collectors.toList());

        // 演示节点
        String[][] demoNodes = {
                {"数控机床A", "EQUIPMENT", "CNC-001 主轴加工中心"},
                {"液压泵B", "EQUIPMENT", "HYD-002 液压动力单元"},
                {"主轴过热", "FAULT", "主轴温度超限报警"},
                {"液压油泄漏", "FAULT", "液压管路接头泄漏"},
                {"振动异常", "SYMPTOM", "轴向振动值超标"},
                {"温度升高", "SYMPTOM", "主轴轴承温度持续上升"},
                {"油压波动", "SYMPTOM", "液压系统压力不稳定"},
                {"轴承磨损", "CAUSE", "主轴轴承内圈磨损"},
                {"密封老化", "CAUSE", "液压管路O型圈老化"},
                {"润滑不足", "CAUSE", "主轴润滑系统供油不足"},
                {"更换轴承", "SOLUTION", "更换主轴轴承并重新校准"},
                {"更换密封件", "SOLUTION", "更换液压管路密封件"},
                {"SKF 7210", "PART", "主轴轴承型号"},
        };

        List<KnowledgeGraphDTO.GraphNode> nodes = new ArrayList<>();
        Map<String, UUID> nameToId = new HashMap<>();
        for (int i = 0; i < demoNodes.length; i++) {
            UUID nodeId = UUID.randomUUID();
            nameToId.put(demoNodes[i][0], nodeId);
            nodes.add(KnowledgeGraphDTO.GraphNode.builder()
                    .id(nodeId)
                    .name(demoNodes[i][0])
                    .entityType(demoNodes[i][1])
                    .description(demoNodes[i][2])
                    .symbolSize(getSymbolSize(demoNodes[i][1]))
                    .category(getCategoryIndex(demoNodes[i][1]))
                    .build());
        }

        // 演示关系
        String[][] demoEdges = {
                {"数控机床A", "主轴过热", "HAS_FAULT", "发生故障", "1.0"},
                {"液压泵B", "液压油泄漏", "HAS_FAULT", "发生故障", "1.0"},
                {"主轴过热", "振动异常", "DETECTED_BY", "检测到", "0.9"},
                {"主轴过热", "温度升高", "DETECTED_BY", "检测到", "0.95"},
                {"液压油泄漏", "油压波动", "DETECTED_BY", "检测到", "0.85"},
                {"主轴过热", "轴承磨损", "CAUSES", "原因", "0.88"},
                {"主轴过热", "润滑不足", "CAUSES", "原因", "0.72"},
                {"液压油泄漏", "密封老化", "CAUSES", "原因", "0.92"},
                {"轴承磨损", "更换轴承", "SOLVES", "解决方案", "0.95"},
                {"密封老化", "更换密封件", "SOLVES", "解决方案", "0.9"},
                {"润滑不足", "更换轴承", "SOLVES", "解决方案", "0.6"},
                {"更换轴承", "SKF 7210", "REQUIRES", "需要备件", "1.0"},
                {"数控机床A", "液压泵B", "RELATED_TO", "关联设备", "0.5"},
        };

        List<KnowledgeGraphDTO.GraphEdge> edges = new ArrayList<>();
        for (String[] edge : demoEdges) {
            edges.add(KnowledgeGraphDTO.GraphEdge.builder()
                    .id(UUID.randomUUID())
                    .sourceId(nameToId.get(edge[0]))
                    .targetId(nameToId.get(edge[1]))
                    .relationType(edge[2])
                    .label(edge[3])
                    .weight(Double.parseDouble(edge[4]))
                    .build());
        }

        return KnowledgeGraphDTO.GraphData.builder()
                .nodes(nodes)
                .edges(edges)
                .categories(categories)
                .build();
    }

    private record CategoryInfo(String name, String color) {}
}
