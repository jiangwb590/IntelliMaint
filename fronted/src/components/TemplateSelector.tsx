import React, { useState } from 'react'
import { Modal, Card, Row, Col, Typography, Tag, Input, Tabs, Empty, Tooltip } from 'antd'
import {
  CustomerServiceOutlined,
  FileTextOutlined,
  CodeOutlined,
  TranslationOutlined,
  BulbOutlined,
  TeamOutlined,
  ShopOutlined,
  MedicineBoxOutlined,
  ReadOutlined,
  ToolOutlined,
  StarOutlined,
  CheckOutlined,
} from '@ant-design/icons'
import styles from './TemplateSelector.module.css'
import { APP_TEMPLATES, TEMPLATE_CATEGORIES, AppTemplate } from '@/config/appTemplates'

const { Title, Text, Paragraph } = Typography
const { Search } = Input
const { TabPane } = Tabs

interface TemplateSelectorProps {
  visible: boolean
  onSelect: (template: AppTemplate) => void
  onCancel: () => void
}

// 图标映射
const iconMap: Record<string, React.ReactNode> = {
  CustomerServiceOutlined: <CustomerServiceOutlined />,
  FileTextOutlined: <FileTextOutlined />,
  CodeOutlined: <CodeOutlined />,
  TranslationOutlined: <TranslationOutlined />,
  BulbOutlined: <BulbOutlined />,
  TeamOutlined: <TeamOutlined />,
  ShopOutlined: <ShopOutlined />,
  MedicineBoxOutlined: <MedicineBoxOutlined />,
  ReadOutlined: <ReadOutlined />,
  ToolOutlined: <ToolOutlined />,
}

const TemplateSelector: React.FC<TemplateSelectorProps> = ({
  visible,
  onSelect,
  onCancel,
}) => {
  const [searchText, setSearchText] = useState('')
  const [selectedCategory, setSelectedCategory] = useState('all')
  const [selectedTemplate, setSelectedTemplate] = useState<AppTemplate | null>(null)

  // 过滤模板
  const filteredTemplates = APP_TEMPLATES.filter((template) => {
    // 搜索过滤
    if (searchText) {
      const search = searchText.toLowerCase()
      const matchName = template.name.toLowerCase().includes(search)
      const matchNameEn = template.nameEn.toLowerCase().includes(search)
      const matchDesc = template.description.toLowerCase().includes(search)
      const matchTags = template.tags.some((tag) => tag.toLowerCase().includes(search))
      if (!matchName && !matchNameEn && !matchDesc && !matchTags) {
        return false
      }
    }

    // 分类过滤
    if (selectedCategory !== 'all' && template.category !== selectedCategory) {
      return false
    }

    return true
  })

  // 难度标签颜色
  const getDifficultyColor = (difficulty: string) => {
    switch (difficulty) {
      case 'beginner':
        return 'green'
      case 'intermediate':
        return 'orange'
      case 'advanced':
        return 'red'
      default:
        return 'default'
    }
  }

  // 难度中文
  const getDifficultyText = (difficulty: string) => {
    switch (difficulty) {
      case 'beginner':
        return '入门'
      case 'intermediate':
        return '进阶'
      case 'advanced':
        return '高级'
      default:
        return difficulty
    }
  }

  const handleSelect = (template: AppTemplate) => {
    setSelectedTemplate(template)
  }

  const handleConfirm = () => {
    if (selectedTemplate) {
      onSelect(selectedTemplate)
      setSelectedTemplate(null)
      setSearchText('')
      setSelectedCategory('all')
    }
  }

  const handleCancel = () => {
    setSelectedTemplate(null)
    setSearchText('')
    setSelectedCategory('all')
    onCancel()
  }

  return (
    <Modal
      title={
        <div className={styles.modalTitle}>
          <span>选择模板</span>
          <Text type="secondary">从模板快速创建您的 AI 应用</Text>
        </div>
      }
      open={visible}
      onCancel={handleCancel}
      onOk={handleConfirm}
      okText="使用此模板"
      okButtonProps={{ disabled: !selectedTemplate }}
      width={900}
      className={styles.templateModal}
    >
      <div className={styles.templateContent}>
        {/* 搜索栏 */}
        <Search
          placeholder="搜索模板..."
          value={searchText}
          onChange={(e) => setSearchText(e.target.value)}
          className={styles.searchInput}
          allowClear
        />

        {/* 分类标签 */}
        <Tabs
          activeKey={selectedCategory}
          onChange={setSelectedCategory}
          className={styles.categoryTabs}
        >
          {TEMPLATE_CATEGORIES.map((cat) => (
            <TabPane tab={cat.name} key={cat.key} />
          ))}
        </Tabs>

        {/* 模板列表 */}
        {filteredTemplates.length > 0 ? (
          <Row gutter={[16, 16]} className={styles.templateList}>
            {filteredTemplates.map((template) => (
              <Col xs={24} sm={12} lg={8} key={template.id}>
                <Card
                  hoverable
                  className={`${styles.templateCard} ${
                    selectedTemplate?.id === template.id ? styles.selected : ''
                  }`}
                  onClick={() => handleSelect(template)}
                >
                  <div className={styles.cardHeader}>
                    <div
                      className={styles.templateIcon}
                      style={{ background: template.color }}
                    >
                      {(template.icon as any)?.type?.name ? (iconMap[(template.icon as any).type.name] || <FileTextOutlined />) : (
                        <FileTextOutlined />
                      )}
                    </div>
                    {template.recommended && (
                      <Tag color="gold" icon={<StarOutlined />}>
                        推荐
                      </Tag>
                    )}
                  </div>

                  <Title level={5} className={styles.templateName}>
                    {template.name}
                  </Title>
                  <Text type="secondary" className={styles.templateNameEn}>
                    {template.nameEn}
                  </Text>
                  <Paragraph
                    className={styles.templateDesc}
                    ellipsis={{ rows: 2, tooltip: template.description }}
                  >
                    {template.description}
                  </Paragraph>

                  <div className={styles.templateTags}>
                    {template.tags.slice(0, 3).map((tag) => (
                      <Tag key={tag} className={styles.tag}>
                        {tag}
                      </Tag>
                    ))}
                  </div>

                  <div className={styles.templateFooter}>
                    <Tag color={getDifficultyColor(template.difficulty)}>
                      {getDifficultyText(template.difficulty)}
                    </Tag>
                    {selectedTemplate?.id === template.id && (
                      <CheckOutlined className={styles.selectedIcon} />
                    )}
                  </div>
                </Card>
              </Col>
            ))}
          </Row>
        ) : (
          <Empty description="未找到匹配的模板" className={styles.empty} />
        )}

        {/* 选中模板详情 */}
        {selectedTemplate && (
          <div className={styles.templateDetail}>
            <Title level={5}>模板功能</Title>
            <ul className={styles.featureList}>
              {selectedTemplate.features.map((feature, index) => (
                <li key={index}>{feature}</li>
              ))}
            </ul>
            <Title level={5}>适用场景</Title>
            <div className={styles.useCases}>
              {selectedTemplate.useCases.map((useCase, index) => (
                <Tag key={index}>{useCase}</Tag>
              ))}
            </div>
          </div>
        )}
      </div>
    </Modal>
  )
}

export default TemplateSelector
