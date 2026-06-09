# CLAUDE.md

## 项目概述

AI PPT 讲解员 — 用户上传 .pptx 文件，AI 识别内容后生成中文讲解稿并合成语音播报。课程项目，三人协作。

## 技术栈

- 后端：Spring Boot 3.3 + Java 17 + Maven
- 前端：React 18 + Vite + TypeScript（项目根目录 `frontend/`）
- PPT 解析：Apache POI (poi-ooxml + poi-scratchpad)
- 截图渲染：POI Graphics2D 渲染幻灯片为 PNG
- API 文档：Knife4j (OpenAPI 3)
- AI 讲解：DeepSeek API (`deepseek-v4-flash`)
- 截图分析：Qwen Vision API (`qwen3.6-flash`)
- 语音合成：Microsoft Edge TTS

## 构建与运行

```bash
# 后端
./mvnw spring-boot:run          # 开发模式（带 devtools 热重载）
./mvnw test                     # 运行测试

# 前端
cd frontend && npm install && npm run dev
```

后端默认 `http://localhost:8080`，前端 `http://localhost:5173`。

**Knife4j 接口文档**: 启动后端后访问 `http://localhost:8080/doc.html`，可在页面上直接调试所有 API。

## 项目结构

```
PPT Reader/
├── src/main/java/cn/edu/zju/chen/
│   ├── PptReaderApplication.java    # Spring Boot 入口 + .env 加载
│   ├── config/CorsConfig.java       # CORS 配置
│   ├── controller/
│   │   ├── PptController.java       # PPT 上传 + 幻灯片查询
│   │   ├── NarrationController.java # 讲解生成 + 语音获取
│   │   └── GlobalExceptionHandler.java
│   ├── model/
│   │   ├── Slide.java               # 幻灯片（含 screenshotDescription）
│   │   ├── PptTask.java             # 任务（含 filePath）
│   │   ├── Narration.java           # 讲解稿
│   │   └── ApiResponse.java         # 统一响应
│   └── service/
│       ├── PptParserService.java    # POI 解析 + 文件保存 + 截图渲染
│       ├── PptTaskStore.java        # 内存存储
│       ├── DeepSeekService.java     # AI 讲解稿生成
│       ├── ImageRecognitionService.java  # 截图视觉分析
│       └── EdgeTtsService.java      # 语音合成
├── frontend/                        # React 前端
│   └── src/
│       ├── pages/UploadPage.tsx     # 上传页
│       ├── pages/PresentPage.tsx    # 演播台（三栏 + 音频）
│       ├── types.ts                 # 类型定义
│       └── api.ts                   # API 封装
├── docs/                            # 团队文档
└── pom.xml
```

## 团队分工

| 成员 | 模块 | 关键类 |
|---|---|---|
| A | PPT 解析 + REST API | `PptController`, `PptParserService`, `Slide` |
| B | AI 讲解 + 截图分析 + TTS | `DeepSeekService`, `ImageRecognitionService`, `EdgeTtsService` |
| C | React 前端 | `UploadPage`, `PresentPage` |

详见 `docs/分工文档.md`。

## API 接口约定

```
POST /api/ppt/upload          → { id, slides: [{index, title, content, notes, screenshotDescription}] }
GET  /api/ppt/{id}/slides     → 同上 slides 数组
POST /api/ppt/{id}/narrate?vision=true/false → { fullScript, slideScripts: [...] }
GET  /api/ppt/{id}/audio      → audio/mpeg 二进制
```

- `vision=true` 时，后端会渲染每页幻灯片为 PNG 截图，送 Qwen Vision 分析公式/图表，结果存入 `screenshotDescription`
- `vision=false` 时跳过截图分析，仅文本生成讲解稿

## 配置管理

**所有配置通过 `.env` 文件管理，不在代码中硬编码密钥或敏感信息。**

### .env 变量清单

| 变量名 | 说明 | 示例 |
|---|---|---|
| `DEEPSEEK_API_KEY` | DeepSeek API 密钥 | `sk-xxxx` |
| `DEEPSEEK_BASE_URL` | DeepSeek API 地址 | `https://api.deepseek.com` |
| `VISION_API_KEY` | Qwen Vision API 密钥（截图分析用） | `sk-xxxx` |
| `VISION_API_URL` | Vision API 地址 | `https://dashscope.aliyuncs.com/compatible-mode/v1` |
| `VISION_MODEL` | Vision 模型名 | `qwen3.6-flash` |
| `UPLOAD_DIR` | PPT 文件上传目录 | `./uploads` |
| `AUDIO_DIR` | 音频输出目录 | `./audio` |

### 安全约定

- `.env` **已加入 `.gitignore`**，不会被提交到 Git
- `.env.example` 提供模板（不含真实密钥），可安全提交

## 关键流程

1. **上传**：MultipartFile → 保存到 uploadDir → POI 解析文本 → PptTask 存入 TaskStore
2. **截图分析**：`renderSlide(filePath, index)` → PNG base64 → Qwen Vision → `screenshotDescription`
3. **讲解生成**：slides + screenshotDescription → DeepSeek prompt → Narration
4. **语音合成**：narration.fullScript → Edge TTS → MP3 → 前端轮询就绪 → `<audio>` 播放

## 当前状态

所有核心功能已完成：PPT 解析、截图视觉分析、DeepSeek 讲解生成、Edge TTS 语音合成、React 前端三栏演播台。音频轮询已修复，支持进度条拖动。
