# AI Business Helper 项目架构分析

## 一、整体架构概览

本项目采用典型的 Spring Boot 分层架构，基于 Java 17 + Spring Boot 3 + LangChain4j 构建，实现独立的 AI 助手服务。

### 1.1 架构层次

| 层级 | 职责 | 核心组件 |
|------|------|----------|
| **Controller层** | 接收HTTP请求、参数校验、路由分发 | AiController, KnowledgeController |
| **Service层** | 业务逻辑处理、熔断降级、事务管理 | AiChatService, SessionService, RateLimitService |
| **Repository层** | 数据访问、ORM映射 | ChatSessionRepository, ChatMessageRepository |
| **Entity层** | 数据库实体定义 | ChatSession, ChatMessage, KnowledgeDocument |
| **Config层** | 配置管理、Bean定义 | AiModelConfig, AsyncConfig, Resilience4jConfig |
| **Util层** | 工具类封装 | JwtUtil, SensitiveDataDesensitizer |
| **Exception层** | 全局异常处理 | GlobalExceptionHandler |

### 1.2 系统架构图

```mermaid
graph TB
    subgraph 前端/第三方系统
        A[前端客户端]
        B[若依业务系统]
    end

    subgraph API网关
        C[Spring Boot Controller]
    end

    subgraph 业务层
        D[AiChatService]
        E[SessionService]
        F[RateLimitService]
        G[KnowledgeService]
    end

    subgraph 数据层
        H[ChatSessionRepository]
        I[ChatMessageRepository]
        J[KnowledgeDocumentRepository]
    end

    subgraph 外部服务
        K[(MySQL数据库)]
        L[(Redis缓存)]
        M[阿里云百炼API]
        N[LangChain4j]
    end

    A -->|HTTP请求| C
    B -->|HTTP请求| C
    
    C -->|调用| D
    C -->|调用| E
    C -->|调用| F
    
    D -->|调用| E
    D -->|调用| I
    D -->|调用| N
    
    E -->|调用| H
    
    F -->|操作| L
    
    H -->|CRUD| K
    I -->|CRUD| K
    J -->|CRUD| K
    
    N -->|API调用| M
```

---

## 二、核心调用链路

### 2.1 普通聊天接口调用链

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant Controller as AiController
    participant RateLimit as RateLimitService
    participant AiChat as AiChatService
    participant Session as SessionService
    participant MsgRepo as ChatMessageRepository
    participant LangChain as LangChain4j
    participant Baichuan as 阿里云百炼

    Client->>Controller: POST /ai/chat
    Note over Controller: extractUserId()
    Controller->>RateLimit: tryAcquireWithBurst(userId)
    RateLimit->>RateLimit: Redis限流判断
    alt 限流通过
        RateLimit-->>Controller: true
        Controller->>AiChat: chat(sessionId, userId, content)
        Note over AiChat: @CircuitBreaker + @Retry
        AiChat->>Session: ensureSession(sessionId, userId)
        alt 会话不存在
            Session->>Session: createSession()
        else 会话存在
            Session->>Session: getSession()
        end
        Session-->>AiChat: ChatSession
        AiChat->>AiChat: desensitizer.desensitize(content)
        AiChat->>MsgRepo: saveUserMessage()
        MsgRepo->>MsgRepo: save()
        AiChat->>MsgRepo: findBySessionId()
        MsgRepo-->>AiChat: List<ChatMessage>
        AiChat->>AiChat: buildMessageHistory()
        AiChat->>LangChain: generate(messages)
        LangChain->>Baichuan: API调用
        Baichuan-->>LangChain: 响应
        LangChain-->>AiChat: String response
        AiChat->>MsgRepo: saveAiMessage()
        AiChat-->>Controller: ChatResponse
        Controller-->>Client: 200 OK
    else 限流拒绝
        RateLimit-->>Controller: false
        Controller-->>Client: 429 Too Many Requests
    end
```

### 2.2 流式聊天接口调用链（SSE）

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant Controller as AiController
    participant RateLimit as RateLimitService
    participant AiChat as AiChatService
    participant Session as SessionService
    participant MsgRepo as ChatMessageRepository
    participant LangChain as OpenAiStreamingChatModel
    participant Baichuan as 阿里云百炼

    Client->>Controller: POST /ai/chat/stream
    Controller->>RateLimit: tryAcquireWithBurst(userId)
    alt 限流通过
        RateLimit-->>Controller: true
        Controller->>AiChat: streamChat(sessionId, userId, content, emitter)
        AiChat->>Session: ensureSession(sessionId, userId)
        Session-->>AiChat: ChatSession
        AiChat->>AiChat: desensitizer.desensitize(content)
        AiChat->>MsgRepo: saveUserMessage()
        AiChat->>MsgRepo: findBySessionId()
        MsgRepo-->>AiChat: List<ChatMessage>
        AiChat->>LangChain: generate(messages, callback)
        loop 流式返回Token
            LangChain->>Baichuan: 流式API调用
            Baichuan-->>LangChain: Token
            LangChain->>AiChat: tokenCallback(token)
            AiChat->>Controller: emitter.send(token)
            Controller->>Client: SSE Event: message
        end
        LangChain-->>AiChat: 完成
        AiChat->>Controller: emitter.send(complete)
        Controller->>Client: SSE Event: complete
        AiChat->>MsgRepo: saveAiMessage(fullResponse)
    else 限流拒绝
        Controller->>Client: SSE Event: error
    end
```

---

## 三、模块依赖关系

### 3.1 依赖矩阵

| 模块 | 依赖模块 | 说明 |
|------|----------|------|
| **AiController** | AiChatService, SessionService, RateLimitService, JwtUtil | 接收请求、认证、限流、路由 |
| **AiChatService** | SessionService, ChatMessageRepository, SensitiveDataDesensitizer, LangChain4j | 核心聊天逻辑、熔断降级 |
| **SessionService** | ChatSessionRepository | 会话CRUD操作 |
| **RateLimitService** | RedisTemplate | 分布式限流控制 |
| **JwtUtil** | jjwt库 | Token解析与验证 |
| **SensitiveDataDesensitizer** | 无 | 敏感数据自动脱敏 |
| **AiModelConfig** | LangChain4j | AI模型客户端配置 |

### 3.2 关键方法调用关系

```mermaid
graph LR
    subgraph AiController
        A1[chat]
        A2[streamChat]
        A3[extractUserId]
    end

    subgraph AiChatService
        B1[chat]
        B2[streamChat]
        B3[ensureSession]
        B4[saveUserMessage]
        B5[saveAiMessage]
        B6[buildMessageHistory]
        B7[fallbackChat]
        B8[fallbackStreamChat]
    end

    subgraph SessionService
        C1[createSession]
        C2[getSession]
        C3[listSessions]
    end

    subgraph 工具类
        D1[jwtUtil.extractUserId]
        D2[desensitizer.desensitize]
    end

    A1 --> B1
    A2 --> B2
    A1 --> A3
    A2 --> A3
    A3 --> D1
    
    B1 --> B3
    B1 --> D2
    B1 --> B4
    B1 --> B6
    B1 --> B5
    B1 -. fallback .-> B7
    
    B2 --> B3
    B2 --> D2
    B2 --> B4
    B2 --> B6
    B2 --> B5
    B2 -. fallback .-> B8
    
    B3 --> C1
    B3 --> C2
```

---

## 四、熔断降级机制

### 4.1 熔断器状态机

```mermaid
stateDiagram-v2
    [*] --> CLOSED
    CLOSED --> OPEN: 失败率>50%
    OPEN --> HALF_OPEN: 等待10秒
    HALF_OPEN --> CLOSED: 成功率>50%
    HALF_OPEN --> OPEN: 失败率>50%
    
    note right of OPEN: 触发fallback方法
    note right of HALF_OPEN: 允许3个试探请求
    note right of CLOSED: 正常流量
```

### 4.2 配置参数

| 参数 | 值 | 说明 |
|------|-----|------|
| slidingWindowSize | 100 | 滑动窗口大小 |
| minimumNumberOfCalls | 10 | 最小调用次数 |
| failureRateThreshold | 50 | 失败率阈值(%) |
| waitDurationInOpenState | 10000ms | 熔断等待时间 |
| permittedNumberOfCallsInHalfOpenState | 3 | 半开状态允许调用数 |

---

## 五、安全认证流程

### 5.1 JWT认证流程图

```mermaid
sequenceDiagram
    participant Client as 客户端
    participant Controller as AiController
    participant JwtUtil as JwtUtil
    participant Service as AiChatService

    Client->>Controller: 请求 + Authorization: Bearer <token>
    Controller->>Controller: extractUserId()
    alt Token有效
        Controller->>JwtUtil: extractUserId(token)
        JwtUtil-->>Controller: userId
        Controller->>Service: chat(userId, ...)
        Service-->>Controller: 响应
        Controller-->>Client: 200 OK
    else Token无效/无Token
        Controller->>Controller: 使用request.userId或anonymous
        Controller->>Service: chat(anonymous, ...)
        Service-->>Controller: 响应
        Controller-->>Client: 200 OK（匿名用户）
    end
```

### 5.2 用户ID提取优先级

1. **JWT Token**（优先）：从 `Authorization: Bearer <token>` 头解析
2. **请求参数**：从请求体或URL参数获取 `userId`
3. **匿名用户**：默认值 `anonymous`

---

## 六、数据流向图

```mermaid
flowchart LR
    subgraph 输入层
        A[用户请求] -->|JSON| B[Controller]
    end
    
    subgraph 处理层
        B -->|DTO| C[Service]
        C -->|脱敏| D[SensitiveDataDesensitizer]
        D -->|清洗后| C
        C -->|会话管理| E[SessionService]
        C -->|调用| F[LangChain4j]
    end
    
    subgraph 外部API
        F -->|HTTP| G[阿里云百炼]
        G -->|响应| F
    end
    
    subgraph 持久化层
        C -->|消息| H[(MySQL: chat_messages)]
        E -->|会话| I[(MySQL: chat_sessions)]
        C -->|限流| J[(Redis)]
    end
    
    subgraph 输出层
        C -->|Response| B
        B -->|JSON/SSE| A
    end
```

---

## 七、数据库表设计

### 7.1 chat_sessions（会话表）

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| session_id | VARCHAR(64) | NOT NULL, UNIQUE | 会话唯一标识 |
| user_id | VARCHAR(64) | NOT NULL | 用户ID |
| user_name | VARCHAR(128) | NULL | 用户名称 |
| title | VARCHAR(256) | NULL | 会话标题 |
| status | VARCHAR(32) | NOT NULL | 会话状态(ACTIVE/DELETED) |
| created_at | DATETIME | NOT NULL | 创建时间 |
| updated_at | DATETIME | NULL | 更新时间 |
| deleted | BOOLEAN | NOT NULL | 软删除标志 |

### 7.2 chat_messages（消息表）

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| session_id | VARCHAR(64) | NOT NULL | 关联会话ID |
| message_id | VARCHAR(64) | NOT NULL, UNIQUE | 消息唯一标识 |
| user_id | VARCHAR(64) | NOT NULL | 用户ID |
| message_type | VARCHAR(32) | NOT NULL | 消息类型(USER/AI) |
| content | TEXT | NOT NULL | 消息内容 |
| metadata_json | TEXT | NULL | 元数据JSON |
| created_at | DATETIME | NOT NULL | 创建时间 |
| deleted | BOOLEAN | NOT NULL | 软删除标志 |

### 7.3 knowledge_documents（知识库文档表）

| 字段 | 类型 | 约束 | 说明 |
|------|------|------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 主键 |
| doc_id | VARCHAR(64) | NOT NULL, UNIQUE | 文档唯一标识 |
| user_id | VARCHAR(64) | NOT NULL | 用户ID |
| doc_name | VARCHAR(256) | NOT NULL | 文档名称 |
| doc_type | VARCHAR(32) | NULL | 文档类型 |
| file_path | VARCHAR(512) | NULL | 文件路径 |
| content | LONGTEXT | NULL | 文档内容 |
| chunk_count | INT | NOT NULL | 切分块数 |
| status | VARCHAR(32) | NOT NULL | 状态(UPLOADED/PROCESSED) |
| created_at | DATETIME | NOT NULL | 创建时间 |
| updated_at | DATETIME | NULL | 更新时间 |
| deleted | BOOLEAN | NOT NULL | 软删除标志 |

---

## 八、架构特点总结

| 特性 | 实现方式 | 优势 |
|------|----------|------|
| **高可用性** | Resilience4j熔断降级 | 服务故障时自动降级，返回兜底话术 |
| **高性能** | SSE流式响应 + 异步线程池 | 打字机效果，不阻塞主线程 |
| **安全性** | JWT认证 + 敏感数据脱敏 | 身份隔离，符合《个人信息安全规范》 |
| **可扩展性** | 模块化设计 + 接口抽象 | 易于添加新功能和扩展 |
| **限流保护** | Redis分布式限流 | 防止恶意请求耗尽API额度 |
| **数据持久化** | MySQL + JPA | 会话历史可靠存储，支持多轮对话 |
| **配置灵活** | 环境变量占位符 | 开发/测试/生产环境配置分离 |

---

## 九、关键设计决策

### 9.1 为什么选择LangChain4j？

1. **统一API**：支持多种LLM提供商（OpenAI、阿里云百炼等）
2. **RAG支持**：内置文档加载、切分、向量化能力
3. **流式响应**：原生支持SSE流式输出
4. **Spring集成**：提供Spring Boot Starter，无缝集成

### 9.2 为什么选择Resilience4j？

1. **轻量级**：无外部依赖，性能开销低
2. **注解驱动**：通过注解轻松实现熔断、重试
3. **监控友好**：提供丰富的监控指标

### 9.3 敏感数据脱敏策略

- **身份证号**：保留前6位和后4位，中间8位脱敏
- **手机号**：保留前3位和后4位，中间4位脱敏
- **银行卡号**：保留前4位和后4位，中间部分脱敏
- **邮箱**：保留首尾字符，中间用***替换

---

## 十、部署架构建议

```mermaid
graph TB
    subgraph 生产环境
        A[Nginx负载均衡] --> B[AI服务实例1]
        A --> C[AI服务实例2]
        A --> D[AI服务实例3]
        
        B --> E[(MySQL主库)]
        C --> E
        D --> E
        
        B --> F[(Redis集群)]
        C --> F
        D --> F
        
        B --> G[阿里云百炼API]
        C --> G
        D --> G
    end
    
    subgraph 监控体系
        H[Prometheus] --> B
        H --> C
        H --> D
        I[Grafana] --> H
        J[ELK] --> B
        J --> C
        J --> D
    end
```

**部署建议**：
- 使用 Docker 容器化部署
- Kubernetes 编排管理
- 配置健康检查和自动扩缩容
- 日志集中收集到 ELK
- 指标监控使用 Prometheus + Grafana