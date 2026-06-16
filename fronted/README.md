# LLMOps 前端项目

## 技术栈

- React 18 + TypeScript
- Vite (构建工具)
- Ant Design 5.x (UI组件库)
- Zustand (状态管理)
- React Router 6 (路由)
- React Flow (工作流画布)
- Axios (HTTP请求)

## 项目结构

```
src/
├── components/          # 公共组件
│   ├── Layout/         # 布局组件
│   │   ├── AuthLayout.tsx       # 登录/注册页面布局
│   │   ├── MainLayout.tsx       # 主页面布局
│   │   └── *.module.css         # 样式文件
│   ├── Workflow/       # 工作流相关组件
│   └── common/         # 通用组件
├── pages/              # 页面组件
│   ├── Login.tsx
│   ├── AppMarket.tsx
│   ├── MyApps.tsx
│   ├── WorkflowDesigner.tsx
│   ├── KnowledgeBase.tsx
│   ├── PluginMarket.tsx
│   └── Settings.tsx
├── router/             # 路由配置
│   └── index.tsx
├── services/           # API服务
│   ├── api.ts          # axios配置
│   ├── authApi.ts
│   ├── appApi.ts
│   └── workflowApi.ts
├── store/              # 状态管理
│   ├── authStore.ts
│   └── appStore.ts
├── types/              # TypeScript类型
│   └── index.ts
├── hooks/              # 自定义Hooks
├── utils/              # 工具函数
├── App.tsx             # 主应用组件
└── main.tsx            # 入口文件
```

## 开发环境配置

1. 安装依赖
```bash
npm install
# 或
yarn install
```

2. 配置环境变量
```bash
cp .env.example .env
# 编辑 .env 文件，配置API地址
```

3. 启动开发服务器
```bash
npm run dev
# 或
yarn dev
```

开发服务器默认运行在 http://localhost:3000

## 构建部署

```bash
npm run build
# 或
yarn build
```

构建产物将生成在 `dist` 目录。

## 代理配置

在 `vite.config.ts` 中已配置代理，开发环境下所有 `/api` 请求将代理到 `http://localhost:8080`。

## 后端接口约定

所有API响应格式：
```json
{
  "code": 200,
  "message": "success",
  "data": { }
}
```

认证方式：JWT Token
- 登录后获取token，存储在localStorage
- 每次请求自动在Header中添加 `Authorization: Bearer {token}`

## 功能模块

### 已完成
- ✅ 项目基础架构搭建
- ✅ 路由配置与守卫
- ✅ 登录/注册页面
- ✅ 主布局与侧边栏导航
- ✅ 个人空间（我的应用）
- ✅ 应用广场
- ✅ 工作流设计器（基础结构）
- ✅ 知识库管理
- ✅ 插件广场
- ✅ 设置页面

### 开发中
- 🚧 工作流节点组件
- 🚧 工作流执行与调试
- 🚧 知识库文档上传与解析
- 🚧 插件安装与配置

## 注意事项

1. 工作流设计器使用 React Flow，需要单独引入样式
2. 图片上传功能需要后端支持，当前为占位实现
3. API调用已配置统一的错误处理和loading状态