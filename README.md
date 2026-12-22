# 发票匣

<p align="center"><img src="docs/icon.png" width="160" alt="发票匣图标"></p>（InvoiceVault）

本地优先的 Android 发票归档、识别、检索与备份工具。应用 ID：`com.huimaotech.invoicevault`。

> [!IMPORTANT]
> 发票通常包含姓名、公司、税号、账号等敏感信息。InvoiceVault 默认在设备本地处理和保存数据；只有用户主动配置 WebDAV、导出或分享时，数据才会离开应用私有目录。

## 功能

- 导入 PDF、XML 与图片发票（JPG/PNG/WebP），提取号码、日期、购销方、税号、商品明细与金额
- 中文 OCR、PDF 文本层与电子发票 XML 离线解析
- 本地 Room 数据库、重复检测、多维搜索、商家分类规则管理与原件预览
- 概览时间周期切换、月度趋势柱状图、分类占比统计与多条件筛选排序
- 报销工作流：未报销/已报销/个人留存状态、报销批次标签、多选批量操作
- 支持全量或按勾选导出 CSV/ZIP，以及生成 A4 二合一报销打印 PDF（含汇总清单页）
- WebDAV 加密凭据、完整备份、校验与恢复
- 支持浅色/深色界面及大屏布局

## 截图

正式截图将在首个公开 Release 后补充。

<!-- screenshots/overview.png -->
<!-- screenshots/detail.png -->
<!-- screenshots/settings.png -->

## 支持格式

- PDF（优先读取文本层，必要时 OCR）
- JPEG、PNG、WebP 等 Android 可解码图片
- 电子发票 XML

识别结果可能受票面布局、扫描质量和 OCR 模型影响；重要字段请人工核对。本项目不是财税、会计或报销合规服务。

## 构建

要求 JDK 17、Android SDK Platform 34、Build Tools 35.0.0。项目因本地 ARM 构建工具限制保持 `compileSdk 34`，但清单目标为 `targetSdk 37`。

```bash
printf 'sdk.dir=/path/to/android-sdk\n' > local.properties
./gradlew testDebugUnitTest assembleDebug
```

### Release 签名

签名材料不得提交。优先使用环境变量 `INVOICE_VAULT_SIGNING_PROPERTIES` 指向外部文件；Minis 构建环境也会读取 `/var/minis/shared/invoice-vault-signing/signing.properties`，其他环境回退到 `~/.invoice-vault/signing.properties`：

```properties
storeFile=/absolute/path/to/release.keystore
storePassword=CHANGE_ME
keyAlias=invoice-vault-release
keyPassword=CHANGE_ME
```

```bash
./gradlew lintRelease assembleRelease bundleRelease
```

若配置文件不存在，Gradle 不加载发布签名；正式分发前必须使用独立私钥签名并验证。

## WebDAV

在“设置 → WebDAV”中填写 HTTPS 服务地址、用户名、应用专用密码和远端目录。凭据使用 Android Keystore 保护；备份包包含数据库和用户原件，应将 WebDAV 账户视为敏感资产。仅在明确了解风险时使用 HTTP。

## 隐私与安全

- 默认不上传发票或识别文本
- 数据库及原件位于应用私有存储
- WebDAV、导出、分享均由用户主动触发
- 卸载应用可能删除本地数据，请先完成可信备份
- 开源仓库仅包含完全虚构的合成测试数据

## 限制

- 不保证所有地区、版式或加密 PDF 均可识别
- OCR 与字段解析可能出错，不能替代人工复核
- WebDAV 兼容性取决于服务端实现
- 备份密码、服务器权限与终端安全由用户自行管理

## 下载

稳定版本请从 GitHub **Releases** 页面下载对应版本的 `InvoiceVault-v*.apk`，并核对同页 `SHA256SUMS*.txt`。不要从不可信第三方来源安装。

v1.0.0 起正式应用 ID 为 `com.huimaotech.invoicevault`。应用 ID 从旧测试标识变更后，Android 会将其视为全新的应用，旧标识应用的数据与本版本不会自动共享或迁移；安装前请按需从旧应用导出备份。

## 参与贡献

请先阅读 [CONTRIBUTING.md](CONTRIBUTING.md)。提交 Issue 时不得附带真实发票、税号、账号、邮箱、WebDAV 凭据或其他个人信息。

## 许可

Copyright 2026 Kobby Li

以 [Apache License 2.0](LICENSE) 开源。第三方组件遵循其各自许可。
