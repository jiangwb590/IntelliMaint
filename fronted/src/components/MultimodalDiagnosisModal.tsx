import React, { useState, useRef, useEffect } from 'react';
import { Modal, Upload, Button, message, Input, Progress, Card, Tag, List, Avatar } from 'antd';
import {
  CameraOutlined,
  AudioOutlined,
  FileImageOutlined,
  SoundOutlined,
  LoadingOutlined,
  CheckCircleOutlined,
  AlertOutlined,
  ToolOutlined,
} from '@ant-design/icons';
import type { UploadFile } from 'antd/es/upload/interface';
import multimodalDiagnosisApi, { DiagnosisResult } from '../services/multimodalDiagnosisApi';
import styles from './MultimodalDiagnosisModal.module.css';

interface Props {
  visible: boolean;
  onClose: () => void;
  equipmentId?: string;
  equipmentName?: string;
  defaultType?: 'image' | 'audio';
  onDiagnosisComplete?: (result: DiagnosisResult) => void;
}

const MultimodalDiagnosisModal: React.FC<Props> = ({
  visible,
  onClose,
  equipmentId,
  equipmentName,
  defaultType = 'image',
  onDiagnosisComplete,
}) => {
  const [diagnosisType, setDiagnosisType] = useState<'image' | 'audio'>(defaultType);
  const [fileList, setFileList] = useState<UploadFile[]>([]);
  const [description, setDescription] = useState('');
  const [loading, setLoading] = useState(false);
  const [result, setResult] = useState<DiagnosisResult | null>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);

  // 监听 defaultType 变化
  useEffect(() => {
    if (visible) {
      setDiagnosisType(defaultType);
    }
  }, [visible, defaultType]);

  const handleDiagnose = async () => {
    if (fileList.length === 0) {
      message.warning('请先上传文件');
      return;
    }

    setLoading(true);
    try {
      // 获取文件对象
      const uploadFile = fileList[0];
      const file = uploadFile.originFileObj || (uploadFile as any);
      
      if (!file || !(file instanceof File)) {
        message.error('文件获取失败，请重新选择');
        setLoading(false);
        return;
      }

      let diagnosisResult: DiagnosisResult;

      if (diagnosisType === 'image') {
        diagnosisResult = await multimodalDiagnosisApi.diagnoseImage(file as File, equipmentId, description);
      } else {
        diagnosisResult = await multimodalDiagnosisApi.diagnoseAudio(file as File, equipmentId);
      }

      setResult(diagnosisResult);
      onDiagnosisComplete?.(diagnosisResult);
      message.success('诊断完成');
    } catch (error) {
      console.error('诊断失败:', error);
      message.error('诊断失败，请重试');
    } finally {
      setLoading(false);
    }
  };

  const handleClose = () => {
    setFileList([]);
    setDescription('');
    setResult(null);
    onClose();
  };

  const getConfidenceColor = (confidence: number) => {
    if (confidence >= 0.8) return '#10b981';
    if (confidence >= 0.6) return '#f59e0b';
    return '#ef4444';
  };

  return (
    <Modal
      title="多模态故障诊断"
      open={visible}
      onCancel={handleClose}
      width={800}
      footer={null}
      className={styles.modal}
    >
      {!result ? (
        <>
          {/* 诊断类型选择 */}
          <div className={styles.typeSelector}>
            <div
              className={`${styles.typeCard} ${diagnosisType === 'image' ? styles.active : ''}`}
              onClick={() => setDiagnosisType('image')}
            >
              <CameraOutlined className={styles.typeIcon} />
              <div className={styles.typeTitle}>图片诊断</div>
              <div className={styles.typeDesc}>上传故障图片，AI自动分析</div>
            </div>
            <div
              className={`${styles.typeCard} ${diagnosisType === 'audio' ? styles.active : ''}`}
              onClick={() => setDiagnosisType('audio')}
            >
              <AudioOutlined className={styles.typeIcon} />
              <div className={styles.typeTitle}>语音诊断</div>
              <div className={styles.typeDesc}>录音描述故障，AI智能识别</div>
            </div>
          </div>

          {/* 文件上传 */}
          <div className={styles.uploadSection}>
            <Upload
              fileList={fileList}
              beforeUpload={(file, fileList) => {
                // 正确保存文件对象
                const uploadFile = file as unknown as UploadFile;
                uploadFile.originFileObj = file;
                setFileList([uploadFile]);
                return false;
              }}
              onRemove={() => setFileList([])}
              maxCount={1}
              accept={diagnosisType === 'image' ? 'image/*' : 'audio/*'}
            >
              <Button icon={diagnosisType === 'image' ? <FileImageOutlined /> : <SoundOutlined />}>
                选择{diagnosisType === 'image' ? '图片' : '音频'}文件
              </Button>
            </Upload>
          </div>

          {/* 故障描述 */}
          {diagnosisType === 'image' && (
            <div className={styles.descriptionSection}>
              <Input.TextArea
                placeholder="请描述故障现象（可选）"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                rows={3}
              />
            </div>
          )}

          {/* 提交按钮 */}
          <div className={styles.submitSection}>
            <Button onClick={handleClose}>取消</Button>
            <Button
              type="primary"
              loading={loading}
              onClick={handleDiagnose}
              disabled={fileList.length === 0}
            >
              开始诊断
            </Button>
          </div>
        </>
      ) : (
        /* 诊断结果 */
        <div className={styles.resultSection}>
          {/* 置信度 */}
          <div className={styles.confidenceBar}>
            <span>诊断置信度</span>
            <Progress
              percent={Math.round(result.confidence * 100)}
              strokeColor={getConfidenceColor(result.confidence)}
              style={{ width: 200 }}
            />
          </div>

          {/* 故障类型 */}
          <Card size="small" className={styles.resultCard}>
            <div className={styles.resultTitle}>
              <AlertOutlined /> 故障类型
            </div>
            <Tag color="blue">{result.faultType}</Tag>
            <div className={styles.resultDesc}>{result.faultDescription}</div>
          </Card>

          {/* 可能原因 */}
          <Card size="small" className={styles.resultCard}>
            <div className={styles.resultTitle}>
              <ToolOutlined /> 可能原因
            </div>
            <List
              dataSource={result.possibleCauses}
              renderItem={(cause) => (
                <List.Item>
                  <div className={styles.causeItem}>
                    <span className={styles.causeName}>{cause.cause}</span>
                    <Progress
                      percent={Math.round(cause.probability * 100)}
                      size="small"
                      style={{ width: 100 }}
                    />
                  </div>
                  <div className={styles.causeExplanation}>{cause.explanation}</div>
                </List.Item>
              )}
            />
          </Card>

          {/* 推荐解决方案 */}
          <Card size="small" className={styles.resultCard}>
            <div className={styles.resultTitle}>
              <CheckCircleOutlined /> 推荐解决方案
            </div>
            <List
              dataSource={result.recommendedSolutions}
              renderItem={(solution) => (
                <List.Item>
                  <div className={styles.solutionItem}>
                    <div className={styles.solutionName}>{solution.solution}</div>
                    <div className={styles.solutionMeta}>
                      <span>难度：{solution.difficulty}</span>
                      <span>预计时间：{solution.estimatedTime}分钟</span>
                    </div>
                  </div>
                </List.Item>
              )}
            />
          </Card>

          {/* AI建议 */}
          <div className={styles.aiSuggestion}>
            <div className={styles.aiSuggestionTitle}>💡 AI建议</div>
            <div>{result.aiSuggestion}</div>
          </div>

          {/* 操作按钮 */}
          <div className={styles.resultActions}>
            <Button onClick={() => setResult(null)}>重新诊断</Button>
            <Button type="primary" onClick={handleClose}>完成</Button>
          </div>
        </div>
      )}
    </Modal>
  );
};

export default MultimodalDiagnosisModal;
