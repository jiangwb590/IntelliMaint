import React, { useState } from 'react';
import { Button, Segmented, Tooltip } from 'antd';
import {
  ReloadOutlined,
  AppstoreOutlined,
  PlusOutlined,
  FullscreenOutlined,
  LoadingOutlined,
} from '@ant-design/icons';
import styles from './MapToolbar.module.css';

interface Props {
  editMode: boolean;
  onEditModeChange: (enabled: boolean) => void;
  onRefresh: () => void;
  onAutoLayout: () => void;
  onAddEquipment: () => void;
  onFullscreen: () => void;
}

const MapToolbar: React.FC<Props> = ({
  editMode,
  onEditModeChange,
  onRefresh,
  onAutoLayout,
  onAddEquipment,
  onFullscreen,
}) => {
  const [refreshing, setRefreshing] = useState(false);

  const handleRefresh = () => {
    setRefreshing(true);
    onRefresh();
    setTimeout(() => setRefreshing(false), 1000);
  };

  return (
    <div className={`${styles.toolbar} ${editMode ? styles.toolbarEditActive : ''}`}>
      {/* 分组1: 查看 */}
      <div className={styles.toolbarGroup}>
        <Tooltip title="刷新">
          <Button
            size="small"
            icon={refreshing ? <LoadingOutlined /> : <ReloadOutlined />}
            onClick={handleRefresh}
            className={styles.toolBtn}
          />
        </Tooltip>
        <Tooltip title="全屏">
          <Button size="small" icon={<FullscreenOutlined />} onClick={onFullscreen} className={styles.toolBtn} />
        </Tooltip>
      </div>

      <div className={styles.toolbarDivider} />

      {/* 分组2: 模式切换 */}
      <div className={styles.toolbarGroup}>
        <Segmented
          size="small"
          value={editMode ? '编辑' : '查看'}
          onChange={(val) => onEditModeChange(val === '编辑')}
          options={['查看', '编辑']}
          className={styles.modeSegmented}
        />
      </div>

      {/* 分组3: 编辑操作 */}
      {editMode && (
        <>
          <div className={styles.toolbarDivider} />
          <div className={styles.toolbarGroup}>
            <Tooltip title="添加设备">
              <Button size="small" icon={<PlusOutlined />} onClick={onAddEquipment} className={styles.toolBtn} />
            </Tooltip>
            <Tooltip title="自动布局">
              <Button size="small" icon={<AppstoreOutlined />} onClick={onAutoLayout} className={styles.toolBtn} />
            </Tooltip>
          </div>
        </>
      )}
    </div>
  );
};

export default MapToolbar;
