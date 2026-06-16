# IntelliMaint - AI-Driven Intelligent Maintenance Platform

IntelliMaint is an AI-native intelligent maintenance platform designed for manufacturing enterprises. It provides equipment fault diagnosis, predictive maintenance, multi-agent collaboration, and knowledge management capabilities powered by large language models (LLM).

## Key Features

### Multi-Agent Collaborative Diagnosis
- **SupervisorAgent** orchestrates three expert agents using Spring AI Alibaba 1.1 Agent Framework
- **Equipment Expert Agent** - analyzes device structure, operating history, and fault mechanisms
- **Case Analyst Agent** - matches historical fault cases and identifies FMEA fault modes
- **Knowledge Expert Agent** - retrieves maintenance knowledge and generates SOPs
- LLM-driven decision routing with confidence-based execution paths (auto/approval/re-diagnose)

### Knowledge Management (RAG)
- Industrial document ETL pipeline with structure-aware text splitting (SOP steps, chapters, fixed-size)
- Hybrid retrieval: pgvector cosine similarity + BM25 full-text search + metadata filtering
- LLM-based query rewriting for industrial terminology normalization
- FMEA (Failure Mode and Effects Analysis) fault mode library with vector similarity matching

### Equipment Knowledge Graph
- Equipment → Component → Fault Mode three-level relationship modeling
- RPN (Risk Priority Number) based fault prioritization
- Maintenance record tracking and correlation analysis

### Fault Case Lifecycle
- State machine: `PENDING_DIAGNOSIS → IN_PROGRESS → TO_VERIFY → CLOSED`
- RAG-powered SOP generation from knowledge base
- Weighted SOP progress tracking with mandatory/optional steps
- Work order dispatch and workflow integration

### Predictive Maintenance
- Equipment health scoring and degradation modeling
- Alert management with suppression and grouping
- Sensor data integration (MQTT, OPC-UA)

### Additional Capabilities
- Workflow designer (React Flow based DSL editor)
- Inspection route planning and record management
- Work order management (Kanban/List views)
- ISO compliance audit tracking
- Report generation (OEE, MTBF, MTTR)
- Factory map visualization
- Edge device management

---

## Architecture

### Technology Stack

| Layer | Technology |
|-------|-----------|
| Frontend | React 18 + TypeScript + Vite 5 + Ant Design 5.x + Zustand + React Flow |
| Backend | Java 17 + Spring Boot 3.4 + Spring Cloud 2024 + Spring Cloud Alibaba |
| AI Framework | Spring AI Alibaba 1.1 (DashScope/Qwen) + ReactAgent + SupervisorAgent |
| Service Discovery | Nacos 2.x |
| Gateway | Spring Cloud Gateway |
| Database | PostgreSQL 12+ (pgvector) + Redis |
| Vector Store | pgvector (embedded in PostgreSQL) |
| Message Queue | RocketMQ |
| Authentication | JWT |

### Microservice Architecture

```
┌─────────────────────────────────────────────────────────┐
│                    Gateway Service (8080)                 │
└───────┬──────────┬───────────┬──────────┬───────────────┘
        │          │           │          │
┌───────▼───┐ ┌───▼────┐ ┌───▼─────┐ ┌──▼──────────┐
│  Auth     │ │Workflow│ │Knowledge│ │Conversation │
│  Service  │ │Service │ │ Service │ │  Service    │
│  (8081)   │ │(8083)  │ │ (8084)  │ │  (8084*)    │
└───────────┘ └────────┘ └─────────┘ └─────────────┘
                  │              │
           ┌─────▼─────┐  ┌───▼──────────┐
           │Multi-Agent │  │FMEA + RAG +  │
           │Diagnosis   │  │Knowledge     │
           │System      │  │Graph         │
           └────────────┘  └──────────────┘
```

### Multi-Agent Diagnosis Architecture

```
User / Alert Event
    │
    ▼
┌─────────────────────────────────┐
│   DiagnosisSupervisorAgent      │  ← SupervisorAgent (LLM-driven)
│   - Analyzes fault severity     │
│   - Routes to expert agents     │
│   - Synthesizes results         │
│   - Decides: auto/approval/retry│
└───────┬──────────┬──────────────┘
        │          │          │
  ┌─────▼────┐ ┌──▼───────┐ ┌▼─────────────┐
  │Equipment │ │Case      │ │Knowledge     │
  │Expert    │ │Analyst   │ │Expert        │
  │(ReactAgent)│(ReactAgent)│(ReactAgent)   │
  └──────────┘ └──────────┘ └──────────────┘
     @Tool:       @Tool:        @Tool:
     - History    - Case search - RAG search
     - KG query   - FMEA match  - SOP retrieval
```

---

## Project Structure

```
IntelliMaint/
├── fronted/                    # Frontend (React + TypeScript)
│   ├── src/
│   │   ├── pages/             # Page components
│   │   ├── services/          # API service layer
│   │   ├── store/             # Zustand state management
│   │   ├── components/        # Shared components
│   │   ├── router/            # Route configuration
│   │   └── types/             # TypeScript definitions
│   ├── package.json
│   └── vite.config.ts
├── backend/                    # Backend (Spring Boot microservices)
│   ├── common/                # Shared modules
│   │   ├── common-core/       # Core utilities, Result, exceptions
│   │   ├── common-web/        # Web config, interceptors
│   │   ├── common-feign/      # Feign client definitions
│   │   └── common-message/    # Message queue abstractions
│   ├── gateway-service/       # API Gateway (:8080)
│   ├── auth-service/          # Authentication (:8081)
│   ├── workflow-service/      # Workflow + Multi-Agent (:8083)
│   │   └── agent/fault/       # Multi-agent diagnosis system
│   │       ├── DiagnosisAgentConfig.java
│   │       ├── DiagnosisTools.java
│   │       └── FaultDiagnosisService.java
│   ├── knowledge-service/     # Knowledge Base + FMEA (:8084)
│   │   ├── entity/            # JPA entities
│   │   ├── service/           # Business logic
│   │   ├── rag/               # RAG pipeline components
│   │   │   ├── IndustrialTextSplitter.java
│   │   │   └── retrieval/QueryRewriter.java
│   │   └── controller/        # REST endpoints
│   ├── conversation-service/  # Chat & dialogue
│   ├── ai-service/            # AI/LLM configuration
│   ├── integration-service/   # System integration
│   ├── analytics-service/     # Analytics & reporting
│   └── pom.xml               # Parent POM
├── docker/                    # Docker compose configs
├── docs/                      # Documentation
└── README.md
```

---

## Getting Started

### Prerequisites

| Dependency | Version | Purpose |
|-----------|---------|---------|
| Java | 17+ | Backend runtime |
| Maven | 3.6+ | Backend build |
| Node.js | 16+ | Frontend build |
| PostgreSQL | 12+ (with pgvector) | Primary database |
| Redis | 5.0+ | Caching |
| Nacos | 2.x | Service discovery & config |
| RocketMQ | 5.x | Async messaging |

### Backend Setup

```bash
cd backend

# Build shared modules (required first time)
mvn clean install -pl common/common-core,common/common-web,common/common-feign,common/common-message -am

# Build all modules
mvn clean package -DskipTests

# Start services (recommended order)
java -jar auth-service/target/auth-service-1.0.0-SNAPSHOT.jar
java -jar knowledge-service/target/knowledge-service-1.0.0-SNAPSHOT.jar
java -jar workflow-service/target/workflow-service-1.0.0-SNAPSHOT.jar
java -jar conversation-service/target/conversation-service-1.0.0-SNAPSHOT.jar
java -jar gateway-service/target/gateway-service-1.0.0-SNAPSHOT.jar
```

### Frontend Setup

```bash
cd fronted

# Install dependencies
npm install

# Start development server (http://localhost:3000)
npm run dev

# Production build
npm run build
```

### Environment Variables

| Variable | Description | Default |
|----------|-------------|---------|
| `DASHSCOPE_API_KEY` | Alibaba DashScope API key for LLM | - |
| `ROCKETMQ_NAMESRV` | RocketMQ name server address | localhost:9876 |

---

## API Overview

### Gateway Routes (`:8080`)

| Path | Service | Description |
|------|---------|-------------|
| `/api/v1/auth/**` | auth-service | Authentication |
| `/api/v1/workflows/**` | workflow-service | Workflow management |
| `/api/v1/multi-agent/**` | workflow-service | Multi-agent orchestration |
| `/api/v1/knowledge-bases/**` | knowledge-service | Knowledge base CRUD |
| `/api/v1/fault-cases/**` | knowledge-service | Fault case lifecycle |
| `/api/v1/fault-modes/**` | knowledge-service | FMEA fault modes |
| `/api/v1/equipment/**` | knowledge-service | Equipment management |
| `/api/v1/conversations/**` | conversation-service | Chat sessions |
| `/api/v1/prediction/**` | knowledge-service | Predictive maintenance |

### Key Endpoints

```
# Multi-Agent Fault Diagnosis
POST /api/v1/multi-agent/diagnose

# FMEA Fault Mode Matching
POST /api/v1/fault-modes/match
GET  /api/v1/fault-modes?equipmentType=xxx&minRpn=100

# Equipment Knowledge Graph
GET  /api/v1/fault-modes/equipment/{id}/knowledge-graph

# Knowledge Base RAG Search
POST /api/v1/knowledge-bases/{id}/search
```

---

## Database

Primary database: `dianer_llmops` (PostgreSQL with pgvector extension)

Key tables:
- `fault_modes` - FMEA fault mode library with vector embeddings
- `equipment_components` - Equipment component hierarchy
- `component_fault_relations` - Component-to-fault-mode relationships
- `maintenance_records` - Standardized maintenance records
- `fault_case` - Fault case lifecycle tracking
- `equipment` - Equipment ledger
- `document_chunks` - RAG document chunks with embeddings

---

## License

This project is proprietary software developed for manufacturing enterprise intelligent maintenance scenarios.
