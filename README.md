# 揭棋项目实现说明

本项目是《揭棋对弈项目 PRD v1.0》的 Java 参考实现，包含 WebSocket 服务器与 Swing/控制台客户端。

## 构建

```bash
mvn -q -DskipTests package
```

产物：`target/jieqi.jar`

## 运行

```bash
# 1) 启动服务器
java -jar target/jieqi.jar server                # 默认端口 8887

# 2) 启动 Swing 客户端
java -jar target/jieqi.jar client                # 默认连 ws://localhost:8887

# 3) 控制台客户端
java -jar target/jieqi.jar cli                   # 同上地址
```

命令行参数：

- `server [--port=8887]`
- `client [--host=localhost --port=8887]`
- `cli     [--host=localhost --port=8887]`

## 目录结构

```
com.jieqi
  ├─ protocol        消息模型与 JSON 编解码、MessageType 分发
  ├─ account         登录/注册与 AccountStore
  ├─ room             房间与匹配管理
  ├─ game            Game 状态机、走子处理、信息差广播
  ├─ domain          Board / Piece / Color / 暗子虚拟身份
  │   ├─ piece
  │   ├─ rule        走法校验器、移动合法性
  │   └─ endgame     将死/困毙/超时/长将长捉/和棋
  ├─ record          棋谱 MoveRecord / GameRecord
  ├─ server          WebSocket 服务端 (JieqiServer / UserSession)
  ├─ client          客户端连接与状态
  │   └─ ui          Swing 棋盘 + Console 交互
  └─ common          公共工具与错误码
```

## 协议

参见 `docs/prd.md`。所有 JSON 消息都必须包含 `messageType` 字段，大小写必须严格一致。
