package com.fizzflow.music.ui.components

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fizzflow.music.model.LoginProvider
import com.fizzflow.music.model.UserAccount
import com.fizzflow.music.ui.theme.FizzGlassBorder
import com.fizzflow.music.ui.theme.FizzTextMuted
import com.fizzflow.music.ui.theme.FizzTextPrimary
import com.fizzflow.music.ui.theme.FizzTextSecondary
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * 统一登录弹窗：支持 手机号 + 验证码、微信授权、QQ 授权三种方式。
 * 可在「我的」Tab 主动打开，也会在未登录尝试听歌时自动弹出拦截。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginSheet(
    reasonSubtitle: String,
    accentColor: Color,
    onLoginSuccess: (LoginProvider, displayName: String, identifier: String) -> Unit,
    onDismiss: () -> Unit
) {
    var pendingOAuthProvider by remember { mutableStateOf<LoginProvider?>(null) }
    var phoneInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    var generatedDemoCode by remember { mutableStateOf<String?>(null) }
    var countdownSec by remember { mutableIntStateOf(0) }
    var agreedTerms by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(countdownSec) {
        if (countdownSec > 0) {
            delay(1_000L)
            countdownSec -= 1
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E141D),
        contentColor = FizzTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.2f))
                    .border(1.dp, accentColor.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Headphones, contentDescription = null, tint = accentColor, modifier = Modifier.size(30.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "登录云汐音乐",
                style = MaterialTheme.typography.titleLarge,
                color = FizzTextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = reasonSubtitle,
                color = FizzTextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(18.dp))

            AnimatedContent(targetState = pendingOAuthProvider, label = "loginStep") { oauthProvider ->
                if (oauthProvider != null) {
                    OAuthConfirmPanel(
                        provider = oauthProvider,
                        onConfirm = { customName ->
                            val finalName = customName.trim().ifEmpty { "${oauthProvider.label}听歌人" }
                            onLoginSuccess(
                                oauthProvider,
                                finalName,
                                "${oauthProvider.label}账号已绑定"
                            )
                        },
                        onBack = { pendingOAuthProvider = null }
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. 手机号 + 验证码登录
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { raw ->
                                phoneInput = raw.filter { it.isDigit() }.take(11)
                                errorMsg = null
                            },
                            label = { Text("手机号登录") },
                            placeholder = { Text("请输入 11 位中国大陆手机号") },
                            leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = accentColor) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(16.dp),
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
                                    errorMsg = null
                                },
                                label = { Text("6 位验证码") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedButton(
                                onClick = {
                                    if (!UserAccount.isValidChinaPhone(phoneInput)) {
                                        errorMsg = "请输入正确的 11 位手机号"
                                    } else {
                                        val code = "%06d".format(Random.nextInt(100_000, 999_999))
                                        generatedDemoCode = code
                                        countdownSec = 60
                                        errorMsg = null
                                    }
                                },
                                enabled = countdownSec == 0,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(54.dp)
                            ) {
                                Text(
                                    text = if (countdownSec > 0) "${countdownSec}s" else "获取验证码",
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(accentColor.copy(alpha = 0.14f))
                                    .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "本地演示验证码：$demoCode",
                                    color = FizzTextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "一键填入",
                                    color = accentColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { codeInput = demoCode }
                                )
                            }
                        }

                        errorMsg?.let { err ->
                            Text(text = err, color = Color(0xFFFF6B81), fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                when {
                                    !agreedTerms -> errorMsg = "请先勾选同意用户协议与隐私提示"
                                    !UserAccount.isValidChinaPhone(phoneInput) -> errorMsg = "请输入正确的 11 位手机号"
                                    generatedDemoCode == null -> errorMsg = "请先点击「获取验证码」"
                                    codeInput != generatedDemoCode -> errorMsg = "验证码不正确，请核对上方演示验证码"
                                    else -> {
                                        val masked = UserAccount.maskPhone(phoneInput)
                                        onLoginSuccess(
                                            LoginProvider.PHONE,
                                            "手机尾号${phoneInput.takeLast(4)}",
                                            masked
                                        )
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentColor,
                                contentColor = Color(0xFF041014)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text("手机号登录并听歌", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = FizzGlassBorder)
                            Text("  快捷一键登录  ", color = FizzTextMuted, fontSize = 12.sp)
                            HorizontalDivider(modifier = Modifier.weight(1f), color = FizzGlassBorder)
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // 2. 微信 & QQ 快捷登录按钮
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ThirdPartyLoginButton(
                                label = "微信登录",
                                brandColor = Color(LoginProvider.WECHAT.brandColorArgb),
                                icon = Icons.Rounded.ChatBubble,
                                onClick = {
                                    if (!agreedTerms) {
                                        errorMsg = "请先勾选同意用户协议与隐私提示"
                                    } else {
                                        errorMsg = null
                                        pendingOAuthProvider = LoginProvider.WECHAT
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            ThirdPartyLoginButton(
                                label = "QQ 登录",
                                brandColor = Color(LoginProvider.QQ.brandColorArgb),
                                icon = Icons.Rounded.Forum,
                                onClick = {
                                    if (!agreedTerms) {
                                        errorMsg = "请先勾选同意用户协议与隐私提示"
                                    } else {
                                        errorMsg = null
                                        pendingOAuthProvider = LoginProvider.QQ
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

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
                                text = "已阅读并同意个人版账号本地存储说明（后续接入开放平台 AppID 即可切换真实微信/QQ/短信登录）",
                                color = FizzTextMuted,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThirdPartyLoginButton(
    label: String,
    brandColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(brandColor.copy(alpha = 0.18f))
            .border(1.dp, brandColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = brandColor, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label, color = FizzTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
private fun OAuthConfirmPanel(
    provider: LoginProvider,
    onConfirm: (String) -> Unit,
    onBack: () -> Unit
) {
    val brandColor = Color(provider.brandColorArgb)
    var nickname by remember(provider) { mutableStateOf("${provider.label}听歌人") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(brandColor.copy(alpha = 0.1f))
            .border(1.dp, brandColor.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "${provider.label} 授权确认（本地演示）",
            color = brandColor,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
        Text(
            text = "将使用你的 ${provider.label} 身份登录「云汐音乐」，解锁全部在线流行歌曲、歌单收藏与通勤同步。",
            color = FizzTextSecondary,
            fontSize = 13.sp
        )
        OutlinedTextField(
            value = nickname,
            onValueChange = { nickname = it },
            label = { Text("授权显示昵称（可自定义）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TextButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                Text("返回切换方式", color = FizzTextSecondary)
            }
            Button(
                onClick = { onConfirm(nickname) },
                colors = ButtonDefaults.buttonColors(containerColor = brandColor, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1.4f)
            ) {
                Text("确认${provider.label}登录", fontWeight = FontWeight.Bold)
            }
        }
    }
}
