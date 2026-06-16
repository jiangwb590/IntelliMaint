# 测试数据初始化指南

## 方法1：使用数据库客户端（推荐）

1. 打开你的PostgreSQL客户端（如DBeaver、pgAdmin、Navicat等）
2. 连接到llmops数据库
3. 找到你的workspace_id：
   ```sql
   SELECT id, name FROM workspaces;
   ```
4. 依次执行以下SQL文件（将YOUR_WORKSPACE_ID替换为实际值）：
   - `01_init_equipment.sql`
   - `02_init_fault_cases_part1.sql`
   - `03_init_fault_cases_part2.sql`

## 方法2：使用psql命令行

```bash
# Windows PowerShell
$WORKSPACE_ID="你的workspace_id"
Get-Content 01_init_equipment.sql | %{$_ -replace "YOUR_WORKSPACE_ID", $WORKSPACE_ID} | psql -h localhost -U postgres -d llmops
Get-Content 02_init_fault_cases_part1.sql | %{$_ -replace "YOUR_WORKSPACE_ID", $WORKSPACE_ID} | psql -h localhost -U postgres -d llmops
Get-Content 03_init_fault_cases_part2.sql | %{$_ -replace "YOUR_WORKSPACE_ID", $WORKSPACE_ID} | psql -h localhost -U postgres -d llmops
```

## 测试数据说明

初始化后会创建：
- **5个设备**：冲压机、焊接机器人、烘干炉、传送带、检测仪
- **5个故障案例**：
  1. 冲压机液压系统故障（已闭环）- 可测试复盘功能
  2. 焊接机器人定位偏移（处理中）- 可测试SOP执行
  3. 烘干炉温度异常（待验证）- 可测试状态流转
  4. 传送带异响（待诊断）- 可测试诊断流程
  5. 检测仪传感器故障（已闭环）- 可测试复盘功能

## 验证数据

执行后访问：
- `/fault-command-center` - 查看故障案例列表
- `/dashboard` - 查看ROI指标
- `/case-analysis` - 进行案例分析
