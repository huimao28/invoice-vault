package com.huimaotech.invoicevault

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun SettingsHome(email: String, ruleCount: Int, vm: VaultVm, onOpen: (SettingsRoute) -> Unit) {
    val context = LocalContext.current
    SettingsWidthContainer {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("设置", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
                Text("管理数据、备份与应用信息", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SettingsSection("数据与备份") {
                SettingsRow(Icons.Rounded.CloudSync, "WebDAV", SettingsSummary.webDav(vm.webDavConfig.serverUrl, vm.webDavLastStatus), SettingsSemanticColor.WEBDAV_BLUE) { onOpen(SettingsRoute.WEBDAV) }
                HorizontalDivider(Modifier.padding(start = 88.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SettingsRow(Icons.Rounded.Email, "导出与邮件", SettingsSummary.email(email), SettingsSemanticColor.EXPORT_TEAL) { onOpen(SettingsRoute.EXPORT_EMAIL) }
                HorizontalDivider(Modifier.padding(start = 88.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SettingsRow(Icons.Rounded.Category, "商家分类规则", SettingsSummary.categoryRules(ruleCount), SettingsSemanticColor.RULES_INDIGO) { onOpen(SettingsRoute.CATEGORY_RULES) }
            }
            SettingsSection("应用") {
                SettingsRow(Icons.Rounded.Security, "隐私与数据", "本地优先、权限与联网说明", SettingsSemanticColor.PRIVACY_PURPLE) { onOpen(SettingsRoute.PRIVACY) }
                HorizontalDivider(Modifier.padding(start = 88.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SettingsRow(Icons.Rounded.Info, "关于发票匣", "版本 ${BuildConfig.VERSION_NAME}", SettingsSemanticColor.ABOUT_ORANGE) { onOpen(SettingsRoute.ABOUT) }
            }
            SettingsSection("开发者与支持") {
                SettingsRow(Icons.Rounded.Code, "GitHub", ExternalLinks.host(ExternalLinks.GITHUB), SettingsSemanticColor.GITHUB_BLUE, external = true) { safeOpenExternal(context, ExternalLinks.GITHUB) { vm.message = it } }
                HorizontalDivider(Modifier.padding(start = 88.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SettingsRow(Icons.Rounded.Language, "官方网站", ExternalLinks.host(ExternalLinks.WEBSITE), SettingsSemanticColor.WEBSITE_TEAL, external = true) { safeOpenExternal(context, ExternalLinks.WEBSITE) { vm.message = it } }
                HorizontalDivider(Modifier.padding(start = 88.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SponsorSettingsRow { safeOpenExternal(context, ExternalLinks.SPONSOR) { vm.message = it } }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SettingsWidthContainer(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.fillMaxWidth().widthIn(max = 760.dp).padding(horizontal = 20.dp, vertical = 18.dp),
            content = content
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(title, Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) { Column(content = content) }
    }
}

private data class SemanticIconColors(val container: Color, val content: Color)

@Composable
private fun semanticIconColors(semantic: SettingsSemanticColor): SemanticIconColors {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    return when (semantic) {
        SettingsSemanticColor.WEBDAV_BLUE, SettingsSemanticColor.GITHUB_BLUE -> if (dark) SemanticIconColors(Color(0xFF163B65), Color(0xFFA8C7FA)) else SemanticIconColors(Color(0xFFD7E6FF), Color(0xFF185ABC))
        SettingsSemanticColor.EXPORT_TEAL, SettingsSemanticColor.WEBSITE_TEAL -> if (dark) SemanticIconColors(Color(0xFF123F3B), Color(0xFF80D5CC)) else SemanticIconColors(Color(0xFFC9F2EB), Color(0xFF006B60))
        SettingsSemanticColor.RULES_INDIGO -> if (dark) SemanticIconColors(Color(0xFF2B3568), Color(0xFFBFC8FF)) else SemanticIconColors(Color(0xFFDFE3FF), Color(0xFF3949AB))
        SettingsSemanticColor.PRIVACY_PURPLE -> if (dark) SemanticIconColors(Color(0xFF432A64), Color(0xFFD7BAFF)) else SemanticIconColors(Color(0xFFEBDDFF), Color(0xFF7041A3))
        SettingsSemanticColor.ABOUT_ORANGE, SettingsSemanticColor.SPONSOR_ORANGE -> if (dark) SemanticIconColors(Color(0xFF593315), Color(0xFFFFC48A)) else SemanticIconColors(Color(0xFFFFE0C2), Color(0xFF9A4E00))
    }
}

@Composable
private fun SettingsRow(icon: ImageVector, title: String, summary: String, semantic: SettingsSemanticColor, external: Boolean = false, onClick: () -> Unit) {
    val colors = semanticIconColors(semantic)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(Modifier.size(52.dp), shape = RoundedCornerShape(18.dp), color = colors.container) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(28.dp), tint = colors.content) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
        Icon(if (external) Icons.Rounded.OpenInNew else Icons.Rounded.ChevronRight, if (external) "在外部打开" else null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SponsorSettingsRow(onClick: () -> Unit) {
    val colors = semanticIconColors(SettingsSemanticColor.SPONSOR_ORANGE)
    Surface(
        Modifier.fillMaxWidth().padding(10.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = colors.container
    ) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(Icons.Rounded.Favorite, null, Modifier.size(30.dp), tint = colors.content)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Sponsor", style = MaterialTheme.typography.titleMedium, color = colors.content)
                Text("支持持续开发 · ${ExternalLinks.host(ExternalLinks.SPONSOR)}", style = MaterialTheme.typography.bodyMedium, color = colors.content.copy(alpha = .82f))
            }
            Icon(Icons.Rounded.OpenInNew, "在外部打开", tint = colors.content)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportEmailScreen(email: String, onEmail: (String) -> Unit, onExport: () -> Unit, onShare: () -> Unit, onBack: () -> Unit) {
    var draft by rememberSaveable(email) { mutableStateOf(email) }
    Scaffold(
        topBar = { TopAppBar(title = { Text("导出与邮件") }, navigationIcon = { BackButton(onBack) }) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.fillMaxWidth().widthIn(max = 720.dp).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                SettingsSection("默认收件人") {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it; onEmail(it) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("默认收件邮箱") },
                            supportingText = { Text("可留空；打开邮件应用后仍可修改收件人") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                        )
                    }
                }
                SettingsSection("导出") {
                    ActionRow(Icons.Rounded.FolderZip, "导出 ZIP", "保存 CSV 与全部原文件", onExport)
                    HorizontalDivider(Modifier.padding(start = 80.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    ActionRow(Icons.Rounded.AttachEmail, "生成附件并打开邮件", "创建 ZIP 并交给系统邮件或分享应用", onShare)
                }
                SettingsSection("说明") {
                    Text(
                        "导出文件由你选择保存位置。发票匣只会创建附件并打开系统选择界面，不会在后台发送邮件。若目标应用不可用或文件创建失败，会显示错误而不会退出。",
                        Modifier.padding(20.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, summary: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 76.dp).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(icon, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium); Text(summary, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Icon(Icons.Rounded.ChevronRight, null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyDataScreen(onBack: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text("隐私与数据") }, navigationIcon = { BackButton(onBack) }) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.fillMaxWidth().widthIn(max = 720.dp).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                PrivacyBlock(Icons.Rounded.PhoneAndroid, "本地存储", "发票原件、识别结果和数据库默认保存在本机应用专属空间。卸载应用会删除这些数据，请按需导出或备份。")
                PrivacyBlock(Icons.Rounded.CloudSync, "WebDAV 主动联网", "应用仅在你配置 WebDAV 并主动测试、备份、刷新或恢复时访问对应服务器；不提供后台自动同步。")
                PrivacyBlock(Icons.Rounded.EnhancedEncryption, "凭据加密", "WebDAV 用户名和密码使用 Android Keystore 保护的加密密钥保存；清除 WebDAV 配置会同时移除本机密钥。")
                PrivacyBlock(Icons.Rounded.VisibilityOff, "无广告与分析", "应用未集成广告或用户行为分析 SDK。端侧文字识别不要求上传发票内容。")
                PrivacyBlock(Icons.Rounded.AdminPanelSettings, "权限用途", "网络权限仅用于用户主动操作的 WebDAV。导入与导出通过 Android 存储访问框架（SAF）选择文件，不申请读取全部文件权限。")
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PrivacyBlock(icon: ImageVector, title: String, body: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer) { Icon(icon, null, Modifier.padding(12.dp).size(28.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text(title, style = MaterialTheme.typography.titleLarge); Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryRulesScreen(
    rules: List<MerchantCategoryRule>,
    onUpdate: (MerchantCategoryRule, Category) -> Unit,
    onDelete: (MerchantCategoryRule) -> Unit,
    onBack: () -> Unit
) {
    var editingRule by remember { mutableStateOf<MerchantCategoryRule?>(null) }
    var deletingRule by remember { mutableStateOf<MerchantCategoryRule?>(null) }
    Scaffold(
        topBar = { TopAppBar(title = { Text("商家分类规则") }, navigationIcon = { BackButton(onBack) }) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding), contentAlignment = Alignment.TopCenter) {
            if (rules.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().widthIn(max = 520.dp).padding(36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Icon(Icons.Rounded.Category, null, Modifier.padding(18.dp).size(36.dp))
                    }
                    Text("还没有商家分类规则", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "在发票详情中手动选择分类并勾选“以后将此销售方自动归为所选分类”，就会在这里显示，方便随时调整或删除。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxWidth().widthIn(max = 760.dp).fillMaxHeight(),
                    contentPadding = PaddingValues(20.dp, 18.dp, 20.dp, 36.dp)
                ) {
                    item(key = "hint") {
                        Text(
                            "共 ${rules.size} 条规则，点击可更换默认分类，新导入或重新自动分类的同销方发票会优先套用这些规则。",
                            Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    itemsIndexed(rules, key = { _, r -> r.normalizedSeller }) { index, rule ->
                        val cat = Category.fromId(rule.categoryId)
                        val colors = CategoryColors(cat)
                        val shape = when {
                            rules.size == 1 -> RoundedCornerShape(30.dp)
                            index == 0 -> RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                            index == rules.lastIndex -> RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp)
                            else -> RoundedCornerShape(0.dp)
                        }
                        Surface(Modifier.fillMaxWidth(), shape = shape, color = MaterialTheme.colorScheme.surfaceContainer) {
                            Column {
                                if (index > 0) HorizontalDivider(Modifier.padding(start = 74.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 76.dp).clickable { editingRule = rule }.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Surface(shape = RoundedCornerShape(18.dp), color = colors.container) {
                                        Icon(cat?.let(::categoryIcon) ?: Icons.Rounded.Category, cat?.title ?: "未分类", Modifier.padding(12.dp).size(24.dp), tint = colors.content)
                                    }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(rule.sellerDisplay.ifBlank { rule.normalizedSeller }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${cat?.title ?: "未知分类"} · 匹配键：${rule.normalizedSeller}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton({ deletingRule = rule }) {
                                        Icon(Icons.Rounded.DeleteOutline, "删除规则", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingRule?.let { rule ->
        ModalBottomSheet(onDismissRequest = { editingRule = null }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("更改商家默认分类", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(rule.sellerDisplay.ifBlank { rule.normalizedSeller }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(132.dp),
                    modifier = Modifier.heightIn(max = 420.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(Category.entries.size) { i ->
                        val c = Category.entries[i]
                        val colors = CategoryColors(c)
                        val selected = rule.categoryId == c.id
                        Surface(
                            onClick = { editingRule = null; onUpdate(rule, c) },
                            shape = RoundedCornerShape(18.dp),
                            color = colors.container,
                            contentColor = colors.content,
                            border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.accent.copy(alpha = .35f)),
                            modifier = Modifier.heightIn(min = 64.dp)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Surface(shape = RoundedCornerShape(12.dp), color = colors.accent.copy(alpha = .16f)) {
                                    Icon(categoryIcon(c), null, Modifier.padding(8.dp).size(22.dp), tint = colors.content)
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(c.title, Modifier.weight(1f))
                                if (selected) Icon(Icons.Rounded.Check, "当前分类", tint = colors.accent)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    deletingRule?.let { rule ->
        AlertDialog(
            onDismissRequest = { deletingRule = null },
            icon = { Icon(Icons.Rounded.DeleteOutline, "删除规则") },
            title = { Text("删除这条商家规则？") },
            text = { Text("删除“${rule.sellerDisplay.ifBlank { rule.normalizedSeller }}”后，已保存的发票分类不会改变，但后续新导入的同销方发票将恢复自动识别分类。") },
            confirmButton = {
                Button(
                    { deletingRule = null; onDelete(rule) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("删除") }
            },
            dismissButton = { TextButton({ deletingRule = null }) { Text("取消") } }
        )
    }
}

@Composable
fun BackButton(onBack: () -> Unit) {
    IconButton(onBack, Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) { Icon(Icons.Rounded.ArrowBack, "返回") }
}
