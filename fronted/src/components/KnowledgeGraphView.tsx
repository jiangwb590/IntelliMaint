import React, { useState, useEffect, useMemo } from 'react';
import { Button, Spin, message, Modal, Form, Input, Select, Space, Tag } from 'antd';
import { PlusOutlined, DeleteOutlined, ReloadOutlined } from '@ant-design/icons';
import ReactECharts from 'echarts-for-react';
import {
  knowledgeGraphApi, GraphData, GraphNode, GraphEdge,
  CreateNodeRequest, CreateEdgeRequest,
} from '../services/knowledgeGraphApi';
import styles from './KnowledgeGraphView.module.css';

const ENTITY_TYPES = [
  { value: 'EQUIPMENT', label: '设备', color: '#6366f1' },
  { value: 'FAULT', label: '故障', color: '#ef4444' },
  { value: 'SYMPTOM', label: '症状', color: '#f59e0b' },
  { value: 'CAUSE', label: '原因', color: '#8b5cf6' },
  { value: 'SOLUTION', label: '解决方案', color: '#10b981' },
  { value: 'PART', label: '备件', color: '#3b82f6' },
  { value: 'PERSON', label: '人员', color: '#06b6d4' },
  { value: 'KNOWLEDGE', label: '知识', color: '#64748b' },
];

const RELATION_TYPES = [
  { value: 'CAUSES', label: '导致' },
  { value: 'SOLVES', label: '解决' },
  { value: 'RELATED_TO', label: '关联' },
  { value: 'HAS_PART', label: '包含' },
  { value: 'REQUIRES', label: '需要' },
  { value: 'DETECTED_BY', label: '检测到' },
  { value: 'LOCATED_IN', label: '位于' },
  { value: 'SIMILAR_TO', label: '相似' },
];

const TYPE_COLOR_MAP: Record<string, string> = {};
ENTITY_TYPES.forEach(t => { TYPE_COLOR_MAP[t.value] = t.color; });

const KnowledgeGraphView: React.FC = () => {
  const [graphData, setGraphData] = useState<GraphData | null>(null);
  const [loading, setLoading] = useState(false);
  const [addNodeOpen, setAddNodeOpen] = useState(false);
  const [addEdgeOpen, setAddEdgeOpen] = useState(false);
  const [nodeForm] = Form.useForm();
  const [edgeForm] = Form.useForm();

  const fetchGraph = async () => {
    setLoading(true);
    try {
      const res = await knowledgeGraphApi.getGraph();
      setGraphData(res as unknown as GraphData);
    } catch (err) {
      console.error('获取知识图谱失败:', err);
      message.error('知识图谱加载失败');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { fetchGraph(); }, []);

  const handleAddNode = async () => {
    try {
      const values = await nodeForm.validateFields();
      const req: CreateNodeRequest = {
        name: values.name,
        entityType: values.entityType,
        description: values.description,
      };
      await knowledgeGraphApi.createNode(req);
      message.success('节点已创建');
      setAddNodeOpen(false);
      nodeForm.resetFields();
      fetchGraph();
    } catch (err) {
      message.error('创建失败');
    }
  };

  const handleAddEdge = async () => {
    try {
      const values = await edgeForm.validateFields();
      const req: CreateEdgeRequest = {
        sourceId: values.sourceId,
        targetId: values.targetId,
        relationType: values.relationType,
        label: values.label,
      };
      await knowledgeGraphApi.createEdge(req);
      message.success('关系已创建');
      setAddEdgeOpen(false);
      edgeForm.resetFields();
      fetchGraph();
    } catch (err) {
      message.error('创建失败');
    }
  };

  const handleDeleteNode = async (nodeId: string) => {
    Modal.confirm({
      title: '确认删除节点',
      content: '删除节点将同时删除其所有关联关系',
      okText: '删除',
      okType: 'danger',
      cancelText: '取消',
      onOk: async () => {
        try {
          await knowledgeGraphApi.deleteNode(nodeId);
          message.success('已删除');
          fetchGraph();
        } catch (err) {
          message.error('删除失败');
        }
      },
    });
  };

  // ECharts graph 配置
  const option = useMemo(() => {
    if (!graphData || graphData.nodes.length === 0) return {};

    // 构建节点
    const echartsNodes = graphData.nodes.map((node) => ({
      id: node.id,
      name: node.name,
      symbolSize: node.symbolSize || 30,
      category: node.category || 0,
      itemStyle: {
        color: TYPE_COLOR_MAP[node.entityType] || '#64748b',
        borderColor: '#fff',
        borderWidth: 2,
      },
      label: {
        show: true,
        fontSize: 11,
        color: '#333',
      },
      value: node.entityType,
      _rawData: node,
    }));

    // 构建 sourceId/targetId -> id 的映射（ECharts 用 id 做关联）
    const echartsLinks = graphData.edges.map((edge) => ({
      source: edge.sourceId,
      target: edge.targetId,
      value: edge.weight || 1,
      lineStyle: {
        width: Math.max(1, (edge.weight || 1) * 2.5),
        curveness: 0.2,
        opacity: 0.6,
      },
      label: {
        show: !!edge.label,
        formatter: edge.label || '',
        fontSize: 9,
        color: '#64748b',
      },
      _rawData: edge,
    }));

    const categories = (graphData.categories || []).map((c, i) => ({
      name: c.name,
      itemStyle: { color: c.color },
    }));

    return {
      tooltip: {
        trigger: 'item',
        formatter: (params: any) => {
          if (params.dataType === 'node') {
            const raw = params.data?._rawData as GraphNode;
            if (!raw) return params.name;
            return `<b>${raw.name}</b><br/>类型: ${raw.entityType}<br/>${raw.description || ''}`;
          }
          if (params.dataType === 'edge') {
            const raw = params.data?._rawData as GraphEdge;
            if (!raw) return '';
            return `${raw.relationType}${raw.label ? ': ' + raw.label : ''}`;
          }
          return '';
        },
      },
      legend: {
        data: categories.map(c => c.name),
        bottom: 0,
        textStyle: { fontSize: 11 },
      },
      series: [{
        type: 'graph',
        layout: 'force',
        data: echartsNodes,
        links: echartsLinks,
        categories,
        roam: true,
        draggable: true,
        force: {
          repulsion: 200,
          edgeLength: [80, 200],
          gravity: 0.08,
        },
        label: {
          position: 'bottom',
          fontSize: 11,
        },
        lineStyle: {
          opacity: 0.6,
          curveness: 0.2,
        },
        emphasis: {
          focus: 'adjacency',
          lineStyle: { width: 4 },
        },
        animationDuration: 800,
      }],
    };
  }, [graphData]);

  // 节点下拉选项
  const nodeOptions = useMemo(() =>
    (graphData?.nodes || []).map(n => ({
      label: `${n.name} (${n.entityType})`,
      value: n.id,
    })),
  [graphData]
  );

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <span className={styles.title}>知识图谱</span>
        <Space>
          <Button size="small" icon={<ReloadOutlined />} onClick={fetchGraph}>刷新</Button>
          <Button size="small" icon={<PlusOutlined />} onClick={() => setAddNodeOpen(true)}>添加节点</Button>
          <Button size="small" icon={<PlusOutlined />} onClick={() => setAddEdgeOpen(true)}>添加关系</Button>
        </Space>
      </div>

      {/* 图例 */}
      <div className={styles.legend}>
        {ENTITY_TYPES.map(t => (
          <span key={t.value} className={styles.legendItem}>
            <span className={styles.legendDot} style={{ background: t.color }} />
            {t.label}
          </span>
        ))}
      </div>

      {/* 图谱 */}
      {loading ? (
        <div style={{ display: 'flex', justifyContent: 'center', padding: 80 }}>
          <Spin size="large" tip="加载知识图谱..." />
        </div>
      ) : !graphData || graphData.nodes.length === 0 ? (
        <div className={styles.emptyHint}>暂无知识图谱数据</div>
      ) : (
        <div className={styles.chartArea}>
          <ReactECharts option={option} style={{ height: 520 }} />
        </div>
      )}

      {/* 添加节点弹窗 */}
      <Modal
        title="添加图谱节点"
        open={addNodeOpen}
        onOk={handleAddNode}
        onCancel={() => { setAddNodeOpen(false); nodeForm.resetFields(); }}
        okText="创建"
        cancelText="取消"
      >
        <Form form={nodeForm} layout="vertical">
          <Form.Item name="name" label="名称" rules={[{ required: true, message: '请输入' }]}>
            <Input placeholder="实体名称" />
          </Form.Item>
          <Form.Item name="entityType" label="类型" rules={[{ required: true, message: '请选择' }]}>
            <Select options={ENTITY_TYPES.map(t => ({ label: t.label, value: t.value }))} />
          </Form.Item>
          <Form.Item name="description" label="描述">
            <Input.TextArea rows={2} />
          </Form.Item>
        </Form>
      </Modal>

      {/* 添加关系弹窗 */}
      <Modal
        title="添加图谱关系"
        open={addEdgeOpen}
        onOk={handleAddEdge}
        onCancel={() => { setAddEdgeOpen(false); edgeForm.resetFields(); }}
        okText="创建"
        cancelText="取消"
      >
        <Form form={edgeForm} layout="vertical">
          <Form.Item name="sourceId" label="源节点" rules={[{ required: true, message: '请选择' }]}>
            <Select showSearch optionFilterProp="label" options={nodeOptions} placeholder="选择源节点" />
          </Form.Item>
          <Form.Item name="targetId" label="目标节点" rules={[{ required: true, message: '请选择' }]}>
            <Select showSearch optionFilterProp="label" options={nodeOptions} placeholder="选择目标节点" />
          </Form.Item>
          <Form.Item name="relationType" label="关系类型" rules={[{ required: true, message: '请选择' }]}>
            <Select options={RELATION_TYPES.map(r => ({ label: r.label, value: r.value }))} />
          </Form.Item>
          <Form.Item name="label" label="关系标签">
            <Input placeholder="显示标签（可选）" />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};

export default KnowledgeGraphView;
