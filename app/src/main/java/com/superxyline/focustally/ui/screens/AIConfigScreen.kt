package com.superxyline.focustally.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.superxyline.focustally.service.AiApiMode
import com.superxyline.focustally.service.AiApiProtocol
import com.superxyline.focustally.ui.TransactionViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private data class ApiProfile(val key: String, val url: String, val model: String, val mode: AiApiMode)

private val testHttpClient = OkHttpClient.Builder()
    .callTimeout(45, TimeUnit.SECONDS)
    .readTimeout(40, TimeUnit.SECONDS)
    .build()

/**
 * 连通性测试（v26）：用当前编辑的配置（不必先保存）向模型发送一条最小请求，
 * 返回成功摘要（耗时 / 模型回复）或抛出带原因的异常。
 */
private suspend fun testApiConnection(profile: ApiProfile): String = withContext(Dispatchers.IO) {
    require(profile.key.isNotBlank()) { "请先填写 API Key" }
    require(profile.model.isNotBlank()) { "请先填写模型名称" }
    val body = AiApiProtocol.body(profile.mode, profile.model, "这是一次连通性测试。请只回复两个字：成功")
    val request = AiApiProtocol.request(profile.url, profile.mode, profile.key, body)
    val started = System.currentTimeMillis()
    try {
        testHttpClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    JSONObject(text).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                throw IllegalArgumentException(
                    "HTTP ${response.code}" + (detail?.let { "：$it" } ?: "，请检查 API Key、模型名称与地址")
                )
            }
            val reply = AiApiProtocol.text(text, profile.mode).trim()
            val elapsed = (System.currentTimeMillis() - started) / 1000.0
            "测试成功 · ${profile.model} · 耗时 ${"%.1f".format(elapsed)} 秒 · 模型回复：${reply.take(60).ifBlank { "(空)" }}"
        }
    } catch (e: IllegalArgumentException) {
        throw e
    } catch (e: java.net.SocketTimeoutException) {
        throw IllegalArgumentException("请求超时（45 秒），请检查网络或 API 地址")
    } catch (e: IOException) {
        throw IllegalArgumentException("无法连接 API 服务，请检查地址与网络")
    }
}

@Composable
internal fun AIConfigScreen(viewModel: TransactionViewModel, startWithOcr: Boolean = false) {
    var ocr by rememberSaveable { mutableStateOf(startWithOcr) }
    val analysisKey by viewModel.aiApiKey.collectAsState()
    val analysisUrl by viewModel.aiBaseUrl.collectAsState()
    val analysisModel by viewModel.aiModel.collectAsState()
    val analysisMode by viewModel.aiApiMode.collectAsState()
    val ocrKey by viewModel.ocrApiKey.collectAsState()
    val ocrUrl by viewModel.ocrBaseUrl.collectAsState()
    val ocrModel by viewModel.ocrModel.collectAsState()
    val ocrMode by viewModel.ocrApiMode.collectAsState()
    val analysis = ApiProfile(analysisKey, analysisUrl, analysisModel, analysisMode)
    val recognition = ApiProfile(ocrKey, ocrUrl, ocrModel, ocrMode)
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        TabRow(selectedTabIndex = if (ocr) 1 else 0) {
            Tab(selected = !ocr, enabled = !saving, onClick = { ocr = false }, text = { Text("收支分析") })
            Tab(selected = ocr, enabled = !saving, onClick = { ocr = true }, text = { Text("OCR 识别") })
        }
        key(ocr) {
            val saved = if (ocr) recognition else analysis
            var draft by remember(saved) { mutableStateOf(saved) }
            var message by remember { mutableStateOf<String?>(null) }
            var isError by remember { mutableStateOf(false) }
            var testing by remember { mutableStateOf(false) }
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(if (ocr) "选择支持图片输入的模型。识别时会发送所选图片。" else "运行分析时会发送选定范围的收支汇总。")
                ApiModeSelector(draft.mode) { draft = draft.copy(mode = it); message = null }
                OutlinedTextField(draft.url, { draft = draft.copy(url = it); message = null }, Modifier.fillMaxWidth(), enabled = !saving, singleLine = true, label = { Text("API 地址") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                OutlinedTextField(draft.model, { draft = draft.copy(model = it); message = null }, Modifier.fillMaxWidth(), enabled = !saving, singleLine = true, label = { Text("模型名称") })
                OutlinedTextField(draft.key, { draft = draft.copy(key = it); message = null }, Modifier.fillMaxWidth(), enabled = !saving, singleLine = true, label = { Text("API Key") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                val other = if (ocr) analysis else recognition
                TextButton(enabled = !saving && other.key.isNotBlank(), onClick = { draft = other; message = null }) {
                    Text(if (ocr) "复制收支分析配置" else "复制 OCR 配置")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(enabled = !saving, onClick = {
                        saving = true
                        scope.launch {
                            try {
                                AiApiProtocol.endpoint(draft.url, draft.mode)
                                require(draft.model.isNotBlank()) { "请填写模型名称" }
                                viewModel.saveApiConfig(ocr, draft.key, draft.url, draft.model, draft.mode)
                                isError = false
                                message = "配置已保存"
                            } catch (e: IllegalArgumentException) {
                                isError = true
                                message = e.message ?: "配置无效"
                            } catch (_: IOException) {
                                isError = true
                                message = "无法保存配置，请重试"
                            } finally {
                                saving = false
                            }
                        }
                    }) { Text("保存配置") }
                    OutlinedButton(
                        enabled = !saving && !testing,
                        onClick = {
                            testing = true
                            isError = false
                            message = "测试中…"
                            scope.launch {
                                try {
                                    message = testApiConnection(draft)
                                } catch (e: IllegalArgumentException) {
                                    isError = true
                                    message = e.message ?: "测试失败"
                                } catch (e: Exception) {
                                    isError = true
                                    message = "测试失败：${e.message ?: "未知错误"}"
                                } finally {
                                    testing = false
                                }
                            }
                        },
                    ) {
                        if (testing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (testing) "测试中…" else "测试连接")
                    }
                }
                message?.let { Text(it, color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) }
            }
        }
    }
}
