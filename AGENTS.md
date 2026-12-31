---
description: spring-order-demo 微服务架构、API、数据库与协作规范
---

# spring-order-demo 开发规范

## 协作与发布约束
- **默认仅修改本地代码**：非大版本更新不要自动跑全量门禁验证，未经明确要求不要执行 `git push` 或部署/更新公网 Cloud Run 控制台。
- 仅当用户明确说 **「更新版本」** 时，按 `spring-gate-release` 技能执行打包、全量 H2 门禁、`git push` 与云端部署。

## 架构与接口规范
- **四层架构**：所有微服务（`order-service`、`inventory-service`、`coupon-service`）统一保持 `controller/`、`service/`、`repository/`、`model/` 分层。
- **全 POST + JSON Body**：所有业务与查询接口统一使用 `POST` 请求，参数全部放在 JSON 请求体中，禁止在 URL 中携带路径参数或查询参数。

## 数据库与并发事务规范
- **默认数据库**：全部业务库默认使用 **H2（`MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;AUTO_SERVER=TRUE`）**。
- **基础审计字段**：每张业务表必须包含 `created_at`、`updated_at`、`version`；`INSERT` 写入初始值，`UPDATE` 同步刷新 `updated_at` 并执行 `version = version + 1`。
- **并发与事务**：库存扣减、优惠券核销使用原子条件更新（`WHERE ... AND stock >= ?`），订单状态流转使用乐观锁（`WHERE id = ? AND version = ? AND status = ...`），跨表失败必须在 `@Transactional` 内完整回滚（含 `outbox_events`）。
