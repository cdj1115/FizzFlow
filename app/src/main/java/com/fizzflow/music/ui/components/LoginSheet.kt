package com.fizzflow.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.fizzflow.music.data.auth.RealAuthRepository
import com.fizzflow.music.model.AvatarPreset
import com.fizzflow.music.model.LoginProvider
import com.fizzflow.music.model.UserAccount
import com.fizzflow.music.ui.theme.FizzGlassBorder
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary
import kotlinx.coroutines.delay
import kotlin.random.Random

private enum class AuthTab(val label: String) {
    JWT_ACCOUNT("云汐 / 开源JWT"),
    GITHUB("GitHub 直连"),
    QQ_PHONE("QQ / 手机号")
}

/**
 * 拟真 + 真实联网多渠道登录弹窗：
 * 1. 云汐 / 开源 JWT：支持本地 Room PBKDF2-HMAC-SHA256 注册/登录 + DummyJSON 真实 JWT 体验账号（emilys / emilyspass）
 * 2. GitHub REST API 直连：输入用户名拉取真实公开头像，或填 PAT 调用 /user 校验
 * 3. QQ / 手机号：实时预览 QQ 官方高清头像 CDN（q1.qlogo.cn）+ 算式校验，及手机号验证码演示流程
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginSheet(
    reasonSubtitle: String,
    accentColor: Color,
    isSubmitting: Boolean,
    externalError: String?,
    onClearError: () -> Unit,
    onJwtLogin: (username: String, password: String) -> Unit,
    onJwtRegister: (username: String, password: String, nickname: String) -> Unit,
    onGitHubLogin: (username: String, pat: String) -> Unit,
    onQqLogin: (qqNumber: String, nickname: String) -> Unit,
    onPhoneLoginSuccess: (LoginProvider, displayName: String, identifier: String) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableStateOf(AuthTab.JWT_ACCOUNT) }
    var agreedTerms by remember { mutableStateOf(true) }
    var localError by remember { mutableStateOf<String?>(null) }

    // Tab 1: 云汐 / DummyJSON JWT
    var isRegisterMode by remember { mutableStateOf(false) }
    var jwtUser by remember { mutableStateOf("") }
    var jwtPass by remember { mutableStateOf("") }
    var jwtNick by remember { mutableStateOf("") }

    // Tab 2: GitHub REST API
    var ghUsername by remember { mutableStateOf("") }
    var ghPat by remember { mutableStateOf("") }

    // Tab 3: QQ + 算式人机校验 / 手机号
    var qqInput by remember { mutableStateOf("") }
    var qqNick by remember { mutableStateOf("") }
    var captchaA by remember { mutableIntStateOf(Random.nextInt(3, 9)) }
    var captchaB by remember { mutableIntStateOf(Random.nextInt(2, 8)) }
    var captchaAnswer by remember { mutableStateOf("") }

    var phoneInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    var generatedDemoCode by remember { mutableStateOf<String?>(null) }
    var countdownSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(countdownSec) {
        if (countdownSec > 0) {
            delay(1_000L)
            countdownSec -= 1
        }
    }

    val shownError = localError ?: externalError

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E141D),
        contentColor = FizzTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.2f))
                    .border(1.dp, accentColor.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Headphones, contentDescription = null, tint = accentColor, modifier = Modifier.size(28.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "登录云汐音乐",
                style = MaterialTheme.typography.titleLarge,
                color = FizzTextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = reasonSubtitle,
                color = FizzTextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 3 渠道分段切换栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                AuthTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (selected) accentColor.copy(alpha = 0.22f) else Color.Transparent)
                            .border(
                                1.dp,
                                if (selected) accentColor.copy(alpha = 0.55f) else Color.Transparent,
                                RoundedCornerShape(11.dp)
                            )
                            .clickable {
                                activeTab = tab
                                localError = null
                                onClearError()
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            color = if (selected) accentColor else FizzTextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (activeTab) {
                AuthTab.JWT_ACCOUNT -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isRegisterMode) "注册本地加密账号 (PBKDF2)" else "账号密码登录 (本地JWT / DummyJSON)",
                                color = FizzTextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isRegisterMode) "去登录" else "注册新账号",
                                color = accentColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    isRegisterMode = !isRegisterMode
                                    localError = null
                                    onClearError()
                                }
                            )
                        }

                        if (!isRegisterMode) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accentColor.copy(alpha = 0.11f))
                                    .border(1.dp, accentColor.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "开源 JWT 体验：emilys / emilyspass",
                                    color = FizzTextPrimary,
                                    fontSize = 11.5.sp
                                )
                                Text(
                                    text = "一键填入",
                                    color = accentColor,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        jwtUser = "emilys"
                                        jwtPass = "emilyspass"
                                        localError = null
                                        onClearError()
                                    }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = jwtUser,
                            onValueChange = {
                                jwtUser = it
                                localError = null
                                onClearError()
                            },
                            label = { Text("用户名") },
                            placeholder = { Text("字母/数字，如 yunxi_user") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = accentColor) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (isRegisterMode) {
                            OutlinedTextField(
                                value = jwtNick,
                                onValueChange = { jwtNick = it },
                                label = { Text("展示昵称（可选）") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        OutlinedTextField(
                            value = jwtPass,
                            onValueChange = {
                                jwtPass = it
                                localError = null
                                onClearError()
                            },
                            label = { Text("密码") },
                            placeholder = { Text("至少 6 位") },
                            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = accentColor) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        AuthSubmitButton(
                            label = if (isRegisterMode) "加密注册并签发 JWT" else "验证登录",
                            accentColor = accentColor,
                            isSubmitting = isSubmitting
                        ) {
                            if (!agreedTerms) {
                                localError = "请先勾选下方说明"
                            } else if (isRegisterMode) {
                                onJwtRegister(jwtUser, jwtPass, jwtNick)
                            } else {
                                onJwtLogin(jwtUser, jwtPass)
                            }
                        }
                    }
                }

                AuthTab.GITHUB -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "直连官方 GitHub REST API 拉取真实头像与账号信息",
                            color = FizzTextSecondary,
                            fontSize = 12.sp
                        )

                        OutlinedTextField(
                            value = ghUsername,
                            onValueChange = {
                                ghUsername = it
                                localError = null
                                onClearError()
                            },
                            label = { Text("GitHub 用户名") },
                            placeholder = { Text("例如 cdj1115") },
                            leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null, tint = Color(0xFF8B5CF6)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = ghPat,
                            onValueChange = {
                                ghPat = it
                                localError = null
                                onClearError()
                            },
                            label = { Text("Personal Access Token（可选）") },
                            placeholder = { Text("填写则调用 /user 实时鉴权") },
                            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = Color(0xFF8B5CF6)) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        AuthSubmitButton(
                            label = "连接 GitHub 账号",
                            accentColor = Color(0xFF8B5CF6),
                            isSubmitting = isSubmitting
                        ) {
                            if (!agreedTerms) {
                                localError = "请先勾选下方说明"
                            } else {
                                onGitHubLogin(ghUsername, ghPat)
                            }
                        }
                    }
                }

                AuthTab.QQ_PHONE -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // QQ 真实高清头像直连预览
                        val validQq = qqInput.matches(Regex("""^[1-9]\d{4,11}$"""))
                        val previewUrl = if (validQq) RealAuthRepository.buildQqAvatarUrl(qqInput) else null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF12B7F5).copy(alpha = 0.08f))
                                .border(1.dp, Color(0xFF12B7F5).copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF101824))
                                    .border(1.5.dp, Color(0xFF12B7F5).copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (previewUrl != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(previewUrl)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "QQ 头像预览",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(48.dp)
                                    )
                                } else {
                                    Icon(Icons.Rounded.Forum, contentDescription = null, tint = Color(0xFF12B7F5), modifier = Modifier.size(22.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (validQq) "已直连 QQ 高清头像" else "输入 QQ 号实时预览真实头像",
                                    color = FizzTextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "通过 q1.qlogo.cn 公开 CDN 实时加载",
                                    color = FizzTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = qqInput,
                                onValueChange = { raw ->
                                    qqInput = raw.filter { it.isDigit() }.take(12)
                                    localError = null
                                },
                                label = { Text("QQ 号") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1.2f)
                            )
                            OutlinedTextField(
                                value = qqNick,
                                onValueChange = { qqNick = it },
                                label = { Text("昵称(可选)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = captchaAnswer,
                                onValueChange = { raw ->
                                    captchaAnswer = raw.filter { it.isDigit() }.take(3)
                                    localError = null
                                },
                                label = { Text("校验：$captchaA + $captchaB = ?") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    when {
                                        !agreedTerms -> localError = "请先勾选下方说明"
                                        !validQq -> localError = "请输入 5–12 位有效 QQ 号"
                                        captchaAnswer.toIntOrNull() != captchaA + captchaB -> {
                                            localError = "算式结果不正确，已刷新"
                                            captchaA = Random.nextInt(3, 9)
                                            captchaB = Random.nextInt(2, 8)
                                            captchaAnswer = ""
                                        }
                                        else -> onQqLogin(qqInput, qqNick)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF12B7F5),
                                    contentColor = Color(0xFF041014)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("QQ 登录", fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = FizzGlassBorder)
                            Text("  或手机号验证码（本地演示）  ", color = FizzTextMuted, fontSize = 11.sp)
                            HorizontalDivider(modifier = Modifier.weight(1f), color = FizzGlassBorder)
                        }

                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { raw ->
                                phoneInput = raw.filter { it.isDigit() }.take(11)
                                localError = null
                            },
                            label = { Text("11 位手机号") },
                            leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = accentColor) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = codeInput,
                                onValueChange = { raw ->
                                    codeInput = raw.filter { it.isDigit() }.take(6)
                                    localError = null
                                },
                                label = { Text("6 位验证码") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    if (!UserAccount.isValidChinaPhone(phoneInput)) {
                                        localError = "请输入正确的 11 位手机号"
                                    } else {
                                        generatedDemoCode = "%06d".format(Random.nextInt(100_000, 999_999))
                                        countdownSec = 60
                                        localError = null
                                    }
                                },
                                enabled = countdownSec == 0,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text(
                                    text = if (countdownSec > 0) "${countdownSec}s" else "获取",
                                    color = if (countdownSec == 0) accentColor else FizzTextMuted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        generatedDemoCode?.let { demoCode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accentColor.copy(alpha = 0.14f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("演示验证码：$demoCode", color = FizzTextPrimary, fontSize = 12.sp)
                                Text(
                                    text = "一键填入",
                                    color = accentColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { codeInput = demoCode }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                when {
                                    !agreedTerms -> localError = "请先勾选下方说明"
                                    !UserAccount.isValidChinaPhone(phoneInput) -> localError = "请输入正确的 11 位手机号"
                                    generatedDemoCode == null -> localError = "请先点击「获取」生成验证码"
                                    codeInput != generatedDemoCode -> localError = "验证码不正确"
                                    else -> onPhoneLoginSuccess(
                                        LoginProvider.PHONE,
                                        "手机尾号${phoneInput.takeLast(4)}",
                                        UserAccount.maskPhone(phoneInput)
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color(0xFF041014)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Text("手机号登录", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            shownError?.let { err ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = err,
                    color = Color(0xFFFF6B81),
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = agreedTerms,
                    onCheckedChange = { agreedTerms = it },
                    colors = CheckboxDefaults.colors(checkedColor = accentColor)
                )
                Text(
                    text = "说明：GitHub API、DummyJSON JWT 与 QQ 头像 CDN 为真实联网公开接口；本地账号采用 Room + PBKDF2 加盐哈希；手机号短信验证码为离线演示模式。",
                    color = FizzTextMuted,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp
                )
            }
        }
    }
}

@Composable
private fun AuthSubmitButton(
    label: String,
    accentColor: Color,
    isSubmitting: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !isSubmitting,
        colors = ButtonDefaults.buttonColors(
            containerColor = accentColor,
            contentColor = Color(0xFF041014)
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        if (isSubmitting) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = Color(0xFF041014)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("正在核验...", fontWeight = FontWeight.Bold)
        } else {
            Text(label, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
        }
    }
}
