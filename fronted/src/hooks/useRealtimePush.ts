import { useEffect, useCallback, useState } from 'react';
import realtimeWebSocket from '../services/websocket';

interface AlertData {
  id: string;
  alertType: string;
  equipment: string;
  message: string;
  timestamp: string;
}

interface WorkOrderData {
  id: string;
  status: string;
  title: string;
  timestamp: string;
}

interface DiagnosisData {
  faultCaseId: string;
  diagnosis: string;
  confidence: number;
  timestamp: string;
}

/**
 * WebSocket实时推送Hook
 */
export const useRealtimePush = (workspaceId: string | null) => {
  const [alerts, setAlerts] = useState<AlertData[]>([]);
  const [workOrderUpdates, setWorkOrderUpdates] = useState<WorkOrderData[]>([]);
  const [diagnosisResults, setDiagnosisResults] = useState<DiagnosisData[]>([]);
  const [connected, setConnected] = useState(false);

  // 处理告警
  const handleAlert = useCallback((data: AlertData) => {
    setAlerts(prev => [data, ...prev].slice(0, 10)); // 保留最近10条
  }, []);

  // 处理工单状态变更
  const handleWorkOrderStatus = useCallback((data: WorkOrderData) => {
    setWorkOrderUpdates(prev => [data, ...prev].slice(0, 10));
  }, []);

  // 处理诊断结果
  const handleDiagnosisResult = useCallback((data: DiagnosisData) => {
    setDiagnosisResults(prev => [data, ...prev].slice(0, 10));
  }, []);

  useEffect(() => {
    if (!workspaceId) return;

    // 连接WebSocket
    realtimeWebSocket.connect(workspaceId);

    // 订阅消息
    const unsubAlert = realtimeWebSocket.on('alert', handleAlert);
    const unsubWorkOrder = realtimeWebSocket.on('workorder_status', handleWorkOrderStatus);
    const unsubDiagnosis = realtimeWebSocket.on('diagnosis_result', handleDiagnosisResult);
    const unsubSubscribed = realtimeWebSocket.on('subscribed', () => setConnected(true));

    return () => {
      unsubAlert();
      unsubWorkOrder();
      unsubDiagnosis();
      unsubSubscribed();
    };
  }, [workspaceId, handleAlert, handleWorkOrderStatus, handleDiagnosisResult]);

  // 清除告警
  const clearAlerts = useCallback(() => {
    setAlerts([]);
  }, []);

  // 清除工单更新
  const clearWorkOrderUpdates = useCallback(() => {
    setWorkOrderUpdates([]);
  }, []);

  return {
    alerts,
    workOrderUpdates,
    diagnosisResults,
    connected,
    clearAlerts,
    clearWorkOrderUpdates,
  };
};

export default useRealtimePush;
