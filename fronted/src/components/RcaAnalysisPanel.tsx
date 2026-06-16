import React, { useState, useEffect, useCallback } from 'react';
import {
  Card, Button, List, Tag, Modal, Form, Input, Select, Space, message,
  Spin, Divider,
} from 'antd';
import {
  PlusOutlined, AuditOutlined, CheckCircleOutlined,
  BranchesOutlined, ArrowRightOutlined, DeleteOutlined,
} from '@ant-design/icons';
import FtaTreeChart from './FtaTreeChart';
import FiveWhyChain from './FiveWhyChain';
import {
  rcaApi, RcaSummary, RcaDetail, CreateRcaRequest,
  FtaNodeData, FiveWhyNodeData,
} from '../services/rcaApi';
import styles from './RcaAnalysisPanel.module.css';

const { TextArea } = Input;
const { Option } = Select;

interface Props {
  faultCaseId?: string;
  equipmentId?: string;
}

const STATUS_MAP: Record<string, { color: string; label: string }> = {
  DRAFT: { color: 'default', label: '草稿' },
  IN_PROGRESS: { color: 'processing', label: '分析中' },
  COMPLETED: { color: 'success', label: '已完成' },
  VERIFIED: { color: 'green', label: '已审核' },
};

const METHOD_MAP: Record<string, { icon: React.ReactNode; label: string }> = {
  FTA: { icon: <BranchesOutlined />, label: 'FTA故障树' },
  FIVE_WHY: { icon: <ArrowRightOutlined />, label: '5-Why分析' },
};

/** 判断RCA是否可编辑（草稿或分析中） */
const isEditable = (status: string) => status === 'DRAFT' || status === 'IN_PROGRESS';

const RcaAnalysisPanel: React.FC<Props> = ({ faultCaseId, equipmentId }) => {
  const [rcaList, setRcaList] = useState<RcaSummary[]>([]);
  const [selectedRca, setSelectedRca] = useState<RcaDetail | null>(null);
  const [loading, setLoading] = useState(false);
  const [createModalOpen, setCreateModalOpen] = useState(false);
  const [completeModalOpen, setCompleteModalOpen] = useState(false);
  const [saving, setSaving] = useState(false);
  const [form] = Form.useForm();
  const [completeForm] = Form.useForm();

  const fetchList = useCallback(async () => {
    setLoading(true);
    try {
      let res;
      if (faultCaseId) {
        res = await rcaApi.getByFaultCase(faultCaseId);
      } else {
        res = await rcaApi.getList();
      }
      setRcaList((res as unknown as RcaSummary[]) || []);
    } catch (err) {
      console.error('获取RCA列表失败:', err);
    } finally {
      setLoading(false);
    }
  }, [faultCaseId]);

  useEffect(() => {
    fetchList();
  }, [fetchList]);

  const refreshDetail = async () => {
    if (!selectedRca) return;
    try {
      const res = await rcaApi.getDetail(selectedRca.id);
      setSelectedRca(res as unknown as RcaDetail);
    } catch (err) {
      console.error('刷新RCA详情失败:', err);
    }
  };

  const handleCreate = async () => {
    try {
      const values = await form.validateFields();
      const req: CreateRcaRequest = {
        faultCaseId,
        equipmentId,
        title: values.title,
        analysisMethod: values.analysisMethod,
        topEvent: values.topEvent,
      };
      const res = await rcaApi.create(req);
      const detail = res as unknown as RcaDetail;
      message.success('RCA分析已创建');
      setCreateModalOpen(false);
      form.resetFields();
      fetchList();
      setSelectedRca(detail);
    } catch (err) {
      console.error('创建RCA失败:', err);
      message.error('创建失败');
    }
  };

  const handleSelectRca = async (rcaId: string) => {
    try {
      const res = await rcaApi.getDetail(rcaId);
      setSelectedRca(res as unknown as RcaDetail);
    } catch (err) {
      console.error('获取RCA详情失败:', err);
    }
  };

  const handleComplete = async () => {
    if (!selectedRca) return;
    try {
      const values = await completeForm.validateFields();
      const res = await rcaApi.complete(selectedRca.id, {
        rootCause: values.rootCause,
        correctiveAction: values.correctiveAction,
        preventiveAction: values.preventiveAction,
      });
      setSelectedRca(res as unknown as RcaDetail);
      setCompleteModalOpen(false);
      completeForm.resetFields();
      message.success('RCA分析已完成');
      fetchList();
    } catch (err) {
      message.error('操作失败');
    }
  };

  const handleVerify = async () => {
    if (!selectedRca) return;
    try {
      const res = await rcaApi.verify(selectedRca.id, '审核人');
      setSelectedRca(res as unknown as RcaDetail);
      message.success('RCA已审核通过');
      fetchList();
    } catch (err) {
      message.error('审核失败');
    }
  };

  const handleDelete = async (rcaId: string) => {
    Modal.confirm({
      title: '确认删除',
      content: '删除后将无法恢复，确定删除此RCA分析吗？',
      okText: '确认删除',
      okType: 'danger',
      cancelText: '取消',
      onOk: async () => {
        try {
          await rcaApi.delete(rcaId);
          message.success('已删除');
          if (selectedRca?.id === rcaId) {
            setSelectedRca(null);
          }
          fetchList();
        } catch (err) {
          message.error('删除失败');
        }
      },
    });
  };

  // FTA树编辑：添加子节点
  const handleAddFtaChild = (parentNode: FtaNodeData) => {
    if (!selectedRca) return;
    const newChild: FtaNodeData = {
      nodeType: 'EVENT',
      eventType: 'BASIC_EVENT',
      description: '新原因',
      isConfirmed: false,
      sortOrder: (parentNode.children?.length || 0),
    };
    const updatedRoot = { ...selectedRca.ftaTree! };
    addChildToNode(updatedRoot, parentNode, newChild);
    rcaApi.updateFtaTree(selectedRca.id, updatedRoot).then(res => {
      setSelectedRca(res as unknown as RcaDetail);
    });
  };

  const addChildToNode = (root: FtaNodeData, target: FtaNodeData, child: FtaNodeData): boolean => {
    if (root === target || root.id === target.id) {
      if (!root.children) root.children = [];
      root.children.push(child);
      return true;
    }
    if (root.children) {
      for (const c of root.children) {
        if (addChildToNode(c, target, child)) return true;
      }
    }
    return false;
  };

  // 5-Why链保存
  const handleSaveFiveWhy = async (updatedChain: FiveWhyNodeData[]) => {
    if (!selectedRca) return;
    setSaving(true);
    try {
      const res = await rcaApi.updateFiveWhy(selectedRca.id, updatedChain);
      setSelectedRca(res as unknown as RcaDetail);
      message.success('5-Why分析链已保存');
      fetchList();
    } catch (err) {
      console.error('保存5-Why链失败:', err);
      message.error('保存失败');
    } finally {
      setSaving(false);
    }
  };

  const canEdit = selectedRca ? isEditable(selectedRca.status) : false;

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <span className={styles.title}>
          <AuditOutlined /> 根因分析
        </span>
        <Button
          type="primary"
          size="small"
          icon={<PlusOutlined />}
          onClick={() => setCreateModalOpen(true)}
        >
          新建分析
        </Button>
      </div>

      {/* RCA列表 */}
      <Card size="small" className={styles.listSection}>
        {loading ? (
          <Spin />
        ) : rcaList.length === 0 ? (
          <div className={styles.emptyText}>暂无根因分析记录，点击右上角新建</div>
        ) : (
          <List
            size="small"
            dataSource={rcaList}
            renderItem={(item) => {
              const statusInfo = STATUS_MAP[item.status] || STATUS_MAP.DRAFT;
              const methodInfo = METHOD_MAP[item.analysisMethod] || METHOD_MAP.FTA;
              return (
                <List.Item
                  style={{ cursor: 'pointer', padding: '8px 0' }}
                  actions={[
                    <DeleteOutlined
                      key="delete"
                      style={{ color: '#ff4d4f' }}
                      onClick={(e) => { e.stopPropagation(); handleDelete(item.id); }}
                    />,
                  ]}
                  onClick={() => handleSelectRca(item.id)}
                >
                  <List.Item.Meta
                    title={
                      <span>
                        {methodInfo.icon} {item.title}
                        <Tag color={statusInfo.color} className={styles.statusTag}>
                          {statusInfo.label}
                        </Tag>
                      </span>
                    }
                    description={item.topEvent}
                  />
                </List.Item>
              );
            }}
          />
        )}
      </Card>

      {/* RCA详情 */}
      {selectedRca && (
        <div className={styles.detailSection}>
          <Card
            size="small"
            title={
              <span>
                {METHOD_MAP[selectedRca.analysisMethod]?.icon} {selectedRca.title}
                <Tag color={STATUS_MAP[selectedRca.status]?.color} className={styles.statusTag}>
                  {STATUS_MAP[selectedRca.status]?.label}
                </Tag>
              </span>
            }
            extra={
              <Space>
                {canEdit && selectedRca.analysisMethod === 'FIVE_WHY' && (
                  <Button size="small" loading={saving} style={{ display: 'none' }}>
                    {/* 保存按钮已移至 FiveWhyChain 内部 */}
                  </Button>
                )}
                {canEdit && (
                  <Button size="small" type="primary" onClick={() => setCompleteModalOpen(true)}>
                    完成分析
                  </Button>
                )}
                {selectedRca.status === 'COMPLETED' && (
                  <Button size="small" icon={<CheckCircleOutlined />} onClick={handleVerify}>
                    审核
                  </Button>
                )}
              </Space>
            }
          >
            <div className={styles.metaRow}>
              <span className={styles.metaItem}>
                <span className={styles.metaLabel}>方法:</span>
                {METHOD_MAP[selectedRca.analysisMethod]?.label}
              </span>
              <span className={styles.metaItem}>
                <span className={styles.metaLabel}>分析人:</span>
                {selectedRca.analyst || '-'}
              </span>
              <span className={styles.metaItem}>
                <span className={styles.metaLabel}>创建:</span>
                {selectedRca.createdAt?.slice(0, 10)}
              </span>
            </div>

            {selectedRca.analysisMethod === 'FTA' && (
              <FtaTreeChart
                data={selectedRca.ftaTree || undefined}
                onNodeClick={(node) => handleAddFtaChild(node)}
              />
            )}

            {selectedRca.analysisMethod === 'FIVE_WHY' && (
              <FiveWhyChain
                chain={selectedRca.fiveWhyChain || []}
                editable={canEdit}
                onSave={handleSaveFiveWhy}
              />
            )}

            {selectedRca.rootCause && (
              <div className={styles.conclusionSection}>
                <div className={styles.conclusionTitle}>根因结论</div>
                <div className={styles.conclusionText}>{selectedRca.rootCause}</div>
                {selectedRca.correctiveAction && (
                  <>
                    <Divider style={{ margin: '8px 0' }} />
                    <div className={styles.conclusionTitle}>纠正措施</div>
                    <div className={styles.conclusionText}>{selectedRca.correctiveAction}</div>
                  </>
                )}
                {selectedRca.preventiveAction && (
                  <>
                    <Divider style={{ margin: '8px 0' }} />
                    <div className={styles.conclusionTitle}>预防措施</div>
                    <div className={styles.conclusionText}>{selectedRca.preventiveAction}</div>
                  </>
                )}
              </div>
            )}
          </Card>
        </div>
      )}

      {/* 创建RCA弹窗 */}
      <Modal
        title="新建根因分析"
        open={createModalOpen}
        onOk={handleCreate}
        onCancel={() => { setCreateModalOpen(false); form.resetFields(); }}
        okText="创建"
        cancelText="取消"
      >
        <Form form={form} layout="vertical" initialValues={{ analysisMethod: 'FIVE_WHY' }}>
          <Form.Item name="title" label="分析标题" rules={[{ required: true, message: '请输入标题' }]}>
            <Input placeholder="例如: 3#离心泵轴承过热根因分析" />
          </Form.Item>
          <Form.Item name="analysisMethod" label="分析方法" rules={[{ required: true }]}>
            <Select>
              <Option value="FTA">
                <BranchesOutlined /> FTA故障树分析
              </Option>
              <Option value="FIVE_WHY">
                <ArrowRightOutlined /> 5-Why分析法
              </Option>
            </Select>
          </Form.Item>
          <Form.Item name="topEvent" label="顶事件/问题描述" rules={[{ required: true, message: '请描述问题' }]}>
            <TextArea rows={3} placeholder="描述要分析的故障现象或顶事件" />
          </Form.Item>
        </Form>
      </Modal>

      {/* 完成RCA弹窗 */}
      <Modal
        title="完成根因分析"
        open={completeModalOpen}
        onOk={handleComplete}
        onCancel={() => { setCompleteModalOpen(false); completeForm.resetFields(); }}
        okText="确认完成"
        cancelText="取消"
      >
        <Form form={completeForm} layout="vertical">
          <Form.Item name="rootCause" label="根因结论" rules={[{ required: true, message: '请填写根因' }]}>
            <TextArea rows={2} placeholder="确定的根本原因" />
          </Form.Item>
          <Form.Item name="correctiveAction" label="纠正措施" rules={[{ required: true, message: '请填写纠正措施' }]}>
            <TextArea rows={2} placeholder="针对根因的纠正措施" />
          </Form.Item>
          <Form.Item name="preventiveAction" label="预防措施">
            <TextArea rows={2} placeholder="防止再次发生的预防措施" />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};

export default RcaAnalysisPanel;
