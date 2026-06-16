import React, { useState, useEffect, useCallback } from 'react'
import {
  Modal,
  Steps,
  Button,
  Upload,
  message,
  List,
  Typography,
  Radio,
  Input,
  Slider,
  Space,
  Divider,
  Progress,
  Card,
  Select,
  Form,
  Alert,
  Tag,
  Descriptions,
  Spin,
  Empty,
  Statistic,
  Row,
  Col,
} from 'antd'
import { knowledgeApi, ChunkPreviewResult } from '@/services/knowledgeApi'
import {
  InboxOutlined,
  FileOutlined,
  DeleteOutlined,
  SettingOutlined,
  LoadingOutlined,
  CheckCircleOutlined,
  CloseCircleOutlined,
  FileTextOutlined,
  DatabaseOutlined,
  ReloadOutlined,
  EyeOutlined,
} from '@ant-design/icons'
import type { UploadFile, UploadProps } from 'antd'
import styles from './DocumentUploadWizard.module.css'

const { Step } = Steps
const { Text, Title, Paragraph } = Typography
const { Dragger } = Upload
const { TextArea } = Input
const { Option } = Select

// 支持的文件类型
const SUPPORTED_TYPES = {
  '.pdf': 'PDF',
  '.doc': 'Word',
  '.docx': 'Word',
  '.txt': '文本',
  '.md': 'Markdown',
  '.html': 'HTML',
  '.htm': 'HTML',
}

// Embedding模型选项
const EMBEDDING_MODELS = [
  { value: 'dashscope-embedding-v1', label: '阿里百炼 text-embedding-v1', provider: '阿里百炼' },
  { value: 'dashscope-embedding-v2', label: '阿里百炼 text-embedding-v2', provider: '阿里百炼' },
  { value: 'dashscope-embedding-v3', label: '阿里百炼 text-embedding-v3', provider: '阿里百炼' },
  { value: 'dashscope-embedding-v4', label: '阿里百炼 text-embedding-v4', provider: '阿里百炼' },
  { value: 'dashscope-embedding-async-v1', label: '阿里百炼 text-embedding-async-v1', provider: '阿里百炼' },
  { value: 'dashscope-embedding-async-v2', label: '阿里百炼 text-embedding-async-v2', provider: '阿里百炼' },
  { value: 'qwen2.5-vl-embedding', label: 'Qwen2.5-VL-Embedding', provider: '阿里百炼' },
  { value: 'qwen3-vl-embedding', label: 'Qwen3-VL-Embedding', provider: '阿里百炼' },
  { value: 'openai-ada-002', label: 'OpenAI text-embedding-ada-002', provider: 'OpenAI' },
  { value: 'openai-3-small', label: 'OpenAI text-embedding-3-small', provider: 'OpenAI' },
  { value: 'openai-3-large', label: 'OpenAI text-embedding-3-large', provider: 'OpenAI' },
  { value: 'zhipu-embedding-2', label: '智谱AI Embedding-2', provider: '智谱AI' },
  { value: 'local-bge-small', label: '本地 BGE-small', provider: '本地模型' },
  { value: 'local-bge-large', label: '本地 BGE-large', provider: '本地模型' },
]

interface DocumentUploadWizardProps {
  visible: boolean
  knowledgeBaseId: string
  onCancel: () => void
  onSuccess: () => void
}

interface ProcessingFile {
  uid: string
  name: string
  status: 'waiting' | 'parsing' | 'chunking' | 'embedding' | 'keyword' | 'completed' | 'failed'
  progress: number
  error?: string
}

const DocumentUploadWizard: React.FC<DocumentUploadWizardProps> = ({
  visible,
  knowledgeBaseId,
  onCancel,
  onSuccess,
}) => {
  const [currentStep, setCurrentStep] = useState(0)
  const [fileList, setFileList] = useState<UploadFile[]>([])

  // 分段设置
  const [segmentMode, setSegmentMode] = useState<'auto' | 'custom'>('auto')
  const [autoSettings, setAutoSettings] = useState({
    chunkSize: 500,
    chunkOverlap: 50,
  })
  const [customSettings, setCustomSettings] = useState({
    separator: '\\n\\n',
    maxLength: 1000,
  })

  // 处理配置
  const [embeddingModel, setEmbeddingModel] = useState('dashscope-embedding-v2')
  const [processing, setProcessing] = useState(false)
  const [processingFiles, setProcessingFiles] = useState<ProcessingFile[]>([])
  const [overallProgress, setOverallProgress] = useState(0)

  // 分块预览
  const [previewVisible, setPreviewVisible] = useState(false)
  const [previewLoading, setPreviewLoading] = useState(false)
  const [previewResult, setPreviewResult] = useState<ChunkPreviewResult | null>(null)
  const [previewText, setPreviewText] = useState('')

  // 重置状态
  const resetState = () => {
    setCurrentStep(0)
    setFileList([])
    setSegmentMode('auto')
    setAutoSettings({ chunkSize: 500, chunkOverlap: 50 })
    setCustomSettings({ separator: '\\n\\n', maxLength: 1000 })
    setEmbeddingModel('dashscope-embedding-v2')
    setProcessing(false)
    setProcessingFiles([])
    setOverallProgress(0)
    setPreviewVisible(false)
    setPreviewLoading(false)
    setPreviewResult(null)
  }

  // 读取文件内容
  const readFileContent = (file: File): Promise<string> => {
    return new Promise((resolve, reject) => {
      const reader = new FileReader()
      reader.onload = (e) => resolve(e.target?.result as string)
      reader.onerror = reject
      
      const ext = file.name.split('.').pop()?.toLowerCase()
      if (ext === 'txt' || ext === 'md' || ext === 'html' || ext === 'htm') {
        reader.readAsText(file)
      } else {
        resolve(`[文件: ${file.name}]\n\n此文件类型需要在后端解析。实际上传时会正确处理。`)
      }
    })
  }

  // 分块预览函数
  const handlePreviewChunks = async () => {
    if (fileList.length === 0) {
      message.warning('请先上传文件')
      return
    }

    setPreviewLoading(true)
    setPreviewVisible(true)
    setPreviewResult(null)

    try {
      const file = fileList[0].originFileObj as File
      const content = await readFileContent(file)
      const previewContent = content.substring(0, 10000)
      
      const result = await knowledgeApi.previewChunks({
        content: previewContent,
        segmentMode: segmentMode,
        chunkSize: autoSettings.chunkSize,
        chunkOverlap: autoSettings.chunkOverlap,
        separator: customSettings.separator,
        maxLength: customSettings.maxLength,
      })
      
      setPreviewResult(result)
    } catch (error) {
      message.error('预览分块失败')
      console.error(error)
    } finally {
      setPreviewLoading(false)
    }
  }

  // 关闭弹窗
  const handleCancel = () => {
    if (processing) {
      Modal.confirm({
        title: '确认取消？',
        content: '文档正在处理中，取消后将中断处理，已处理的数据将被保留。',
        onOk: () => {
          resetState()
          onCancel()
        },
      })
    } else {
      resetState()
      onCancel()
    }
  }

  // 文件上传配置
  const uploadProps: UploadProps = {
    accept: '.pdf,.doc,.docx,.txt,.md,.html,.htm',
    multiple: true,
    fileList,
    beforeUpload: (file) => {
      const ext = '.' + file.name.split('.').pop()?.toLowerCase()
      if (!Object.keys(SUPPORTED_TYPES).includes(ext)) {
        message.error(`不支持的文件格式: ${ext}`)
        return Upload.LIST_IGNORE
      }
      const isLt50M = file.size / 1024 / 1024 < 50
      if (!isLt50M) {
        message.error('文件大小不能超过 50MB')
        return Upload.LIST_IGNORE
      }
      return false
    },
    onChange: ({ fileList: newFileList }) => {
      setFileList(newFileList)
    },
    onRemove: (file) => {
      const newList = fileList.filter((f) => f.uid !== file.uid)
      setFileList(newList)
      return true
    },
  }

  // 下一步
  const handleNext = () => {
    if (currentStep === 0 && fileList.length === 0) {
      message.error('请至少上传一个文档')
      return
    }
    if (currentStep === 2) {
      handleStartProcessing()
    } else {
      setCurrentStep(currentStep + 1)
    }
  }

  // 上一步
  const handlePrev = () => {
    setCurrentStep(currentStep - 1)
  }

  // 开始处理
  const handleStartProcessing = async () => {
    setProcessing(true)

    // 初始化处理文件列表
    const initialFiles: ProcessingFile[] = fileList.map((file) => ({
      uid: file.uid,
      name: file.name,
      status: 'waiting',
      progress: 0,
    }))
    setProcessingFiles(initialFiles)

    // 实际上传文件
    for (let i = 0; i < fileList.length; i++) {
      const file = fileList[i]
      const originFile = file.originFileObj

      if (!originFile) {
        updateFileStatus(file.uid, 'failed', 0)
        message.error(`文件 ${file.name} 不存在`)
        continue
      }

      try {
        // 更新状态为解析中
        updateFileStatus(file.uid, 'parsing', 10)

        // 准备分段配置参数
        const segmentConfig = segmentMode === 'auto' 
          ? {
              segmentMode: 'auto' as const,
              chunkSize: autoSettings.chunkSize,
              chunkOverlap: autoSettings.chunkOverlap,
            }
          : {
              segmentMode: 'custom' as const,
              separator: customSettings.separator,
              maxLength: customSettings.maxLength,
            }

        // 调用 API 上传文件
        await knowledgeApi.uploadDocument(
          knowledgeBaseId,
          originFile,
          (progress) => {
            // 更新上传进度
            const adjustedProgress = Math.min(10 + progress * 0.8, 90)
            updateFileStatus(file.uid, 'embedding', adjustedProgress)
          },
          segmentConfig
        )

        // 上传完成
        updateFileStatus(file.uid, 'completed', 100)
        message.success(`文件 ${file.name} 上传成功`)

      } catch (error) {
        console.error('上传文件失败:', error)
        updateFileStatus(file.uid, 'failed', 0)
        message.error(`文件 ${file.name} 上传失败`)
      }

      // 更新总体进度
      setOverallProgress(((i + 1) / fileList.length) * 100)
    }

    message.success('所有文档上传完成')
    setTimeout(() => {
      resetState()
      onSuccess()
    }, 1000)
  }

  // 更新文件状态
  const updateFileStatus = (uid: string, status: ProcessingFile['status'], progress: number) => {
    setProcessingFiles((prev) =>
      prev.map((f) => (f.uid === uid ? { ...f, status, progress } : f))
    )
  }

  // 模拟延迟
  const simulateDelay = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms))

  // 获取文件类型标签
  const getFileTypeLabel = (filename: string) => {
    const ext = '.' + filename.split('.').pop()?.toLowerCase()
    return SUPPORTED_TYPES[ext as keyof typeof SUPPORTED_TYPES] || '未知'
  }

  // 获取状态标签
  const getStatusTag = (status: ProcessingFile['status']) => {
    const statusMap: Record<string, { color: string; text: string; icon?: React.ReactNode }> = {
      waiting: { color: 'default', text: '等待中' },
      parsing: { color: 'processing', text: '解析中', icon: <LoadingOutlined /> },
      chunking: { color: 'processing', text: '分段中', icon: <LoadingOutlined /> },
      embedding: { color: 'processing', text: '向量化', icon: <LoadingOutlined /> },
      keyword: { color: 'processing', text: '提取关键词', icon: <LoadingOutlined /> },
      completed: { color: 'success', text: '已完成', icon: <CheckCircleOutlined /> },
      failed: { color: 'error', text: '失败', icon: <CloseCircleOutlined /> },
    }
    const { color, text, icon } = statusMap[status] || statusMap.waiting
    return (
      <Tag color={color} icon={icon}>
        {text}
      </Tag>
    )
  }

  // 渲染步骤内容
  const renderStepContent = () => {
    switch (currentStep) {
      case 0:
        return (
          <div className={styles.stepContent}>
            <Alert
              message="支持格式"
              description="PDF、Word（doc/docx）、TXT、Markdown、HTML。单个文件大小不超过 50MB。"
              type="info"
              showIcon
              className={styles.uploadAlert}
            />
            <Dragger {...uploadProps} className={styles.uploadDragger}>
              <p className="ant-upload-drag-icon">
                <InboxOutlined />
              </p>
              <p className="ant-upload-text">点击或拖拽文件到此区域上传</p>
              <p className="ant-upload-hint">支持批量上传多个文件</p>
            </Dragger>
            {fileList.length > 0 && (
              <List
                className={styles.fileList}
                header={<Text strong>已选择 {fileList.length} 个文件</Text>}
                bordered
                dataSource={fileList}
                renderItem={(file) => (
                  <List.Item
                    actions={[
                      <Button
                        type="text"
                        danger
                        icon={<DeleteOutlined />}
                        onClick={() => {
                          const newList = fileList.filter((f) => f.uid !== file.uid)
                          setFileList(newList)
                        }}
                      >
                        移除
                      </Button>,
                    ]}
                  >
                    <List.Item.Meta
                      avatar={<FileTextOutlined className={styles.fileIcon} />}
                      title={file.name}
                      description={
                        <Space>
                          <Tag>{getFileTypeLabel(file.name)}</Tag>
                          <Text type="secondary">
                            {(file.size! / 1024).toFixed(1)} KB
                          </Text>
                        </Space>
                      }
                    />
                  </List.Item>
                )}
              />
            )}
          </div>
        )

      case 1:
        return (
          <div className={styles.stepContent}>
            <Card title="分段方式" className={styles.segmentCard}>
              <Radio.Group
                value={segmentMode}
                onChange={(e) => setSegmentMode(e.target.value)}
                className={styles.segmentRadioGroup}
              >
                <Radio.Button value="auto" className={styles.segmentRadioButton}>
                  <DatabaseOutlined className={styles.radioIcon} />
                  <div className={styles.radioContent}>
                    <Text strong>自动分段</Text>
                    <Paragraph type="secondary" className={styles.radioDesc}>
                      智能识别文档结构，自动清洗并分段
                    </Paragraph>
                  </div>
                </Radio.Button>
                <Radio.Button value="custom" className={styles.segmentRadioButton}>
                  <SettingOutlined className={styles.radioIcon} />
                  <div className={styles.radioContent}>
                    <Text strong>自定义分段</Text>
                    <Paragraph type="secondary" className={styles.radioDesc}>
                      手动设置分段规则和分隔符
                    </Paragraph>
                  </div>
                </Radio.Button>
              </Radio.Group>

              <Divider />

              {segmentMode === 'auto' ? (
                <div className={styles.autoSettings}>
                  <Form layout="vertical">
                    <Form.Item label="分段长度（字符）">
                      <Slider
                        min={100}
                        max={2000}
                        step={50}
                        value={autoSettings.chunkSize}
                        onChange={(value) =>
                          setAutoSettings({ ...autoSettings, chunkSize: value })
                        }
                        marks={{ 100: '100', 500: '500', 1000: '1000', 1500: '1500', 2000: '2000' }}
                      />
                      <Text type="secondary">当前：{autoSettings.chunkSize} 字符</Text>
                    </Form.Item>
                    <Form.Item label="分段重叠（字符）">
                      <Slider
                        min={0}
                        max={500}
                        step={10}
                        value={autoSettings.chunkOverlap}
                        onChange={(value) =>
                          setAutoSettings({ ...autoSettings, chunkOverlap: value })
                        }
                        marks={{ 0: '0', 100: '100', 250: '250', 500: '500' }}
                      />
                      <Text type="secondary">当前：{autoSettings.chunkOverlap} 字符</Text>
                    </Form.Item>
                  </Form>
                  <Alert
                    message="自动分段说明"
                    description="系统会智能识别文档的标题、段落结构，自动清洗页眉页脚等无关内容，确保分段后的内容语义完整。"
                    type="info"
                    showIcon
                  />
                  
                  <div style={{ marginTop: 16, textAlign: 'center' }}>
                    <Button
                      type="default"
                      icon={<EyeOutlined />}
                      onClick={handlePreviewChunks}
                      loading={previewLoading}
                      disabled={fileList.length === 0}
                    >
                      预览分块效果
                    </Button>
                  </div>
                </div>
              ) : (
                <div className={styles.customSettings}>
                  <Form layout="vertical">
                    <Form.Item label="分段分隔符">
                      <TextArea
                        value={customSettings.separator}
                        onChange={(e) =>
                          setCustomSettings({ ...customSettings, separator: e.target.value })
                        }
                        placeholder="输入分隔符，如：\\n\\n 表示两个换行"
                        rows={3}
                      />
                      <Text type="secondary">支持正则表达式，如 \\n\\n 表示双换行</Text>
                    </Form.Item>
                    <Form.Item label="最大分段长度（字符）">
                      <Slider
                        min={100}
                        max={5000}
                        step={100}
                        value={customSettings.maxLength}
                        onChange={(value) =>
                          setCustomSettings({ ...customSettings, maxLength: value })
                        }
                        marks={{ 100: '100', 1000: '1000', 2500: '2500', 5000: '5000' }}
                      />
                      <Text type="secondary">当前：{customSettings.maxLength} 字符</Text>
                    </Form.Item>
                  </Form>
                </div>
              )}

              <Divider />

              <div style={{ textAlign: 'center' }}>
                <Button
                  type="primary"
                  icon={<EyeOutlined />}
                  onClick={handlePreviewChunks}
                  disabled={fileList.length === 0}
                >
                  预览分块效果
                </Button>
                <Text type="secondary" style={{ display: 'block', marginTop: 8 }}>
                  上传文件后可预览分块效果（预览最多10000字符）
                </Text>
              </div>
            </Card>
          </div>
        )

      case 2:
        return (
          <div className={styles.stepContent}>
            {processing ? (
              <div className={styles.processingContainer}>
                <Card className={styles.progressCard}>
                  <div className={styles.overallProgress}>
                    <Title level={4}>
                      <LoadingOutlined className={styles.spinIcon} /> 正在处理文档
                    </Title>
                    <Progress percent={Math.round(overallProgress)} status="active" />
                    <Text type="secondary">
                      已完成 {processingFiles.filter((f) => f.status === 'completed').length} / {processingFiles.length} 个文件
                    </Text>
                  </div>
                </Card>

                <List
                  className={styles.processingList}
                  dataSource={processingFiles}
                  renderItem={(file) => (
                    <List.Item key={file.uid}>
                      <div className={styles.processingItem}>
                        <div className={styles.fileInfo}>
                          <FileTextOutlined className={styles.fileIcon} />
                          <Text ellipsis className={styles.fileName}>
                            {file.name}
                          </Text>
                        </div>
                        <div className={styles.progressInfo}>
                          {getStatusTag(file.status)}
                          <Progress
                            percent={file.progress}
                            size="small"
                            className={styles.fileProgress}
                            status={file.status === 'failed' ? 'exception' : undefined}
                          />
                        </div>
                      </div>
                    </List.Item>
                  )}
                />
              </div>
            ) : (
              <div className={styles.confirmContainer}>
                <Card title="处理配置确认" className={styles.confirmCard}>
                  <Descriptions column={1} bordered>
                    <Descriptions.Item label="待处理文件">
                      {fileList.length} 个文件
                    </Descriptions.Item>
                    <Descriptions.Item label="分段方式">
                      {segmentMode === 'auto' ? '自动分段' : '自定义分段'}
                    </Descriptions.Item>
                    {segmentMode === 'auto' ? (
                      <>
                        <Descriptions.Item label="分段长度">
                          {autoSettings.chunkSize} 字符
                        </Descriptions.Item>
                        <Descriptions.Item label="分段重叠">
                          {autoSettings.chunkOverlap} 字符
                        </Descriptions.Item>
                      </>
                    ) : (
                      <>
                        <Descriptions.Item label="分隔符">
                          {customSettings.separator}
                        </Descriptions.Item>
                        <Descriptions.Item label="最大长度">
                          {customSettings.maxLength} 字符
                        </Descriptions.Item>
                      </>
                    )}
                    <Descriptions.Item label="Embedding模型">
                      <Select
                        value={embeddingModel}
                        onChange={setEmbeddingModel}
                        style={{ width: 300 }}
                      >
                        {EMBEDDING_MODELS.map((model) => (
                          <Option key={model.value} value={model.value}>
                            <div className={styles.modelOption}>
                              <span>{model.label}</span>
                              <Tag>{model.provider}</Tag>
                            </div>
                          </Option>
                        ))}
                      </Select>
                    </Descriptions.Item>
                  </Descriptions>

                  <Alert
                    message="处理流程"
                    description="点击开始后，系统将依次进行：文档解析 → 文本分段 → 向量化处理 → 关键词提取 → 数据入库。处理过程中请勿关闭窗口。"
                    type="warning"
                    showIcon
                    className={styles.processAlert}
                  />
                </Card>
              </div>
            )}
          </div>
        )

      default:
        return null
    }
  }

  return (
    <Modal
      title="上传文档"
      open={visible}
      onCancel={handleCancel}
      footer={null}
      width={720}
      maskClosable={!processing}
      destroyOnClose
    >
      <Steps current={currentStep} className={styles.steps}>
        <Step title="上传文件" icon={<FileOutlined />} />
        <Step title="分段设置" icon={<SettingOutlined />} />
        <Step title="开始处理" icon={<DatabaseOutlined />} />
      </Steps>

      {renderStepContent()}

      <div className={styles.footer}>
        {currentStep > 0 && !processing && (
          <Button onClick={handlePrev} style={{ marginRight: 8 }}>
            上一步
          </Button>
        )}
        {currentStep < 2 && (
          <Button type="primary" onClick={handleNext} disabled={fileList.length === 0}>
            下一步
          </Button>
        )}
        {currentStep === 2 && !processing && (
          <Button type="primary" onClick={handleNext}>
            开始处理
          </Button>
        )}
      </div>

      {/* 分块预览弹窗 */}
      <Modal
        title="分块预览"
        open={previewVisible}
        onCancel={() => setPreviewVisible(false)}
        footer={null}
        width={800}
      >
        {previewLoading ? (
          <div style={{ textAlign: 'center', padding: 40 }}>
            <Spin size="large" />
            <div style={{ marginTop: 16 }}><Text>正在分析分块效果...</Text></div>
          </div>
        ) : previewResult ? (
          <>
            <Card size="small" style={{ marginBottom: 16 }}>
              <Row gutter={16}>
                <Col span={6}>
                  <Statistic title="总分块数" value={previewResult.totalChunks} />
                </Col>
                <Col span={6}>
                  <Statistic title="原始字符数" value={previewResult.totalChars} />
                </Col>
                <Col span={6}>
                  <Statistic title="平均分块大小" value={previewResult.avgChunkSize} precision={0} />
                </Col>
                <Col span={6}>
                  <Statistic title="分块模式" value={previewResult.segmentMode === 'auto' ? '自动' : '自定义'} />
                </Col>
              </Row>
            </Card>
            
            <Alert 
              message={previewResult.configSummary} 
              type="info" 
              style={{ marginBottom: 16 }} 
              showIcon 
            />
            
            <div style={{ maxHeight: 400, overflow: 'auto' }}>
              <List
                dataSource={previewResult.chunks}
                renderItem={(chunk) => (
                  <List.Item>
                    <Card 
                      size="small" 
                      style={{ width: '100%' }}
                      title={
                        <Space>
                          <Tag color="blue">#{chunk.index}</Tag>
                          <Text type="secondary">{chunk.charCount} 字符 / ~{chunk.tokenCount} tokens</Text>
                        </Space>
                      }
                    >
                      <Paragraph 
                        ellipsis={{ rows: 3, expandable: true, symbol: '展开' }}
                        style={{ marginBottom: 0, whiteSpace: 'pre-wrap' }}
                      >
                        {chunk.content}
                      </Paragraph>
                    </Card>
                  </List.Item>
                )}
              />
            </div>
          </>
        ) : (
          <Empty description="暂无预览数据" />
        )}
      </Modal>
    </Modal>
  )
}

export default DocumentUploadWizard
