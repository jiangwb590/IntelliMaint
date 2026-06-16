/**
 * WebSocket实时推送服务
 * 用于接收告警、工单状态变更等实时消息
 */

type MessageHandler = (data: any) => void;

interface WebSocketMessage {
  type: 'alert' | 'workorder_status' | 'diagnosis_result' | 'dispatch' | 'subscribed';
  data?: any;
}

class RealtimeWebSocket {
  private ws: WebSocket | null = null;
  private workspaceId: string | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private handlers: Map<string, Set<MessageHandler>> = new Map();
  private isConnected: boolean = false;

  /**
   * 连接WebSocket
   */
  connect(workspaceId: string) {
    if (this.ws && this.isConnected) {
      return;
    }

    this.workspaceId = workspaceId;
    const wsUrl = `${window.location.protocol === 'https:' ? 'wss:' : 'ws:'}//${window.location.host}/ws/realtime`;
    
    try {
      this.ws = new WebSocket(wsUrl);

      this.ws.onopen = () => {
        console.log('[WebSocket] 连接成功');
        this.isConnected = true;
        
        // 订阅工作空间
        this.send({
          action: 'subscribe',
          workspaceId: workspaceId
        });
      };

      this.ws.onmessage = (event) => {
        try {
          const message: WebSocketMessage = JSON.parse(event.data);
          this.handleMessage(message);
        } catch (e) {
          console.error('[WebSocket] 解析消息失败', e);
        }
      };

      this.ws.onclose = (event) => {
        console.log('[WebSocket] 连接关闭', event.code, event.reason);
        this.isConnected = false;
        this.scheduleReconnect();
      };

      this.ws.onerror = (error) => {
        console.error('[WebSocket] 连接错误', error);
        this.isConnected = false;
      };
    } catch (e) {
      console.error('[WebSocket] 创建连接失败', e);
      this.scheduleReconnect();
    }
  }

  /**
   * 断开连接
   */
  disconnect() {
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
    if (this.ws) {
      this.ws.close();
      this.ws = null;
    }
    this.isConnected = false;
  }

  /**
   * 订阅消息类型
   */
  on(type: string, handler: MessageHandler) {
    if (!this.handlers.has(type)) {
      this.handlers.set(type, new Set());
    }
    this.handlers.get(type)!.add(handler);
    
    // 返回取消订阅函数
    return () => {
      this.handlers.get(type)?.delete(handler);
    };
  }

  /**
   * 发送消息
   */
  private send(data: any) {
    if (this.ws && this.isConnected) {
      this.ws.send(JSON.stringify(data));
    }
  }

  /**
   * 处理收到的消息
   */
  private handleMessage(message: WebSocketMessage) {
    const handlers = this.handlers.get(message.type);
    if (handlers) {
      handlers.forEach(handler => handler(message.data));
    }
    
    // 也触发通用消息处理器
    const allHandlers = this.handlers.get('*');
    if (allHandlers) {
      allHandlers.forEach(handler => handler(message));
    }
  }

  /**
   * 安排重连
   */
  private scheduleReconnect() {
    if (this.reconnectTimer) return;
    
    this.reconnectTimer = setTimeout(() => {
      this.reconnectTimer = null;
      if (this.workspaceId) {
        if (import.meta.env.DEV) console.log('[WebSocket] 尝试重连...');
        this.connect(this.workspaceId);
      }
    }, 5000);
  }
}

// 单例
export const realtimeWebSocket = new RealtimeWebSocket();

export default realtimeWebSocket;
