import React, { useState } from 'react';
import { Card, Upload, Button, message, Table, Space, Input, List, Tag } from 'antd';
import type { UploadProps } from 'antd';
import { UploadOutlined, SearchOutlined, FileTextOutlined } from '@ant-design/icons';
import { processKnowledgeApi, ProcessParameter, ProcessRagResult } from '@/services/processKnowledgeApi';
import styles from './ProcessKnowledge.module.css';

const ProcessKnowledge: React.FC = () => {
  const [documentId, setDocumentId] = useState<string>('');
  const [documentName, setDocumentName] = useState<string>('');
  const [parameters, setParameters] = useState<ProcessParameter[]>([]);
  const [ragResults, setRagResults] = useState<ProcessRagResult[]>([]);
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(false);

  const uploadProps: UploadProps = {
    maxCount: 1,
    customRequest: async ({ file, onSuccess, onError }) => {
      try {
        setLoading(true);
        const result = await processKnowledgeApi.upload(file as File);
        setDocumentId(result.documentId);
        setDocumentName(result.name);
        message.success('工艺文档上传并解析成功');
        onSuccess?.(result);
      } catch (e) {
        message.error('上传失败');
        onError?.(new Error('upload failed'));
      } finally {
        setLoading(false);
      }
    }
  };

  const handleExtract = async () => {
    if (!documentId) {
      message.warning('请先上传工艺文档');
      return;
    }
    setLoading(true);
    try {
      const list = await processKnowledgeApi.extractParameters(documentId);
      setParameters(Array.isArray(list) ? list : []);
      message.success('参数提取完成');
    } catch {
      message.error('参数提取失败');
    } finally {
      setLoading(false);
    }
  };

  const handleSearch = async () => {
    if (!query.trim()) {
      message.warning('请输入检索内容');
      return;
    }
    setLoading(true);
    try {
      const results = await processKnowledgeApi.search(query, documentId || undefined, 5, 'hybrid');
      setRagResults(Array.isArray(results) ? results : []);
    } catch {
      message.error('检索失败');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className={styles.container}>
      <Card title="工艺知识管理" className={styles.card}>
        <Space direction="vertical" size={16} style={{ width: '100%' }}>
          <Space>
            <Upload {...uploadProps} showUploadList>
              <Button icon={<UploadOutlined />} loading={loading}>上传工艺文档</Button>
            </Upload>
            <Button type="primary" icon={<FileTextOutlined />} onClick={handleExtract} loading={loading}>
              提取工艺参数
            </Button>
          </Space>

          {documentId && (
            <div className={styles.docInfo}>
              当前文档：<Tag color="blue">{documentName}</Tag>
              <Tag>{documentId}</Tag>
            </div>
          )}

          <Table<ProcessParameter>
            rowKey="id"
            dataSource={parameters}
            pagination={{ pageSize: 8 }}
            columns={[
              { title: '参数名', dataIndex: 'parameterName' },
              { title: '参数值', dataIndex: 'parameterValue' },
              { title: '最小值', dataIndex: 'minValue' },
              { title: '最大值', dataIndex: 'maxValue' },
              { title: '单位', dataIndex: 'unit' },
              { title: '置信度', dataIndex: 'confidence' },
            ]}
          />
        </Space>
      </Card>

      <Card title="工艺知识检索" className={styles.card}>
        <Space.Compact style={{ width: '100%' }}>
          <Input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="输入工艺问题，如：温度范围" />
          <Button type="primary" icon={<SearchOutlined />} onClick={handleSearch} loading={loading}>检索</Button>
        </Space.Compact>

        <List
          style={{ marginTop: 16 }}
          dataSource={ragResults}
          locale={{ emptyText: '暂无检索结果' }}
          renderItem={(item) => (
            <List.Item>
              <List.Item.Meta
                title={<Space><span>{item.title || '工艺片段'}</span><Tag>{item.sourceType}</Tag></Space>}
                description={item.content}
              />
            </List.Item>
          )}
        />
      </Card>
    </div>
  );
};

export default ProcessKnowledge;
