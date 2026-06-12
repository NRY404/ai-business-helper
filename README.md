# AI Business Helper - 独立 AI 助手服务

基于 Java 17 + Spring Boot 3 + LangChain4j 构建的独立 AI 助手服务，支持与阿里云百炼大模型对接，提供流式响应、熔断降级、限流保护等企业级特性。

## 🏗️ 技术栈

| 分类 | 技术 | 版本 |
|------|------|------|
| 语言 | Java | 17 |
| 框架 | Spring Boot | 3.2.x |
| AI SDK | LangChain4j | 0.33.0 |
| 数据库 | MySQL | 8.0+ |
| 缓存 | Redis | 7.0+ |
| 熔断降级 | Resilience4j | 2.2.0 |
| JWT | JJWT | 0.12.5 |

## 📁 项目结构

```
ai-business-helper/
├── src/main/java/com/ainxy/aibusinesshelper/
│   ├── config/          # 配置类
│   │   ├── AiModelConfig.java      # AI模型配置
│   │   ├── AsyncConfig.java        # 异步线程池配置
│   │   ├── RedisConfig.java        # Redis配置
│   │   ├── SecurityConfig.java     # 安全配置
│   │   ├── WebConfig.java          # Web配置
│   │   └── Resilience4jConfig.java # 熔断降级配置
│   ├── controller/      # REST API控制器
│   │   ├── AiController.java       # AI聊天接口
│   │   └── KnowledgeController.java # 知识库接口
│   ├── dto/             # 数据传输对象
│   │   ├── request/ChatRequest.java
│   │   └── response/{ChatResponse, SessionResponse}.java
│   ├── entity/          # 数据库实体
│   │   ├── ChatSession.java        # 会话实体
│   │   ├── ChatMessage.java        # 消息实体
│   │   └── KnowledgeDocument.java  # 知识库文档实体
│   ├── exception/       # 异常处理
│   │   ├── GlobalExceptionHandler.java
│   │   ├── AiServiceUnavailableException.java
│   │   └── RateLimitExceededException.java
│   ├── repository/      # 数据访问层
│   ├── service/         # 业务逻辑层
│   │   ├── AiChatService.java      # AI聊天服务
│   │   ├── SessionService.java     # 会话管理服务
│   │   └── RateLimitService.java   # 限流服务
│   └── util/            # 工具类
│       ├── JwtUtil.java            # JWT工具
│       └── SensitiveDataDesensitizer.java # 敏感数据脱敏
└── src/main/resources/
    └── application.yml  # 配置文件
```

## 🌟 核心特性

### 1. 异步流式响应（SSE）
- 支持 Server-Sent Events (SSE) 协议
- 实现打字机效果，逐字返回 Token
- 长连接保持，实时推送

### 2. 熔断降级机制
- 集成 Resilience4j 熔断器
- 服务不可用时返回兜底话术
- 支持自动重试和状态恢复

### 3. QPS 限流保护
- 基于 Redis 的分布式限流
- 支持 QPS 限制和突发流量控制
- 防止恶意请求耗尽 API 额度

### 4. 敏感数据脱敏
- 自动过滤身份证号、手机号、银行卡号、邮箱
- 符合《个人信息安全规范》要求

### 5. 跨域会话共享
- 支持 JWT Token 认证透传
- 支持同域 Cookie Session 共享
- 用户身份隔离，消息不串扰

## 🔧 配置说明

### 环境变量配置

```bash
# 数据库配置
export DB_USERNAME=admin
export DB_PASSWORD=your_password

# Redis配置
export REDIS_HOST=localhost
export REDIS_PORT=6379

# 阿里云百炼API配置
export BAILIAN_API_KEY=your_api_key
export BAILIAN_API_SECRET=your_api_secret

# JWT密钥
export JWT_SECRET=your_jwt_secret_key

# 限流配置（可选）
export RATE_LIMIT_QPS=10
export RATE_LIMIT_BURST=20
```

### application.yml 关键配置

```yaml
server:
  port: 8080

spring:
  datasource:
    url: jdbc:mysql://localhost:3306/example_db?useUnicode=true&characterEncoding=utf8
    username: ${DB_USERNAME:admin}
    password: ${DB_PASSWORD:password}

ai:
  model:
    type: qwen
    api-key: ${BAILIAN_API_KEY:}
    endpoint: https://dashscope.aliyuncs.com/compatible-mode/v1
    model-name: qwen-max
    temperature: 0.7
    max-tokens: 4096

jwt:
  secret: ${JWT_SECRET:ai-business-helper-secret}
  expiration: 86400000

rate-limit:
  ai:
    qps: ${RATE_LIMIT_QPS:10}
    burst: ${RATE_LIMIT_BURST:20}
```

## 🚀 快速开始

### 环境要求

- JDK 17+
- Maven 3.8+
- MySQL 8.0+
- Redis 7.0+

### 启动步骤

```bash
# 1. 克隆项目
git clone <repository-url>
cd ai-business-helper

# 2. 配置环境变量
export DB_USERNAME=your_db_user
export DB_PASSWORD=your_db_password
export BAILIAN_API_KEY=your_api_key
export BAILIAN_API_SECRET=your_api_secret

# 3. 编译项目
mvn clean package -DskipTests

# 4. 运行服务
java -jar target/ai-business-helper-0.0.1-SNAPSHOT.jar

# 或使用Maven直接运行
mvn spring-boot:run
```

## 📡 API 接口

### AI 聊天接口

#### 普通聊天
```http
POST /ai/chat
Content-Type: application/json

{
  "content": "你好，我想咨询一下产品信息",
  "sessionId": "optional-session-id",
  "userId": "user123",
  "userName": "张三",
  "useKnowledge": false
}
```

#### 流式聊天（SSE）
```http
POST /ai/chat/stream
Content-Type: application/json
Accept: text/event-stream

{
  "content": "请介绍一下你们的服务",
  "sessionId": "optional-session-id",
  "userId": "user123"
}
```

### 会话管理接口

| 接口 | 方法 | 说明 |
|------|------|------|
| `/ai/sessions` | GET | 获取用户会话列表 |
| `/ai/sessions/{sessionId}` | GET | 获取会话详情 |
| `/ai/sessions/{sessionId}/title` | PUT | 更新会话标题 |
| `/ai/sessions/{sessionId}` | DELETE | 删除会话 |
| `/ai/sessions` | DELETE | 删除所有会话 |

### 知识库接口

| 接口 | 方法 | 说明 |
|------|------|------|
| `/knowledge/documents` | POST | 上传文档 |
| `/knowledge/documents` | GET | 获取文档列表 |
| `/knowledge/documents/{docId}` | GET | 获取文档详情 |
| `/knowledge/documents/{docId}` | DELETE | 删除文档 |
| `/knowledge/query` | POST | 查询知识库 |

## 🔒 安全合规

### 数据安全
- 敏感数据自动脱敏（身份证、手机号、银行卡、邮箱）
- JWT Token 安全验证
- SQL 注入防护（JPA 参数化查询）

### 熔断降级策略
- 失败率超过 50% 触发熔断
- 熔断后等待 10 秒重试
- 降级返回预设兜底话术

### 限流策略
- 默认 QPS 限制：10
- 突发流量上限：20
- 超过限制返回 429 状态码

## 📊 监控与日志

### 日志配置

```yaml
logging:
  level:
    root: INFO
    com.ainxy.aibusinesshelper: DEBUG
    org.hibernate.SQL: DEBUG
```

### 熔断事件监控

```java
// 熔断器状态转换日志
CircuitBreaker aiService transitioned from CLOSED to OPEN
CircuitBreaker aiService transitioned from OPEN to HALF_OPEN
CircuitBreaker aiService transitioned from HALF_OPEN to CLOSED
```

## 📝 数据库表结构

### chat_sessions（会话表）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT | 主键 |
| session_id | VARCHAR(64) | 会话ID |
| user_id | VARCHAR(64) | 用户ID |
| user_name | VARCHAR(128) | 用户名 |
| title | VARCHAR(256) | 会话标题 |
| status | VARCHAR(32) | 状态 |
| created_at | DATETIME | 创建时间 |
| updated_at | DATETIME | 更新时间 |

### chat_messages（消息表）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT | 主键 |
| session_id | VARCHAR(64) | 会话ID |
| message_id | VARCHAR(64) | 消息ID |
| user_id | VARCHAR(64) | 用户ID |
| message_type | VARCHAR(32) | 消息类型(USER/AI) |
| content | TEXT | 消息内容 |
| created_at | DATETIME | 创建时间 |

### knowledge_documents（知识库文档表）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT | 主键 |
| doc_id | VARCHAR(64) | 文档ID |
| user_id | VARCHAR(64) | 用户ID |
| doc_name | VARCHAR(256) | 文档名称 |
| doc_type | VARCHAR(32) | 文档类型 |
| content | LONGTEXT | 文档内容 |
| chunk_count | INT | 切分块数 |
| status | VARCHAR(32) | 状态 |

## 🤝 贡献指南

欢迎提交 Issue 和 Pull Request！

### 代码规范

- 遵循 Google Java Style
- 使用 Lombok 简化代码
- 方法注释使用 JavaDoc 格式
- 异常处理使用统一的全局异常处理器

## 📄 许可证

MIT License



**注意**：本服务需配置阿里云百炼 API Key 后方可正常使用。请确保在生产环境中妥善保管敏感配置信息，建议通过环境变量或配置中心注入。