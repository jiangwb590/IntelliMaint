import React, { useState, useEffect, useMemo } from 'react'
import { Card, Tag, Button, Input, List, Modal, Select, Avatar, Spin, Empty, Space, message, Progress } from 'antd'
import {
  UploadOutlined,
  RobotOutlined,
  SendOutlined,
  SearchOutlined,
  ReloadOutlined,
  FullscreenOutlined,
  PlusCircleOutlined,
  FileTextOutlined,
  FilePdfOutlined,
  FileExcelOutlined,
  BookOutlined,
} from '@ant-design/icons'
import styles from './KnowledgeBaseNew.module.css'
import { knowledgeApi } from '@/services/knowledgeApi'
import { knowledgeGraphApi } from '@/services/knowledgeGraphApi'
import { post } from '@/services/api'

/* ────────── 类型定义 ────────── */

interface ChatMsg {
  role: 'user' | 'ai'
  content: string
  sources?: { title: string; relevance: number }[]
}

interface GraphNodeDisplay {
  id: string
  label: string
  x: number
  y: number
  color: string
  type: string
}

/* ────────── 颜色映射 ────────── */

const ENTITY_COLORS: Record<string, string> = {
  'EQUIPMENT': '#6366f1',
  'FAULT': '#ef4444',
  'SYMPTOM': '#f59e0b',
  'CAUSE': '#8b5cf6',
  'SOLUTION': '#10b981',
  'PART': '#3b82f6',
  'PERSON': '#06b6d4',
  'KNOWLEDGE': '#64748b',
}

const ENTITY_TYPE_LABEL: Record<string, string> = {
  'EQUIPMENT': '设备',
  'FAULT': '故障',
  'SYMPTOM': '症状',
  'CAUSE': '原因',
  'SOLUTION': '解决方案',
  'PART': '备件',
  'PERSON': '人员',
  'KNOWLEDGE': '知识',
}

/* ────────── 组件 ────────── */

const KnowledgeBaseNew: React.FC = () => {
  const [loading, setLoading] = useState(true)
  const [searchText, setSearchText] = useState('')
  const [categoryFilter, setCategoryFilter] = useState<string | undefined>(undefined)
  const [chatInput, setChatInput] = useState('')
  const [chatMessages, setChatMessages] = useState<ChatMsg[]>([])
  const [chatLoading, setChatLoading] = useState(false)
  const [uploadModalOpen, setUploadModalOpen] = useState(false)
  const [graphFullscreenOpen, setGraphFullscreenOpen] = useState(false)
  const [addRelationModalOpen, setAddRelationModalOpen] = useState(false)
  const [selectedKbId, setSelectedKbId] = useState<string>('')

  // 新建知识库
  const [createModalOpen, setCreateModalOpen] = useState(false)
  const [newKbName, setNewKbName] = useState('')
  const [newKbDesc, setNewKbDesc] = useState('')
  const [newKbType, setNewKbType] = useState<'document' | 'qa' | 'web'>('document')
  const [createLoading, setCreateLoading] = useState(false)

  // 添加知识节点
  const [addNodeModalOpen, setAddNodeModalOpen] = useState(false)
  const [newNodeName, setNewNodeName] = useState('')
  const [newNodeType, setNewNodeType] = useState('EQUIPMENT')
  const [newNodeDesc, setNewNodeDesc] = useState('')
  const [addNodeLoading, setAddNodeLoading] = useState(false)

  // 上传文档
  const [uploadingFile, setUploadingFile] = useState<File | null>(null)
  const [uploadProgress, setUploadProgress] = useState(0)
  const [uploadSubmitting, setUploadSubmitting] = useState(false)
  const fileInputRef = React.useRef<HTMLInputElement>(null)

  // 关系查询
  const [queryModalOpen, setQueryModalOpen] = useState(false)
  const [queryText, setQueryText] = useState('')
  const [queryResults, setQueryResults] = useState<{ node: GraphNodeDisplay | null; related: { edgeLabel: string; node: GraphNodeDisplay; direction: 'out' | 'in' }[] } | null>(null)

  // 添加知识关系
  const [relSourceId, setRelSourceId] = useState('')
  const [relTargetId, setRelTargetId] = useState('')
  const [relType, setRelType] = useState('causes')
  const [relLabel, setRelLabel] = useState('')
  const [addRelLoading, setAddRelLoading] = useState(false)

  // 数据状态
  const [kpis, setKpis] = useState<{ label: string; value: number; unit: string; color: string }[]>([])
  const [documents, setDocuments] = useState<any[]>([])
  const [knowledgeBases, setKnowledgeBases] = useState<any[]>([])
  const [docPage, setDocPage] = useState(0)
  const [hasMoreDocs, setHasMoreDocs] = useState(false)
  const [docsLoading, setDocsLoading] = useState(false)
  const [graphNodes, setGraphNodes] = useState<GraphNodeDisplay[]>([])
  const [graphEdges, setGraphEdges] = useState<{ x1: number; y1: number; x2: number; y2: number; label?: string; sourceId?: string; targetId?: string }[]>([])
  const [hotSearchTags, setHotSearchTags] = useState<string[]>([])
  const [usageStats, setUsageStats] = useState({ satisfaction: 0, avgResponse: '-', monthlyQa: 0 })
  const [indexedRate, setIndexedRate] = useState('0%')

  useEffect(() => {
    loadAllData()
  }, [])

  // 切换知识库时重新加载文档
  useEffect(() => {
    if (selectedKbId) {
      setDocPage(0)
      loadDocuments(selectedKbId, 0, true)
    }
  }, [selectedKbId])

  /* ── 加载指定知识库的文档（支持分页） ── */
  const loadDocuments = async (kbId: string, page: number, reset: boolean = false) => {
    setDocsLoading(true)
    try {
      const docRes = await knowledgeApi.getDocuments(kbId, { page, size: 20 })
      const loadedDocs = (docRes as any)?.content || (Array.isArray(docRes) ? docRes : [])
      const totalPages = (docRes as any)?.totalPages ?? 1
      setHasMoreDocs(page + 1 < totalPages)
      setDocuments(prev => reset ? loadedDocs : [...prev, ...loadedDocs])
      setDocPage(page)

      // 索引率
      const allDocs = reset ? loadedDocs : [...documents, ...loadedDocs]
      const indexedDocs = allDocs.filter((d: any) => d.status === 'INDEXED' || d.status === 'indexed').length
      const totalDocCount = allDocs.length || 1
      setIndexedRate(totalDocCount > 0 ? `${Math.round((indexedDocs / totalDocCount) * 100)}%` : '0%')

      // 热搜标签
      const tags = new Set<string>()
      allDocs.forEach((doc: any) => {
        const name = doc.fileName || doc.name || ''
        if (name.includes('维护')) tags.add('维护')
        if (name.includes('故障')) tags.add('故障诊断')
        if (name.includes('振动')) tags.add('振动异常')
        if (name.includes('液压')) tags.add('液压系统')
        if (name.includes('轴承')) tags.add('轴承更换')
        if (name.includes('保养')) tags.add('保养周期')
      })
      setHotSearchTags(tags.size > 0 ? Array.from(tags).slice(0, 5) : [])
    } catch {
      if (reset) setDocuments([])
    } finally {
      setDocsLoading(false)
    }
  }

  const loadAllData = async () => {
    setLoading(true)
    try {
      const [kbRes, graphRes] = await Promise.allSettled([
        knowledgeApi.getKnowledgeBases({ page: 0, size: 50 }),
        knowledgeGraphApi.getGraph(),
      ])

      // 知识库列表
      const kbData = kbRes.status === 'fulfilled' ? kbRes.value : null
      const kbList = (kbData as any)?.content || (Array.isArray(kbData) ? kbData : [])
      setKnowledgeBases(kbList)

      // 默认选中第一个知识库（仅在未选中时）
      if (kbList.length > 0 && !selectedKbId) {
        setSelectedKbId(kbList[0].id)
      }

      // KPI - 从知识库数据聚合
      const totalDocs = kbList.reduce((sum: number, kb: any) => sum + (kb.documentCount || 0), 0)
      const totalSize = kbList.reduce((sum: number, kb: any) => sum + (kb.totalSize || 0), 0)
      setKpis([
        { label: '知识文档总数', value: totalDocs, unit: '篇', color: '#1677ff' },
        { label: '知识库数量', value: kbList.length, unit: '个', color: '#ff4d4f' },
        { label: '知识图谱节点', value: 0, unit: '个', color: '#722ed1' },
        { label: '本月AI问答', value: 0, unit: '次', color: '#13c2c2' },
      ])

      // 知识图谱
      const graphData = graphRes.status === 'fulfilled' ? graphRes.value : null
      const gData = graphData as any
      if (gData?.nodes && Array.isArray(gData.nodes)) {
        // 将图谱节点映射到SVG坐标（环形布局，但不再截断数量）
        const nodeCount = gData.nodes.length
        const displayNodes: GraphNodeDisplay[] = gData.nodes.map((node: any, i: number) => {
          const angle = (2 * Math.PI * i) / nodeCount
          const radius = nodeCount <= 5 ? 80 : nodeCount <= 15 ? 130 : 170
          return {
            id: node.id,
            label: node.name || node.entityType || '',
            x: 200 + Math.cos(angle) * radius,
            y: 180 + Math.sin(angle) * radius,
            color: ENTITY_COLORS[node.entityType] || '#1677ff',
            type: node.entityType || '',
          }
        })
        setGraphNodes(displayNodes)

        // 更新 KPI 中的图谱节点数
        setKpis(prev => prev.map(k => k.label === '知识图谱节点' ? { ...k, value: gData.nodes.length } : k))

        // 连线（不再截断数量）
        if (gData.edges && Array.isArray(gData.edges)) {
          const nodeMap = new Map(displayNodes.map(n => [n.id, n]))
          const edges: { x1: number; y1: number; x2: number; y2: number; label?: string; sourceId?: string; targetId?: string }[] = []
          gData.edges.forEach((edge: any) => {
            const source = nodeMap.get(edge.sourceId)
            const target = nodeMap.get(edge.targetId)
            if (source && target) {
              edges.push({ x1: source.x, y1: source.y, x2: target.x, y2: target.y, label: edge.label || edge.relationType, sourceId: edge.sourceId, targetId: edge.targetId })
            }
          })
          setGraphEdges(edges)
        }
      }

    } catch (e) {
      console.error('KnowledgeBaseNew load error:', e)
    } finally {
      setLoading(false)
    }
  }

  /* ── RAG Chat ── */
  const handleSend = async () => {
    if (!chatInput.trim() || chatLoading) return
    const question = chatInput
    setChatMessages(prev => [...prev, { role: 'user', content: question }])
    setChatInput('')
    setChatLoading(true)
    try {
      const kbIds = selectedKbId ? [selectedKbId] : undefined
      const res = await post('/chat/debug', {
        content: question,
        systemPrompt: selectedKbId ? '你是一个工业设备故障诊断助手，请基于知识库内容回答问题。' : undefined,
        knowledgeBaseIds: kbIds,
        temperature: 0.7,
        maxTokens: 1024,
      }, { timeout: 120000 }) as any
      setChatMessages(prev => [...prev, {
        role: 'ai',
        content: res?.content || res?.message || '未获取到回复',
        sources: res?.sources || [],
      }])
    } catch {
      setChatMessages(prev => [...prev, {
        role: 'ai',
        content: 'AI服务暂时不可用，请稍后重试',
      }])
    } finally {
      setChatLoading(false)
    }
  }

  const handleQuickQ = (q: string) => {
    setChatInput(q)
    setChatMessages(prev => [...prev, { role: 'user', content: q }])
    setChatLoading(true)
    post('/chat/debug', {
      content: q,
      systemPrompt: selectedKbId ? '你是一个工业设备故障诊断助手，请基于知识库内容回答问题。' : undefined,
      knowledgeBaseIds: selectedKbId ? [selectedKbId] : undefined,
      temperature: 0.7,
      maxTokens: 1024,
    }, { timeout: 120000 }).then((res: any) => {
      setChatMessages(prev => [...prev, {
        role: 'ai',
        content: res?.content || res?.message || '未获取到回复',
        sources: res?.sources || [],
      }])
    }).catch(() => {
      setChatMessages(prev => [...prev, { role: 'ai', content: 'AI服务暂时不可用' }])
    }).finally(() => setChatLoading(false))
  }

  /* ── 新建知识库 ── */
  const handleCreateKnowledgeBase = async () => {
    if (!newKbName.trim()) {
      message.warning('请输入知识库名称')
      return
    }
    setCreateLoading(true)
    try {
      const res = await knowledgeApi.createKnowledgeBase({
        name: newKbName.trim(),
        description: newKbDesc.trim() || undefined,
        type: newKbType,
      }) as any
      const created = res?.data || res
      message.success('知识库创建成功')
      setCreateModalOpen(false)
      setNewKbName('')
      setNewKbDesc('')
      setNewKbType('document')
      // 刷新列表并选中新知识库
      await loadAllData()
      if (created?.id) {
        setSelectedKbId(created.id)
      }
    } catch (e: any) {
      message.error(e?.message || '创建失败')
    } finally {
      setCreateLoading(false)
    }
  }

  /* ── 上传 ── */
  const handleUpload = async () => {
    if (!selectedKbId) {
      message.warning('请先选择知识库')
      return
    }
    if (!uploadingFile) {
      message.warning('请先选择要上传的文件')
      return
    }
    setUploadSubmitting(true)
    try {
      await knowledgeApi.uploadDocument(selectedKbId, uploadingFile, (progress) => {
        setUploadProgress(progress)
      })
      message.success('文档上传成功，正在索引中...')
      setUploadModalOpen(false)
      setUploadingFile(null)
      setUploadProgress(0)
      loadDocuments(selectedKbId, 0, true)
    } catch (e: any) {
      message.error(e?.message || '上传失败，请重试')
    } finally {
      setUploadSubmitting(false)
    }
  }

  const docTypeIcon = (type: string) => {
    const ext = (type || '').toUpperCase()
    if (ext === 'PDF' || ext.endsWith('PDF')) return <FilePdfOutlined />
    if (ext === 'DOCX' || ext === 'DOC' || ext.endsWith('DOC')) return <FileTextOutlined />
    return <FileExcelOutlined />
  }

  const docTypeColor = (type: string) => {
    const ext = (type || '').toUpperCase()
    if (ext === 'PDF' || ext.endsWith('PDF')) return '#ff4d4f'
    if (ext === 'DOCX' || ext === 'DOC' || ext.endsWith('DOC')) return '#1677ff'
    return '#52c41a'
  }

  // 文档过滤（搜索 + 分类）
  const filteredDocuments = useMemo(() => {
    return documents.filter((doc: any) => {
      const matchSearch = !searchText ||
        (doc.fileName || doc.name || '').toLowerCase().includes(searchText.toLowerCase())
      const matchCategory = !categoryFilter ||
        (doc.category || doc.fileType || '').toLowerCase() === categoryFilter.toLowerCase()
      return matchSearch && matchCategory
    })
  }, [documents, searchText, categoryFilter])

  /* ── 关系查询 ── */
  const handleQuery = () => {
    if (!queryText.trim()) {
      setQueryResults(null)
      return
    }
    const keyword = queryText.trim().toLowerCase()
    const matchedNode = graphNodes.find(n => n.label.toLowerCase().includes(keyword)) || null
    if (!matchedNode) {
      setQueryResults({ node: null, related: [] })
      return
    }
    const related: { edgeLabel: string; node: GraphNodeDisplay; direction: 'out' | 'in' }[] = []
    graphEdges.forEach(edge => {
      if (edge.sourceId === matchedNode.id) {
        const target = graphNodes.find(n => n.id === edge.targetId)
        if (target) related.push({ edgeLabel: edge.label || '关联', node: target, direction: 'out' })
      }
      if (edge.targetId === matchedNode.id) {
        const source = graphNodes.find(n => n.id === edge.sourceId)
        if (source) related.push({ edgeLabel: edge.label || '关联', node: source, direction: 'in' })
      }
    })
    setQueryResults({ node: matchedNode, related })
  }

  return (
    <div className={styles.container}>
      {/* 页头 */}
      <div className={styles.pageHeader}>
        <div>
          <div className={styles.pageTitle}>知识库管理</div>
          <div className={styles.pageSub}>工业知识图谱 + RAG检索增强 · 经验数字化、知识可复用</div>
        </div>
        <div className={styles.pageActions}>
          <Button type="primary" icon={<PlusCircleOutlined />} onClick={() => setCreateModalOpen(true)}>新建知识库</Button>
          <Button icon={<UploadOutlined />} onClick={() => setUploadModalOpen(true)}>上传文档</Button>
          <Button icon={<ReloadOutlined />} onClick={loadAllData} loading={loading}>重新索引</Button>
        </div>
      </div>

      {loading ? (
        <div style={{ display: 'flex', justifyContent: 'center', padding: 100 }}><Spin size="large" /></div>
      ) : (
      <>
      {/* KPI */}
      <div className={styles.kpiRow}>
        {kpis.map((k, i) => (
          <div key={i} className={styles.kpiCard} style={{ borderLeft: `3px solid ${k.color}` }}>
            <div className={styles.kpiLabel}>{k.label}</div>
            <div className={styles.kpiValue} style={{ color: k.color }}>{k.value.toLocaleString()}<span className={styles.kpiUnit}>{k.unit}</span></div>
          </div>
        ))}
      </div>

      {/* 两列 */}
      <div className={styles.mainRow}>
        {/* 左列：知识图谱 + 文档库 */}
        <div className={styles.leftCol}>
          <Card className={styles.card} title="工业知识图谱" extra={
            <div style={{ display: 'flex', gap: 6 }}>
              <Button size="small" icon={<FullscreenOutlined />} onClick={() => setGraphFullscreenOpen(true)}>全屏图谱</Button>
              <Button size="small" icon={<SearchOutlined />} onClick={() => { setQueryModalOpen(true); setQueryText(''); setQueryResults(null) }}>关系查询</Button>
              <Button size="small" icon={<PlusCircleOutlined />} onClick={() => setAddNodeModalOpen(true)}>添加节点</Button>
              <Button size="small" icon={<PlusCircleOutlined />} onClick={() => setAddRelationModalOpen(true)}>添加关系</Button>
            </div>
          }>
            <div className={styles.graphContainer}>
              {graphNodes.length > 0 ? (
              <svg width="100%" height="320" viewBox="0 0 400 380">
                {/* 连线 */}
                {graphEdges.map((e, i) => (
                  <g key={i}>
                    <line x1={e.x1} y1={e.y1} x2={e.x2} y2={e.y2} stroke="#475569" strokeWidth="1.5" strokeDasharray="4" />
                    {e.label && <title>{e.label}</title>}
                  </g>
                ))}
                {/* 节点 */}
                {graphNodes.map(node => (
                  <g key={node.id}>
                    <circle cx={node.x} cy={node.y} r={16} fill={node.color} fillOpacity={0.15} stroke={node.color} strokeWidth={1.5} />
                    <text x={node.x} y={node.y} textAnchor="middle" dominantBaseline="central" fill={node.color} fontSize={graphNodes.length > 20 ? 8 : 9} fontWeight={500}>{node.label.length > (graphNodes.length > 20 ? 4 : 6) ? node.label.slice(0, graphNodes.length > 20 ? 4 : 6) + '…' : node.label}</text>
                    <title>{node.label} ({ENTITY_TYPE_LABEL[node.type] || node.type})</title>
                  </g>
                ))}
              </svg>
              ) : (
                <Empty description="暂无知识图谱数据" image={Empty.PRESENTED_IMAGE_SIMPLE} style={{ padding: 40 }} />
              )}
              <div className={styles.graphLegend}>
                {Object.entries(ENTITY_COLORS).map(([type, color]) => (
                  <span key={type} className={styles.legendItem}><span className={styles.dot} style={{ background: color }} />{ENTITY_TYPE_LABEL[type] || type}</span>
                ))}
              </div>
            </div>
          </Card>

          <Card className={styles.card} title="RAG知识文档库" extra={
            <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
              <Select size="small" style={{ width: 140 }} value={selectedKbId || undefined} onChange={setSelectedKbId} placeholder="选择知识库" options={knowledgeBases.map((kb: any) => ({ value: kb.id, label: kb.name }))} />
              <Tag color="blue">已索引 {indexedRate}</Tag>
            </div>
          }>
            <div className={styles.docToolbar}>
              <Input placeholder="搜索文档..." prefix={<SearchOutlined />} allowClear size="small" style={{ width: 200 }} value={searchText} onChange={e => setSearchText(e.target.value)} />
              <Select size="small" style={{ width: 120 }} value={categoryFilter} onChange={setCategoryFilter} placeholder="分类" allowClear options={[
                { value: 'manual', label: '设备手册' }, { value: 'diagnosis', label: '故障诊断' }, { value: 'sop', label: 'SOP' }, { value: 'standard', label: '工艺标准' },
              ]} />
            </div>
            {docsLoading && documents.length === 0 ? (
              <div style={{ textAlign: 'center', padding: 40 }}><Spin size="small" /> 加载文档中...</div>
            ) : filteredDocuments.length === 0 ? (
              <Empty description={documents.length === 0 ? '暂无文档' : '无匹配结果'} image={Empty.PRESENTED_IMAGE_SIMPLE} />
            ) : (
            <>
            <List size="small" dataSource={filteredDocuments} renderItem={(item: any) => (
              <List.Item extra={<Tag color={item.status === 'INDEXED' || item.status === 'indexed' ? 'green' : 'orange'} style={{ fontSize: 11 }}>{item.status === 'INDEXED' || item.status === 'indexed' ? '已索引' : '索引中'}</Tag>}>
                <List.Item.Meta
                  avatar={<Avatar size="small" style={{ background: docTypeColor(item.fileType || item.type || '') }}>{docTypeIcon(item.fileType || item.type || '')}</Avatar>}
                  title={<span style={{ fontSize: 13 }}>{item.fileName || item.name}</span>}
                  description={<span style={{ fontSize: 11, color: '#8c8c8c' }}>{item.category || ''}{item.pageCount ? ` · ${item.pageCount}页` : ''}{item.createdAt ? ` · ${item.createdAt.slice(0, 10)}` : ''}</span>}
                />
              </List.Item>
            )} />
            {hasMoreDocs && (
              <div style={{ textAlign: 'center', marginTop: 8 }}>
                <Button size="small" loading={docsLoading} onClick={() => loadDocuments(selectedKbId, docPage + 1)}>加载更多</Button>
              </div>
            )}
            </>
            )}
          </Card>
        </div>

        {/* 右列：AI问答 + 统计 */}
        <div className={styles.rightCol}>
          <Card className={styles.card} title={<span><RobotOutlined style={{ color: '#722ed1', marginRight: 6 }} />AI智能问答测试台</span>} extra={<Tag color="purple">RAG增强</Tag>}>
            <div className={styles.chatArea}>
              {chatMessages.length === 0 && (
                <div style={{ textAlign: 'center', padding: 20, color: '#8c8c8c' }}>输入问题开始对话</div>
              )}
              {chatMessages.map((msg, i) => (
                <div key={i} className={msg.role === 'user' ? styles.chatMsgUser : styles.chatMsgAi}>
                  {msg.role === 'ai' && <Avatar size={24} style={{ background: '#722ed1', flexShrink: 0 }}><RobotOutlined /></Avatar>}
                  <div className={msg.role === 'user' ? styles.chatBubbleUser : styles.chatBubbleAi}>
                    <div style={{ whiteSpace: 'pre-wrap', fontSize: 13, lineHeight: 1.6 }}>{msg.content}</div>
                    {msg.sources && msg.sources.length > 0 && (
                      <div style={{ marginTop: 4, fontSize: 11, color: '#8c8c8c' }}>
                        📖 来源：{msg.sources.map(s => s.title).join('、')}
                      </div>
                    )}
                  </div>
                </div>
              ))}
              {chatLoading && <div style={{ textAlign: 'center', padding: 8, color: '#8c8c8c' }}><Spin size="small" /> AI思考中...</div>}
            </div>
            <div className={styles.quickQuestions}>
              {hotSearchTags.map(q => (
                <Button key={q} size="small" type="dashed" onClick={() => handleQuickQ(q)}>{q}</Button>
              ))}
            </div>
            <Space.Compact style={{ width: '100%', marginTop: 8 }}>
              <Input placeholder="输入设备问题测试..." value={chatInput} onChange={e => setChatInput(e.target.value)} onPressEnter={handleSend} />
              <Button type="primary" icon={<SendOutlined />} onClick={handleSend} loading={chatLoading}>发送</Button>
            </Space.Compact>
          </Card>

          <Card className={styles.card} title="使用统计">
            <div className={styles.usageStats}>
              <div className={styles.usageStat}>
                <div className={styles.usageVal} style={{ color: '#52c41a' }}>{usageStats.satisfaction}%</div>
                <div className={styles.usageLabel}>满意度</div>
              </div>
              <div className={styles.usageStat}>
                <div className={styles.usageVal}>{usageStats.avgResponse}</div>
                <div className={styles.usageLabel}>平均响应</div>
              </div>
              <div className={styles.usageStat}>
                <div className={styles.usageVal} style={{ color: '#1677ff' }}>{usageStats.monthlyQa.toLocaleString()}</div>
                <div className={styles.usageLabel}>本月问答</div>
              </div>
            </div>
            {hotSearchTags.length > 0 && (
            <div style={{ marginTop: 12 }}>
              <div style={{ fontSize: 12, color: '#8c8c8c', marginBottom: 6 }}>高频搜索</div>
              <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                {hotSearchTags.map(t => (
                  <Tag key={t} color="blue" style={{ fontSize: 11 }}>{t}</Tag>
                ))}
              </div>
            </div>
            )}
          </Card>
        </div>
      </div>
      </>)}

      {/* 新建知识库弹窗 */}
      <Modal title="新建知识库" open={createModalOpen} onCancel={() => setCreateModalOpen(false)} onOk={handleCreateKnowledgeBase} okText="创建" confirmLoading={createLoading} width={480}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 16, padding: '8px 0' }}>
          <div>
            <div style={{ fontSize: 13, color: '#595959', marginBottom: 6 }}>知识库名称 <span style={{ color: '#ff4d4f' }}>*</span></div>
            <Input placeholder="如：设备故障诊断知识库" value={newKbName} onChange={e => setNewKbName(e.target.value)} maxLength={50} showCount />
          </div>
          <div>
            <div style={{ fontSize: 13, color: '#595959', marginBottom: 6 }}>知识库类型</div>
            <Select style={{ width: '100%' }} value={newKbType} onChange={setNewKbType} options={[
              { value: 'document', label: '文档库' },
              { value: 'qa', label: '问答库' },
              { value: 'web', label: '网页库' },
            ]} />
          </div>
          <div>
            <div style={{ fontSize: 13, color: '#595959', marginBottom: 6 }}>描述</div>
            <Input.TextArea placeholder="描述该知识库的用途..." value={newKbDesc} onChange={e => setNewKbDesc(e.target.value)} rows={3} maxLength={200} showCount />
          </div>
        </div>
      </Modal>

      {/* 上传文档弹窗 */}
      <Modal title="上传知识文档" open={uploadModalOpen} onCancel={() => { setUploadModalOpen(false); setUploadingFile(null); setUploadProgress(0) }} onOk={handleUpload} okText="开始上传" confirmLoading={uploadSubmitting} width={480}>
        <input
          ref={fileInputRef}
          type="file"
          accept=".pdf,.doc,.docx,.xls,.xlsx,.txt,.md,.csv"
          style={{ display: 'none' }}
          onChange={(e) => {
            const file = e.target.files?.[0]
            if (file) {
              if (file.size > 50 * 1024 * 1024) {
                message.warning('文件大小不能超过50MB')
                return
              }
              setUploadingFile(file)
            }
          }}
        />
        <div style={{ textAlign: 'center', padding: '20px 0' }}>
          <div
            style={{ border: `2px dashed ${uploadingFile ? '#1677ff' : '#d9d9d9'}`, borderRadius: 8, padding: 30, background: uploadingFile ? '#e6f4ff' : '#fafafa', cursor: 'pointer', transition: 'all 0.2s' }}
            onClick={() => fileInputRef.current?.click()}
          >
            <UploadOutlined style={{ fontSize: 32, color: uploadingFile ? '#1677ff' : '#bfbfbf' }} />
            <div style={{ marginTop: 8, fontSize: 13, color: '#8c8c8c' }}>
              {uploadingFile ? uploadingFile.name : '拖拽文件到此处或点击上传'}
            </div>
            <div style={{ fontSize: 12, color: '#bfbfbf', marginTop: 4 }}>支持 PDF / Word / Excel / TXT，单文件≤50MB</div>
          </div>
        </div>
        {uploadSubmitting && uploadProgress > 0 && (
          <div style={{ marginTop: 8 }}>
            <Progress percent={uploadProgress} size="small" status={uploadProgress < 100 ? 'active' : 'success'} />
          </div>
        )}
        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 16, marginTop: 16 }}>
          <div>
            <div style={{ fontSize: 13, color: '#595959', marginBottom: 6 }}>关联知识库</div>
            <Select style={{ width: '100%' }} value={selectedKbId || undefined} onChange={setSelectedKbId} options={knowledgeBases.map((kb: any) => ({ value: kb.id, label: kb.name }))} placeholder="选择知识库" />
          </div>
          <div>
            <div style={{ fontSize: 13, color: '#595959', marginBottom: 6 }}>文档分类</div>
            <Select style={{ width: '100%' }} options={[{ value: 'manual', label: '设备手册' }, { value: 'diagnosis', label: '故障诊断' }, { value: 'sop', label: 'SOP' }, { value: 'standard', label: '工艺标准' }]} />
          </div>
        </div>
      </Modal>

      {/* 全屏图谱弹窗 */}
      <Modal title="工业知识图谱 - 全屏" open={graphFullscreenOpen} onCancel={() => setGraphFullscreenOpen(false)} footer={null} width={900}>
        <div className={styles.graphContainer}>
          {graphNodes.length > 0 ? (
          <svg width="100%" height="500" viewBox="0 0 800 560">
            {graphEdges.map((e, i) => (
              <g key={i}>
                <line x1={e.x1 * 2} y1={e.y1 * 1.5} x2={e.x2 * 2} y2={e.y2 * 1.5} stroke="#475569" strokeWidth="1.5" strokeDasharray="4" />
                {e.label && <title>{e.label}</title>}
              </g>
            ))}
            {graphNodes.map(node => (
              <g key={node.id}>
                <circle cx={node.x * 2} cy={node.y * 1.5} r={24} fill={node.color} fillOpacity={0.15} stroke={node.color} strokeWidth={1.5} />
                <text x={node.x * 2} y={node.y * 1.5} textAnchor="middle" dominantBaseline="central" fill={node.color} fontSize={11} fontWeight={500}>{node.label}</text>
                <title>{node.label} ({ENTITY_TYPE_LABEL[node.type] || node.type})</title>
              </g>
            ))}
          </svg>
          ) : (
            <Empty description="暂无知识图谱数据" image={Empty.PRESENTED_IMAGE_SIMPLE} style={{ padding: 60 }} />
          )}
        </div>
      </Modal>

      {/* 关系查询弹窗 */}
      <Modal title="关系查询" open={queryModalOpen} onCancel={() => setQueryModalOpen(false)} footer={null} width={520}>
        <Space.Compact style={{ width: '100%', marginBottom: 16 }}>
          <Input placeholder="输入实体名称查询..." value={queryText} onChange={e => setQueryText(e.target.value)} onPressEnter={handleQuery} />
          <Button type="primary" icon={<SearchOutlined />} onClick={handleQuery}>查询</Button>
        </Space.Compact>
        {queryResults && (
          <div>
            {queryResults.node ? (
              <>
                <div style={{ marginBottom: 12, padding: 12, background: '#f6ffed', borderRadius: 6, border: '1px solid #b7eb8f' }}>
                  <div style={{ fontWeight: 600, color: '#52c41a', fontSize: 14 }}>
                    {queryResults.node.label}
                    <Tag color={queryResults.node.color} style={{ marginLeft: 8, fontSize: 11 }}>{ENTITY_TYPE_LABEL[queryResults.node.type] || queryResults.node.type}</Tag>
                  </div>
                </div>
                {queryResults.related.length > 0 ? (
                  <List size="small" header={<div style={{ fontWeight: 500 }}>关联关系（{queryResults.related.length}条）</div>} dataSource={queryResults.related} renderItem={(item, idx) => (
                    <List.Item key={idx}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: 13 }}>
                        <Tag color={item.direction === 'out' ? 'blue' : 'purple'} style={{ fontSize: 11 }}>{item.direction === 'out' ? '出边' : '入边'}</Tag>
                        <span style={{ color: '#595959' }}>{item.edgeLabel}</span>
                        <span style={{ fontWeight: 500 }}>{item.node.label}</span>
                        <Tag color={item.node.color} style={{ fontSize: 11 }}>{ENTITY_TYPE_LABEL[item.node.type] || item.node.type}</Tag>
                      </div>
                    </List.Item>
                  )} />
                ) : (
                  <Empty description="该实体暂无关联关系" image={Empty.PRESENTED_IMAGE_SIMPLE} />
                )}
              </>
            ) : (
              <Empty description="未找到匹配的实体" image={Empty.PRESENTED_IMAGE_SIMPLE} />
            )}
          </div>
        )}
      </Modal>

      {/* 添加节点弹窗 */}
      <Modal title="添加知识节点" open={addNodeModalOpen} onCancel={() => setAddNodeModalOpen(false)} onOk={async () => {
        if (!newNodeName.trim()) {
          message.warning('请输入实体名称')
          return
        }
        setAddNodeLoading(true)
        try {
          await knowledgeGraphApi.createNode({
            name: newNodeName.trim(),
            entityType: newNodeType,
            description: newNodeDesc.trim() || undefined,
          })
          message.success('节点添加成功')
          setAddNodeModalOpen(false)
          setNewNodeName('')
          setNewNodeType('EQUIPMENT')
          setNewNodeDesc('')
          loadAllData()
        } catch (e: any) {
          message.error(e?.message || '添加失败')
        } finally {
          setAddNodeLoading(false)
        }
      }} okText="添加" confirmLoading={addNodeLoading} width={480}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 16, padding: '8px 0' }}>
          <div>
            <div style={{ fontSize: 13, color: '#595959', marginBottom: 6 }}>实体名称 <span style={{ color: '#ff4d4f' }}>*</span></div>
            <Input placeholder="如：数控机床A" value={newNodeName} onChange={e => setNewNodeName(e.target.value)} maxLength={50} showCount />
          </div>
          <div>
            <div style={{ fontSize: 13, color: '#595959', marginBottom: 6 }}>实体类型</div>
            <Select style={{ width: '100%' }} value={newNodeType} onChange={setNewNodeType} options={[
              { value: 'EQUIPMENT', label: '设备' },
              { value: 'FAULT', label: '故障' },
              { value: 'SYMPTOM', label: '症状' },
              { value: 'CAUSE', label: '原因' },
              { value: 'SOLUTION', label: '解决方案' },
              { value: 'PART', label: '备件' },
              { value: 'PERSON', label: '人员' },
              { value: 'KNOWLEDGE', label: '知识' },
            ]} />
          </div>
          <div>
            <div style={{ fontSize: 13, color: '#595959', marginBottom: 6 }}>描述</div>
            <Input.TextArea placeholder="描述该实体的详细信息..." value={newNodeDesc} onChange={e => setNewNodeDesc(e.target.value)} rows={3} maxLength={200} showCount />
          </div>
        </div>
      </Modal>

      {/* 添加关系弹窗 */}
      <Modal title="添加知识关系" open={addRelationModalOpen} onCancel={() => setAddRelationModalOpen(false)} onOk={async () => {
        if (!relSourceId || !relTargetId) {
          message.warning('请选择源实体和目标实体')
          return
        }
        if (relSourceId === relTargetId) {
          message.warning('源实体和目标实体不能相同')
          return
        }
        setAddRelLoading(true)
        try {
          await knowledgeGraphApi.createEdge({
            sourceId: relSourceId,
            targetId: relTargetId,
            relationType: relType.toUpperCase(),
            label: relLabel.trim() || undefined,
          })
          message.success('关系添加成功')
          setAddRelationModalOpen(false)
          setRelSourceId('')
          setRelTargetId('')
          setRelType('causes')
          setRelLabel('')
          loadAllData()
        } catch (e: any) {
          message.error(e?.message || '添加失败')
        } finally {
          setAddRelLoading(false)
        }
      }} okText="添加" confirmLoading={addRelLoading} width={480}>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
          <div>
            <div style={{ fontSize: 13, color: '#595959', marginBottom: 6 }}>源实体 <span style={{ color: '#ff4d4f' }}>*</span></div>
            <Select style={{ width: '100%' }} value={relSourceId || undefined} onChange={setRelSourceId} placeholder="选择源实体" options={graphNodes.map(n => ({ value: n.id, label: `${n.label} (${ENTITY_TYPE_LABEL[n.type] || n.type})` }))} />
          </div>
          <div>
            <div style={{ fontSize: 13, color: '#595959', marginBottom: 6 }}>目标实体 <span style={{ color: '#ff4d4f' }}>*</span></div>
            <Select style={{ width: '100%' }} value={relTargetId || undefined} onChange={setRelTargetId} placeholder="选择目标实体" options={graphNodes.map(n => ({ value: n.id, label: `${n.label} (${ENTITY_TYPE_LABEL[n.type] || n.type})` }))} />
          </div>
          <div>
            <div style={{ fontSize: 13, color: '#595959', marginBottom: 6 }}>关系类型</div>
            <Select style={{ width: '100%' }} value={relType} onChange={setRelType} options={[
              { value: 'causes', label: '导致 (CAUSES)' },
              { value: 'related', label: '相关 (RELATED_TO)' },
              { value: 'fixes', label: '修复 (SOLVES)' },
              { value: 'requires', label: '需要 (REQUIRES)' },
              { value: 'detected_by', label: '检测到 (DETECTED_BY)' },
              { value: 'has_fault', label: '发生故障 (HAS_FAULT)' },
            ]} />
          </div>
          <div>
            <div style={{ fontSize: 13, color: '#595959', marginBottom: 6 }}>关系标签（可选）</div>
            <Input placeholder="如：主轴磨损导致振动" value={relLabel} onChange={e => setRelLabel(e.target.value)} maxLength={50} />
          </div>
        </div>
      </Modal>
    </div>
  )
}

export default KnowledgeBaseNew
