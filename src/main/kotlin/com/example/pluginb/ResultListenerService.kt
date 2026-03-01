package com.example.pluginb

import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindowManager
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentHashMap
import javax.swing.*

@Service
class ResultListenerService {
    private val log = Logger.getInstance(ResultListenerService::class.java)

    // 存储等待结果的请求
    private val pendingRequests = ConcurrentHashMap<String, CompletableDeferred<Map<String, Any>>>()

    // 上次看到的内容，用于检测变化
    private var lastContent = ""

    // 协程作用域
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    /**
     * 开始监听 PluginA 的工具窗口
     */
    fun startListening(project: Project) {
        scope.launch {
            while (true) {
                try {
                    checkToolWindowContent(project)
                    delay(500) // 每500ms检查一次
                } catch (e: Exception) {
                    log.error("Error checking tool window", e)
                }
            }
        }
        log.info("Started listening to PluginA tool window")
    }

    /**
     * 检查工具窗口内容
     */
    private fun checkToolWindowContent(project: Project) {
        val toolWindow = ToolWindowManager.getInstance(project)
            .getToolWindow("Line Counter") ?: return

        val content = toolWindow.contentManager.contents.firstOrNull()
        val panel = content?.component as? JPanel
        val scrollPane = panel?.getComponent(0) as? JScrollPane
        val textArea = scrollPane?.viewport?.view as? JTextArea

        val currentText = textArea?.text ?: return

        // 如果内容变化了，说明有新的输出
        if (currentText != lastContent) {
            lastContent = currentText

            // 解析新内容
            val result = parseResult(currentText)
            if (result.isNotEmpty()) {
                log.info("Detected new result from PluginA: $result")

                // 通知所有等待的请求
                notifyPendingRequests(result)
            }
        }
    }

    /**
     * 解析 PluginA 的输出文本
     * 格式示例：
     * 📁 文件：C:/path/to/Test.java
     * ──────────────────────
     * 总行数：156 行
     * 代码行：120 行
     * 注释行：24 行
     * 空 行：12 行
     */
    private fun parseResult(text: String): Map<String, Any> {
        val result = mutableMapOf<String, Any>()

        // 提取文件名
        val filePattern = "📁 文件：(.*?)\n".toRegex()
        filePattern.find(text)?.let {
            result["filePath"] = it.groupValues[1].trim()
            result["fileName"] = it.groupValues[1].substringAfterLast("/").substringAfterLast("\\")
        }

        // 提取总行数
        val totalPattern = "总行数：(\\d+)".toRegex()
        totalPattern.find(text)?.let {
            result["totalLines"] = it.groupValues[1].toInt()
        }

        // 提取代码行
        val codePattern = "代码行：(\\d+)".toRegex()
        codePattern.find(text)?.let {
            result["codeLines"] = it.groupValues[1].toInt()
        }

        // 提取注释行
        val commentPattern = "注释行：(\\d+)".toRegex()
        commentPattern.find(text)?.let {
            result["commentLines"] = it.groupValues[1].toInt()
        }

        // 提取空行
        val blankPattern = "空 行：(\\d+)".toRegex()
        blankPattern.find(text)?.let {
            result["blankLines"] = it.groupValues[1].toInt()
        }

        // 添加时间戳
        result["timestamp"] = System.currentTimeMillis()

        return result
    }

    /**
     * 注册一个等待结果的请求
     * @return 请求ID，用于后续获取结果
     */
    fun registerRequest(): String {
        val requestId = java.util.UUID.randomUUID().toString()
        pendingRequests[requestId] = CompletableDeferred()
        log.info("Registered request: $requestId, pending count: ${pendingRequests.size}")
        return requestId
    }

    /**
     * 等待请求的结果
     */
    suspend fun waitForResult(requestId: String, timeout: Long = 10000): Map<String, Any>? {
        val deferred = pendingRequests[requestId] ?: return null

        return try {
            withTimeout(timeout) {
                deferred.await()
            }
        } catch (e: TimeoutCancellationException) {
            log.warn("Request $requestId timed out")
            pendingRequests.remove(requestId)
            null
        }
    }

    /**
     * 通知所有等待的请求
     */
    private fun notifyPendingRequests(result: Map<String, Any>) {
        // 这里可以添加更智能的匹配逻辑
        // 比如根据文件名匹配特定的请求
        val iterator = pendingRequests.iterator()
        while (iterator.hasNext()) {
            val (requestId, deferred) = iterator.next()
            if (!deferred.isCompleted) {
                deferred.complete(result)
                iterator.remove()
                log.info("Notified request: $requestId")
            }
        }
    }

    /**
     * 取消请求
     */
    fun cancelRequest(requestId: String) {
        pendingRequests.remove(requestId)?.cancel()
        log.info("Cancelled request: $requestId")
    }

    companion object {
        fun getInstance(): ResultListenerService = service()
    }
}