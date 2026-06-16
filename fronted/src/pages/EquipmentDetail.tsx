import React, { useEffect, useState } from 'react';
import { Tabs, Card, Descriptions, Button, List, Modal, Form, Input, message } from 'antd';
import { useParams, useNavigate, useLocation } from 'react-router-dom';
import axios from '../services/api';
import SensorDataPanel from '@/components/SensorDataPanel';
import EquipmentDigitalTwin from '@/components/EquipmentDigitalTwin';
import SignalAnalysisPanel from '@/components/SignalAnalysisPanel';
import DegradationTrajectoryPanel from '@/components/DegradationTrajectoryPanel';
import styles from './EquipmentDetail.module.css';

const EquipmentDetail: React.FC = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const location = useLocation();
  const [equipment, setEquipment] = useState<any>(null);
  const [faults, setFaults] = useState<any[]>([]);
  const [maintenances, setMaintenances] = useState<any[]>([]);
  const [parts, setParts] = useState<any[]>([]);
  const [activeTab, setActiveTab] = useState<string>('faults');
  const [highlightSource, setHighlightSource] = useState<{ sourceType?: string; sourceId?: string }>({});
  const [modalVisible, setModalVisible] = useState(false);
  const [modalType, setModalType] = useState('');
  const [form] = Form.useForm();

  useEffect(() => {
    loadEquipment();
    loadFaults();
    loadMaintenances();
    loadParts();
  }, [id]);

  useEffect(() => {
    const params = new URLSearchParams(location.search);
    const tab = params.get('tab');
    const sourceType = params.get('sourceType') || undefined;
    const sourceId = params.get('sourceId') || undefined;
    if (tab) {
      setActiveTab(tab);
    }
    setHighlightSource({ sourceType, sourceId });
  }, [location.search]);

 useEffect(() => {
 if (!highlightSource.sourceId) {
 return;
 }
 const timer = setTimeout(() => {
 const target = document.getElementById(`source-${highlightSource.sourceId}`);
 if (target) {
 target.scrollIntoView({ behavior: 'smooth', block: 'center' });
 }
 },120);

 return () => clearTimeout(timer);
 }, [activeTab, highlightSource, faults, maintenances, parts]);

  const loadEquipment = async () => {
    const res = await axios.get(`/equipment/${id}`);
    setEquipment(res);
  };

  const loadFaults = async () => {
    const res = await axios.get('/equipment-faults', { params: { equipmentId: id } });
    setFaults(Array.isArray(res) ? res : []);
  };

  const loadMaintenances = async () => {
    const res = await axios.get('/maintenance-records', { params: { equipmentId: id } });
    setMaintenances(Array.isArray(res) ? res : []);
  };

  const loadParts = async () => {
    const res = await axios.get('/spare-parts', { params: { equipmentId: id } });
    setParts(Array.isArray(res) ? res : []);
  };

  const handleAdd = (type: string) => {
    setModalType(type);
    setModalVisible(true);
  };

  const handleSubmit = async (values: any) => {
    try {
      values.equipmentId = id;
      if (modalType === 'fault') {
        await axios.post('/equipment-faults', values);
        loadFaults();
      } else if (modalType === 'maintenance') {
        await axios.post('/maintenance-records', values);
        loadMaintenances();
      } else if (modalType === 'part') {
        await axios.post('/spare-parts', values);
        loadParts();
      }
      message.success('添加成功');
      setModalVisible(false);
      form.resetFields();
    } catch (error) {
      message.error('添加失败');
    }
  };

  if (!equipment) return null;

  return (
    <div className={styles.container}>
      <Card title={equipment.name} extra={<Button onClick={() => navigate('/equipment')}>返回</Button>}>
        <Descriptions column={2}>
          <Descriptions.Item label="设备编号">{equipment.equipmentCode}</Descriptions.Item>
          <Descriptions.Item label="型号">{equipment.model}</Descriptions.Item>
          <Descriptions.Item label="制造商">{equipment.manufacturer}</Descriptions.Item>
          <Descriptions.Item label="位置">{equipment.location}</Descriptions.Item>
          <Descriptions.Item label="状态">{equipment.status}</Descriptions.Item>
          <Descriptions.Item label="故障次数">{equipment.faultCount}</Descriptions.Item>
        </Descriptions>
      </Card>

      <Tabs
        style={{ marginTop: 24 }}
        activeKey={activeTab}
        onChange={setActiveTab}
        items={[
        {
          key: 'sensors',
          label: '传感器数据',
          children: (
            <SensorDataPanel equipmentId={id!} equipmentName={equipment?.name} />
          )
        },
        {
          key: 'digital-twin',
          label: '数字孪生',
          children: (
            <EquipmentDigitalTwin equipmentId={id!} equipmentName={equipment?.name} />
          )
        },
        {
          key: 'signal-analysis',
          label: '信号分析',
          children: (
            <SignalAnalysisPanel equipmentId={id!} />
          )
        },
        {
          key: 'degradation',
          label: '退化轨迹',
          children: (
            <DegradationTrajectoryPanel equipmentId={id!} equipmentName={equipment?.name} />
          )
        },
        {
          key: 'faults',
          label: '故障记录',
          children: (
            <>
              <Button onClick={() => handleAdd('fault')} style={{ marginBottom: 16 }}>添加故障</Button>
              <List dataSource={faults} renderItem={item => {
                const highlighted = highlightSource.sourceType === 'fault' && highlightSource.sourceId === item.id;
                return (
                  <List.Item id={`source-${item.id}`} style={highlighted ? { background: '#fffbe6', border: '1px solid #ffe58f', borderRadius: 6, paddingInline: 12 } : undefined}>
                    <List.Item.Meta title={item.title} description={item.description} />
                  </List.Item>
                );
              }} />
            </>
          )
        },
        {
          key: 'maintenance',
          label: '维修记录',
          children: (
            <>
              <Button onClick={() => handleAdd('maintenance')} style={{ marginBottom: 16 }}>添加维修</Button>
              <List dataSource={maintenances} renderItem={item => {
                const highlighted = highlightSource.sourceType === 'maintenance' && highlightSource.sourceId === item.id;
                return (
                  <List.Item id={`source-${item.id}`} style={highlighted ? { background: '#fffbe6', border: '1px solid #ffe58f', borderRadius: 6, paddingInline: 12 } : undefined}>
                    <List.Item.Meta title={item.title} description={item.description} />
                  </List.Item>
                );
              }} />
            </>
          )
        },
        {
          key: 'parts',
          label: '备件清单',
          children: (
            <>
              <Button onClick={() => handleAdd('part')} style={{ marginBottom: 16 }}>添加备件</Button>
              <List dataSource={parts} renderItem={item => {
                const highlighted = highlightSource.sourceType === 'spare' && highlightSource.sourceId === item.id;
                return (
                  <List.Item id={`source-${item.id}`} style={highlighted ? { background: '#fffbe6', border: '1px solid #ffe58f', borderRadius: 6, paddingInline: 12 } : undefined}>
                    <List.Item.Meta title={item.name} description={`库存: ${item.stockQuantity}`} />
                  </List.Item>
                );
              }} />
            </>
          )
        }
      ]} />

      <Modal title="添加" open={modalVisible} onCancel={() => setModalVisible(false)} onOk={() => form.submit()}>
        <Form form={form} onFinish={handleSubmit} layout="vertical">
          <Form.Item name="title" label="标题" rules={[{ required: true }]}>
            <Input />
          </Form.Item>
          <Form.Item name="description" label="描述">
            <Input.TextArea />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};

export default EquipmentDetail;
