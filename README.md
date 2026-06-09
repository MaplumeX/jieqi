# 揭棋对弈程序

这是一个基于 TCP Socket 和 JSON 行协议的揭棋真人对弈程序。

## 编译

```bash
mvn package
```

## 运行服务器

```bash
java -jar target/jieqi-1.0-SNAPSHOT.jar server 8888
```

服务器会等待客户端登录并发送匹配请求，匹配满两人后进入准备阶段。服务器负责随机生成暗子真实身份、校验着法、计时、广播结果，并在 `target/records` 下保存棋谱。

坐标与棋谱采用 PRD 约定：从左到右为 `a` 到 `i`，从上到下为 `9` 到 `0`，先手方在棋盘下方。

## 运行客户端

打开两个终端分别运行：

```bash
java -jar target/jieqi-1.0-SNAPSHOT.jar client localhost 8888 user1
java -jar target/jieqi-1.0-SNAPSHOT.jar client localhost 8888 user2
```

连接后先自动登录；输入 `match` 开始匹配，匹配成功后可输入 `first` 或 `second` 请求先后手，再输入 `ready` 准备开局。

## 运行图形化客户端

先启动服务器：

```bash
java -jar target/jieqi-1.0-SNAPSHOT.jar server 8888
```

然后分别打开两个图形化客户端：

```bash
java -jar target/jieqi-1.0-SNAPSHOT.jar gui localhost 8888 user1
java -jar target/jieqi-1.0-SNAPSHOT.jar gui localhost 8888 user2
```

图形化客户端支持登录、注册、匹配、选择先后手、准备、显示棋盘、点击棋子走子或翻子、认输、心跳和查看服务器消息。操作方式：

- 输入主机、端口、用户、密码和可选昵称后点击登录或注册。
- 登录成功后点击匹配。
- 匹配成功后可点击先手或后手，再点击准备。
- 点击己方棋子选中。
- 再点击目标位置移动。
- 对暗子再次点击同一位置表示原地翻子。

客户端命令：

```text
match
first
second
ready
move b2 b3
flip b2
ping
resign
quit
```

客户端会先根据本地可见棋盘拦截明显错误着法；服务器仍是最终裁判。

## JSON 协议

客户端也可以直接发送 JSON 行消息：

```json
{"messageType":"Login","userId":"user1","password":""}
{"messageType":"startMatch"}
{"messageType":"Ready"}
{"messageType":"move","fromX":"b","fromY":2,"toX":"b","toY":3,"isFlip":false}
{"messageType":"move","fromX":"b","fromY":2,"toX":"b","toY":2,"isFlip":true}
{"messageType":"Resign"}
{"messageType":"ping","timestamp":1712345678901}
```

服务器会广播 `gameStart`、`moveResult`、`gameOver`、`timeout` 等消息。暗子第一次移动或原地翻子后，服务器会在顶层 `flipResult` 返回实际翻出的棋子类型；`moveResult.move` 使用 `fromX/fromY/toX/toY/isFlip` 字段。`gameStart` 和 `moveResult` 会带有当前 `turn` 字段，便于客户端同步轮次。
