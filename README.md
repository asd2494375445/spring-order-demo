# spring-order-demo

配套 [spring-gate-vault](../spring-gate-vault) 的示例订单服务（Java 17 + Spring Boot 3.2）。

- 默认数据库：**SQLite**（`jdbc:sqlite:./data/app.db`），直接兼容 `spring-gate-vault/gate.ts` 的隔离快照与 `db_query` 断言。
- 可选数据库：**H2 (`MODE=MySQL`)**，启动时加上 `--spring.profiles.active=h2` 即可切换。

## 构建与运行

```bash
# 打包
mvn clean package -DskipTests

# 默认 SQLite 模式启动（端口 8088）
java -jar target/spring-order-demo-1.0-SNAPSHOT.jar

# H2 (MODE=MySQL) 模式启动
java -jar target/spring-order-demo-1.0-SNAPSHOT.jar --spring.profiles.active=h2
```

## 配合 spring-gate-vault 门禁测试

```bash
cd ../spring-gate-vault
bun run gate.ts run \
  --target-dir ../spring-order-demo \
  --target-db ../spring-order-demo/data/app.db
```
