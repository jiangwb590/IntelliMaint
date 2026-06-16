import React, { useState, useEffect } from 'react';
import { Input, Checkbox, Button, Space, Tooltip } from 'antd';
import { EditOutlined, SaveOutlined, CloseOutlined } from '@ant-design/icons';
import { FiveWhyNodeData } from '../services/rcaApi';
import styles from './FiveWhyChain.module.css';

interface Props {
  chain: FiveWhyNodeData[];
  editable?: boolean;
  onSave?: (chain: FiveWhyNodeData[]) => void;
}

const FiveWhyChain: React.FC<Props> = ({ chain, editable = false, onSave }) => {
  const [editing, setEditing] = useState(false);
  const [editChain, setEditChain] = useState<FiveWhyNodeData[]>([]);

  useEffect(() => {
    if (editing) {
      setEditChain(chain.map(item => ({ ...item })));
    }
  }, [editing, chain]);

  if (!chain || chain.length === 0) {
    return <div style={{ textAlign: 'center', color: '#9ca3af', padding: 40 }}>暂无5-Why分析数据</div>;
  }

  const handleFieldChange = (index: number, field: keyof FiveWhyNodeData, value: string | boolean) => {
    const updated = [...editChain];
    updated[index] = { ...updated[index], [field]: value };
    // 如果标记为根因，清除其他层级的根因标记
    if (field === 'isRootCause' && value === true) {
      updated.forEach((item, i) => {
        if (i !== index) updated[i] = { ...updated[i], isRootCause: false };
      });
    }
    setEditChain(updated);
  };

  const handleSave = () => {
    if (onSave) {
      onSave(editChain);
    }
    setEditing(false);
  };

  const handleCancel = () => {
    setEditing(false);
  };

  return (
    <div className={styles.container}>
      {/* 工具栏 */}
      {editable && !editing && (
        <div className={styles.toolbar}>
          <Button
            size="small"
            type="link"
            icon={<EditOutlined />}
            onClick={() => setEditing(true)}
          >
            编辑5-Why链
          </Button>
        </div>
      )}
      {editing && (
        <div className={styles.toolbar}>
          <Space>
            <Button size="small" type="primary" icon={<SaveOutlined />} onClick={handleSave}>
              保存
            </Button>
            <Button size="small" icon={<CloseOutlined />} onClick={handleCancel}>
              取消
            </Button>
          </Space>
        </div>
      )}

      <div className={styles.chain}>
        {(editing ? editChain : chain).map((item, index) => {
          const isRoot = item.isRootCause;
          const isLast = index === (editing ? editChain : chain).length - 1;

          return (
            <div key={index} className={styles.whyItem}>
              <div className={styles.line}>
                <Tooltip title={isRoot ? '根因层级' : `第${item.whyLevel}层`}>
                  <div className={`${styles.dot} ${isRoot ? styles.dotRootCause : ''}`}>
                    {item.whyLevel}
                  </div>
                </Tooltip>
                {!isLast && <div className={styles.connector} />}
              </div>
              <div className={styles.content}>
                {editing ? (
                  <div className={styles.editForm}>
                    <div className={styles.editQuestionRow}>
                      <span className={styles.editLabel}>问题:</span>
                      <Input
                        size="small"
                        value={item.question}
                        onChange={(e) => handleFieldChange(index, 'question', e.target.value)}
                        placeholder="为什么...？"
                      />
                    </div>
                    <div className={styles.editRow}>
                      <span className={styles.editLabel}>回答:</span>
                      <Input.TextArea
                        size="small"
                        autoSize={{ minRows: 1, maxRows: 3 }}
                        value={item.answer}
                        onChange={(e) => handleFieldChange(index, 'answer', e.target.value)}
                        placeholder="原因分析..."
                      />
                    </div>
                    <div className={styles.editRow}>
                      <span className={styles.editLabel}>证据:</span>
                      <Input
                        size="small"
                        value={item.evidence || ''}
                        onChange={(e) => handleFieldChange(index, 'evidence', e.target.value)}
                        placeholder="支持证据..."
                      />
                    </div>
                    <div className={styles.editFooter}>
                      <Checkbox
                        checked={item.isRootCause}
                        onChange={(e) => handleFieldChange(index, 'isRootCause', e.target.checked)}
                      >
                        标记为根因
                      </Checkbox>
                      {item.isRootCause && (
                        <Input
                          size="small"
                          className={styles.correctiveInput}
                          value={item.correctiveAction || ''}
                          onChange={(e) => handleFieldChange(index, 'correctiveAction', e.target.value)}
                          placeholder="纠正措施..."
                          addonBefore="纠正"
                        />
                      )}
                    </div>
                  </div>
                ) : (
                  <>
                    <div className={styles.question}>
                      {item.question}
                      {isRoot && <span className={styles.rootCauseTag}>根因</span>}
                    </div>
                    {item.answer && (
                      <div className={styles.answer}>{item.answer}</div>
                    )}
                    {item.evidence && (
                      <div className={styles.evidence}>证据: {item.evidence}</div>
                    )}
                    {item.correctiveAction && (
                      <div className={styles.action}>纠正: {item.correctiveAction}</div>
                    )}
                  </>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};

export default FiveWhyChain;
