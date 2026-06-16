-- 补充默认workspace的种子数据 (workspace_id: 00000000-0000-0000-0000-000000000001)
-- 供未关联workspace的用户使用

INSERT INTO workshop (id, workspace_id, name, workshop_code, description, floor_plan_svg, floor_plan_width, floor_plan_height, sort_order, created_at, updated_at)
VALUES
('a0000001-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001', 'Stamping-Welding', 'WS-PW',
 'Stamping and Welding Workshop',
 '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 800"><rect x="0" y="0" width="1200" height="800" fill="#f5f5f5"/><rect x="40" y="40" width="540" height="340" rx="8" fill="#e6f7ff" stroke="#91d5ff" stroke-width="2"/><text x="310" y="75" text-anchor="middle" font-size="18" fill="#1890ff" font-weight="bold">Zone A - Stamping</text><rect x="40" y="420" width="540" height="340" rx="8" fill="#fff7e6" stroke="#ffd591" stroke-width="2"/><text x="310" y="455" text-anchor="middle" font-size="18" fill="#fa8c16" font-weight="bold">Zone B - Welding</text><rect x="620" y="40" width="540" height="720" rx="8" fill="#f6ffed" stroke="#b7eb8f" stroke-width="2"/><text x="890" y="75" text-anchor="middle" font-size="18" fill="#52c41a" font-weight="bold">Zone C - Material</text></svg>',
 1200, 800, 1, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

INSERT INTO floor (id, workspace_id, workshop_id, name, floor_number, floor_plan_svg, floor_plan_width, floor_plan_height, sort_order, created_at, updated_at)
VALUES
('b0000001-0000-0000-0000-000000000001', '00000000-0000-0000-0000-000000000001', 'a0000001-0000-0000-0000-000000000001',
 '1F', 1,
 '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1200 800"><rect x="0" y="0" width="1200" height="800" fill="#f5f5f5"/><rect x="40" y="40" width="540" height="340" rx="8" fill="#e6f7ff" stroke="#91d5ff" stroke-width="2"/><text x="310" y="75" text-anchor="middle" font-size="18" fill="#1890ff" font-weight="bold">Zone A - Stamping</text><rect x="40" y="420" width="540" height="340" rx="8" fill="#fff7e6" stroke="#ffd591" stroke-width="2"/><text x="310" y="455" text-anchor="middle" font-size="18" fill="#fa8c16" font-weight="bold">Zone B - Welding</text><rect x="620" y="40" width="540" height="720" rx="8" fill="#f6ffed" stroke="#b7eb8f" stroke-width="2"/><text x="890" y="75" text-anchor="middle" font-size="18" fill="#52c41a" font-weight="bold">Zone C - Material</text></svg>',
 1200, 800, 1, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;
