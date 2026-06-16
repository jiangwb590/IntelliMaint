import React from 'react'
import { createBrowserRouter, Navigate } from 'react-router-dom'
import { useAuthStore } from '@/store/authStore'
import AuthLayout from '@/components/Layout/AuthLayout'
import MainLayout from '@/components/Layout/MainLayout'
import Login from '@/pages/Login'
import Home from '@/pages/Home'

// ===== 新版核心页面 =====
import BigScreen from '@/pages/BigScreen'
import EquipmentLedger from '@/pages/EquipmentLedger'
import PredictiveMaintenance from '@/pages/PredictiveMaintenance'
import InspectionPlan from '@/pages/InspectionPlan'
import WorkOrderManagement from '@/pages/WorkOrderManagement'
import KnowledgeBaseNew from '@/pages/KnowledgeBaseNew'
import ReportsCenter from '@/pages/ReportsCenter'
import SystemAdmin from '@/pages/SystemAdmin'

// ===== 子页面/详情（保留） =====
import EquipmentDetail from '@/pages/EquipmentDetail'
import WorkOrderDetail from '@/pages/WorkOrderDetail'
import InspectionRouteDetail from '@/pages/InspectionRouteDetail'
import InspectionRecordDetail from '@/pages/InspectionRecordDetail'
import EdgeDeviceList from '@/pages/EdgeDeviceList'
import EdgeDeviceDetail from '@/pages/EdgeDeviceDetail'
import ComplianceAuditList from '@/pages/ComplianceAuditList'
import ComplianceAuditDetail from '@/pages/ComplianceAuditDetail'
import AdapterManagePage from '@/pages/AdapterManagePage'
import ThresholdConfig from '@/pages/ThresholdConfig'
import MaintenanceSchedule from '@/pages/MaintenanceSchedule'
import OAuthCallback from '@/pages/OAuthCallback'
import WebAppChat from '@/pages/WebAppChat'

// ===== 归档LLMOps模块（路由保留，不在导航显示） =====
import MyApps from '@/pages/MyApps'
import AppMarket from '@/pages/AppMarket'
import AppDetail from '@/pages/AppDetail'
import WorkflowList from '@/pages/WorkflowList'
import WorkflowDesigner from '@/pages/WorkflowDesignerNew'
import MultiAgentOrchestrator from '@/pages/MultiAgentOrchestrator'
import KnowledgeBaseLegacy from '@/pages/KnowledgeBase'
import KnowledgeBaseDetail from '@/pages/KnowledgeBaseDetail'
import PluginMarket from '@/pages/PluginMarket'
import PromptManage from '@/pages/PromptManage'
import ApiKeys from '@/pages/ApiKeys'
import Settings from '@/pages/Settings'
import Chat from '@/pages/Chat'
import Dashboard from '@/pages/Dashboard'
import WorkflowTemplates from '@/pages/WorkflowTemplates'
import HumanApprovalList from '@/pages/HumanApprovalList'
import AppAnalytics from '@/pages/AppAnalytics'
import DiagnosisList from '@/pages/DiagnosisList'
import DiagnosisDetail from '@/pages/DiagnosisDetail'
import FaultCommandCenter from '@/pages/FaultCommandCenter'
import ProcessKnowledge from '@/pages/ProcessKnowledge'
import CaseAnalysis from '@/pages/CaseAnalysis'
import PerformanceDashboard from '@/pages/PerformanceDashboard'
import TrendAnalysis from '@/pages/TrendAnalysis'
import PredictionOverviewPage from '@/pages/PredictionOverviewPage'
import AlertsPage from '@/pages/AlertsPage'
import ReportTemplateList from '@/pages/ReportTemplateList'
import ReportTemplateDetail from '@/pages/ReportTemplateDetail'
import ReportGenerator from '@/pages/ReportGenerator'
import ReportHistory from '@/pages/ReportHistory'
import InspectionRouteList from '@/pages/InspectionRouteList'
import InspectionRecordList from '@/pages/InspectionRecordList'

// 路由守卫组件
const ProtectedRoute: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { isAuthenticated, isLoading } = useAuthStore()
  if (isLoading) return <div>加载中...</div>
  if (!isAuthenticated) return <Navigate to="/login" replace />
  return <>{children}</>
}

const PublicRoute: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const { isAuthenticated } = useAuthStore()
  if (isAuthenticated) return <Navigate to="/home" replace />
  return <>{children}</>
}

const router = createBrowserRouter([
  // ===== 登录 =====
  {
    path: '/login',
    element: <AuthLayout><PublicRoute><Login /></PublicRoute></AuthLayout>,
  },
  { path: '/', element: <Navigate to="/home" replace /> },
  { path: '/auth/callback', element: <OAuthCallback /> },
  { path: '/web-app/:token', element: <WebAppChat /> },

  // ===== 新版9项核心路由 =====
  {
    path: '/home',
    element: <MainLayout><ProtectedRoute><Home /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/big-screen',
    element: <BigScreen />,
  },
  {
    path: '/equipment',
    element: <MainLayout><ProtectedRoute><EquipmentLedger /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/equipment/:id',
    element: <MainLayout><ProtectedRoute><EquipmentDetail /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/predictive-maintenance',
    element: <MainLayout><ProtectedRoute><PredictiveMaintenance /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/inspection-plan',
    element: <MainLayout><ProtectedRoute><InspectionPlan /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/inspection/routes/:id',
    element: <MainLayout><ProtectedRoute><InspectionRouteDetail /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/inspection/records/:id',
    element: <MainLayout><ProtectedRoute><InspectionRecordDetail /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/work-order',
    element: <MainLayout><ProtectedRoute><WorkOrderManagement /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/work-order/:id',
    element: <MainLayout><ProtectedRoute><WorkOrderDetail /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/knowledge-base',
    element: <MainLayout><ProtectedRoute><KnowledgeBaseNew /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/knowledge-base/:id',
    element: <MainLayout><ProtectedRoute><KnowledgeBaseDetail /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/reports',
    element: <MainLayout><ProtectedRoute><ReportsCenter /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/system-admin',
    element: <MainLayout><ProtectedRoute><SystemAdmin /></ProtectedRoute></MainLayout>,
  },

  // ===== 系统管理子模块（保留独立路由） =====
  {
    path: '/adapter-manage',
    element: <MainLayout><ProtectedRoute><AdapterManagePage /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/edge/devices',
    element: <MainLayout><ProtectedRoute><EdgeDeviceList /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/edge/devices/:id',
    element: <MainLayout><ProtectedRoute><EdgeDeviceDetail /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/compliance/audits',
    element: <MainLayout><ProtectedRoute><ComplianceAuditList /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/compliance/audits/:id',
    element: <MainLayout><ProtectedRoute><ComplianceAuditDetail /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/threshold-config',
    element: <MainLayout><ProtectedRoute><ThresholdConfig /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/maintenance-schedule',
    element: <MainLayout><ProtectedRoute><MaintenanceSchedule /></ProtectedRoute></MainLayout>,
  },

  // ===== 归档LLMOps模块（路由保留，不在导航显示） =====
  {
    path: '/my-apps',
    element: <MainLayout><ProtectedRoute><MyApps /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/app-market',
    element: <MainLayout><ProtectedRoute><AppMarket /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/app/:id',
    element: <MainLayout><ProtectedRoute><AppDetail /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/app/:id/analytics',
    element: <MainLayout><ProtectedRoute><AppAnalytics /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/chat/:appId',
    element: <MainLayout><ProtectedRoute><Chat /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/workflows',
    element: <MainLayout><ProtectedRoute><WorkflowList key="workflows" /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/workflow-designer/:id?',
    element: <MainLayout><ProtectedRoute><WorkflowDesigner key="workflow-designer" /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/multi-agent',
    element: <MainLayout><ProtectedRoute><MultiAgentOrchestrator key="multi-agent" /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/plugin-market',
    element: <MainLayout><ProtectedRoute><PluginMarket key="plugin-market" /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/prompts',
    element: <MainLayout><ProtectedRoute><PromptManage key="prompts" /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/api-keys',
    element: <MainLayout><ProtectedRoute><ApiKeys /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/settings',
    element: <MainLayout><ProtectedRoute><Settings /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/dashboard',
    element: <MainLayout><ProtectedRoute><Dashboard /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/workflow-templates',
    element: <MainLayout><ProtectedRoute><WorkflowTemplates /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/human-approvals',
    element: <MainLayout><ProtectedRoute><HumanApprovalList /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/diagnosis',
    element: <MainLayout><ProtectedRoute><DiagnosisList /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/diagnosis/:id',
    element: <MainLayout><ProtectedRoute><DiagnosisDetail /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/fault-command-center',
    element: <MainLayout><ProtectedRoute><FaultCommandCenter /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/process-knowledge',
    element: <MainLayout><ProtectedRoute><ProcessKnowledge /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/case-analysis',
    element: <MainLayout><ProtectedRoute><CaseAnalysis /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/performance-dashboard',
    element: <MainLayout><ProtectedRoute><PerformanceDashboard /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/trend-analysis',
    element: <MainLayout><ProtectedRoute><TrendAnalysis /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/prediction-overview',
    element: <MainLayout><ProtectedRoute><PredictionOverviewPage /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/alerts',
    element: <MainLayout><ProtectedRoute><AlertsPage /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/report/templates',
    element: <MainLayout><ProtectedRoute><ReportTemplateList /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/report/templates/:id',
    element: <MainLayout><ProtectedRoute><ReportTemplateDetail /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/report/generator',
    element: <MainLayout><ProtectedRoute><ReportGenerator /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/report/history',
    element: <MainLayout><ProtectedRoute><ReportHistory /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/inspection/routes',
    element: <MainLayout><ProtectedRoute><InspectionRouteList /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/inspection/records',
    element: <MainLayout><ProtectedRoute><InspectionRecordList /></ProtectedRoute></MainLayout>,
  },
  {
    path: '/knowledge-base-legacy',
    element: <MainLayout><ProtectedRoute><KnowledgeBaseLegacy /></ProtectedRoute></MainLayout>,
  },
])

export default router
