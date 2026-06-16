#!/bin/bash
# 测试数据初始化脚本
# 使用方法:
# 1. 修改下面的WORKSPACE_ID为你的实际workspace_id
# 2. 运行: bash init_test_data.sh

WORKSPACE_ID="00000000-0000-0000-0000-000000000001"
DB_HOST="localhost"
DB_PORT="5432"
DB_NAME="llmops"
DB_USER="postgres"

echo "开始初始化测试数据..."

# 替换SQL文件中的占位符并执行
for file in 01_init_equipment.sql 02_init_fault_cases_part1.sql 03_init_fault_cases_part2.sql
do
  echo "执行 $file..."
  sed "s/YOUR_WORKSPACE_ID/$WORKSPACE_ID/g" $file | psql -h $DB_HOST -p $DB_PORT -U $DB_USER -d $DB_NAME
done

echo "测试数据初始化完成！"
echo "请访问 /fault-command-center 查看数据"
