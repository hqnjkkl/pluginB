package com.example.pluginb

import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.actionSystem.*
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ide.plugins.PluginManager
import com.intellij.openapi.extensions.PluginId

import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.request.*
import io.ktor.server.routing.*
import io.ktor.http.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.serialization.gson.*
import kotlinx.coroutines.runBlocking
import java.io.File

import com.intellij.openapi.wm.ToolWindowManager
import javax.swing.JPanel

import javax.swing.*

// 定义请求和响应的数据类
data class InvokeRequest(
    val filePath: String,
    val actionId: String = "com.example.plugina.LineCountAction"
)

data class InvokeResponse(
    val success: Boolean,
    val message: String,
    val file: String? = null,
    val actionId: String? = null,
    val pluginInstalled: Boolean? = null
)

@Service
class WebServerService {
    // 改名为 serviceLog，避免与 Ktor 的 log 冲突
    private val serviceLog = Logger.getInstance(WebServerService::class.java)
    // PluginA 的信息
    private val pluginAId = PluginId.getId("com.example.pluginA")
    private val pluginAActionId = "com.example.plugina.LineCountAction"

    private var server: ApplicationEngine? = null
    private val instanceId = java.util.UUID.randomUUID().toString().take(8)

    fun startServer(port: Int = 8080) {
        if (server != null) {
            serviceLog.info("Server already running on port ${port}")
            return
        }

        try {
            serviceLog.info("Starting server on port $port")

            server = embeddedServer(Netty, port = port) {
                install(ContentNegotiation) {
                    gson {
                        setPrettyPrinting()
                        serializeNulls()
                    }
                }

                routing {
                    // 根路径
                    get("/") {
                        call.respondText(
                            "PluginB Web Server (Instance: $instanceId) is running!",
                            ContentType.Text.Plain
                        )
                    }

                    // 健康检查
                    get("/health") {
                        call.respond(mapOf(
                            "status" to "ok",
                            "instance" to instanceId,
                            "port" to port
                        ))
                    }

                    // ✅ 测试接口 - 检查 PluginA 状态
                    get("/api/plugin-a/status") {
                        val isInstalled = isPluginAInstalled()
                        val action = getPluginAAction()

                        call.respond(mapOf(
                            "pluginId" to "com.example.pluginA",
                            "isInstalled" to isInstalled,
                            "actionExists" to (action != null),
                            "actionId" to pluginAActionId
                        ))
                    }

                    // ✅ 核心接口 - 调用 PluginA
                    post("/api/plugin-a/invoke") {
                        try {
                            val request = call.receive<InvokeRequest>()
                            serviceLog.info("Received invoke request: $request")

                            val result = invokePluginA(request.filePath, request.actionId)
                            call.respond(result)

                        } catch (e: Exception) {
                            serviceLog.error("Failed to process request", e)
                            call.respond(InvokeResponse(
                                success = false,
                                message = "Failed to process request: ${e.message}"
                            ))
                        }
                    }
                    post("/api/plugin-a/count-and-wait") {
                        try {
                            val request = call.receive<InvokeRequest>()
                            serviceLog.info("Received count-and-wait request: $request")

                            // 1. 先调用 PluginA
                            val invokeResult = invokePluginA(request.filePath, request.actionId)

                            if (!invokeResult.success) {
                                call.respond(mapOf(
                                    "success" to false,
                                    "message" to invokeResult.message
                                ))
                                return@post
                            }

                            // 2. 注册等待结果的请求
                            val requestId = ResultListenerService.getInstance().registerRequest()

                            // 3. 等待结果（使用协程）
                            val result = runBlocking {
                                ResultListenerService.getInstance().waitForResult(requestId)
                            }

                            if (result != null) {
                                call.respond(mapOf(
                                    "success" to true,
                                    "message" to "PluginA executed successfully",
                                    "data" to result
                                ))
                            } else {
                                call.respond(mapOf(
                                    "success" to false,
                                    "message" to "Timeout waiting for PluginA result"
                                ))
                            }

                        } catch (e: Exception) {
                            serviceLog.error("Failed to process request", e)
                            call.respond(mapOf(
                                "success" to false,
                                "message" to "Failed to process request: ${e.message}"
                            ))
                        }
                    }
                }
            }.apply { start(wait = false) }

            serviceLog.info("✅ Server started on port $port")
            serviceLog.info("Test URLs:")
            serviceLog.info("  GET  http://localhost:$port/api/plugin-a/status")
            serviceLog.info("  POST http://localhost:$port/api/plugin-a/invoke")

        } catch (e: Exception) {
            serviceLog.error("Failed to start server", e)
            server = null
            throw e
        }
    }

    // ✅ 检查 PluginA 是否安装
    private fun isPluginAInstalled(): Boolean {
        return try {
            // 方法1：通过 Action 是否存在来判断（最可靠）
//            getPluginAAction() != null

            // 或者方法2：通过 PluginId 查找（如果要用）
             PluginId.findId("com.example.pluginA") != null
        } catch (e: Exception) {
            false
        }
    }

    // ✅ 获取 PluginA 的 Action
    private fun getPluginAAction(): AnAction? {
        return try {
            ActionManager.getInstance().getAction(pluginAActionId)
        } catch (e: Exception) {
            null
        }
    }

    // ✅ 核心方法：调用 PluginA
    private fun invokePluginA(filePath: String, actionId: String = pluginAActionId): InvokeResponse {
        serviceLog.info("Invoking PluginA with actionId: $actionId, filePath: $filePath")
        // 5. 获取当前打开的项目
        val project = ProjectManager.getInstance().openProjects.firstOrNull()
        if (project == null) {
            return InvokeResponse(
                success = false,
                message = "No open project found"
            )
        }
        // ✅ 关键：先清空工具窗口
        clearToolWindow(project)
        // 1. 检查 PluginA 是否安装
        if (!isPluginAInstalled()) {
            return InvokeResponse(
                success = false,
                message = "Plugin A is not installed. Plugin ID: ${pluginAId.idString}",
                pluginInstalled = false
            )
        }

        // 2. 获取 Action
        val action = ActionManager.getInstance().getAction(actionId)
        if (action == null) {
            return InvokeResponse(
                success = false,
                message = "Action not found: $actionId",
                pluginInstalled = true
            )
        }

        // 3. 检查文件是否存在
        val file = File(filePath)
        if (!file.exists()) {
            return InvokeResponse(
                success = false,
                message = "File not found: $filePath",
                pluginInstalled = true
            )
        }

        // 4. 转换为 VirtualFile
        val virtualFile = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(file)
        if (virtualFile == null) {
            return InvokeResponse(
                success = false,
                message = "Cannot access file: $filePath",
                pluginInstalled = true
            )
        }

        if (project == null) {
            return InvokeResponse(
                success = false,
                message = "No open project found. Please open a project in IDEA first.",
                pluginInstalled = true
            )
        }

        // 6. 创建 DataContext 传递文件信息
        val dataContext = object : DataContext {
            override fun getData(dataId: String): Any? {
                return when (dataId) {
                    CommonDataKeys.PROJECT.`name` -> project
                    CommonDataKeys.VIRTUAL_FILE.`name` -> virtualFile
                    CommonDataKeys.EDITOR.`name` -> null
                    else -> null
                }
            }
        }

        // 7. 创建 ActionEvent
        val event = AnActionEvent.createFromAnAction(
            action,
            null,
            "PluginB-Web",
            dataContext
        )

        // 8. 在 EDT 线程中执行 Action
        var executionError: String? = null
        com.intellij.openapi.application.ApplicationManager.getApplication().invokeAndWait {
            try {
                action.actionPerformed(event)
                serviceLog.info("PluginA action executed successfully")
            } catch (e: Exception) {
                serviceLog.error("PluginA action execution failed", e)
                executionError = e.message
            }
        }

        // 9. 返回结果
        return if (executionError == null) {
            InvokeResponse(
                success = true,
                message = "PluginA invoked successfully",
                file = file.name,
                actionId = actionId,
                pluginInstalled = true
            )
        } else {
            InvokeResponse(
                success = false,
                message = "PluginA execution failed: $executionError",
                file = file.name,
                actionId = actionId,
                pluginInstalled = true
            )
        }
    }

    fun stopServer() {
        server?.stop(1000, 5000)
        server = null
        serviceLog.info("🛑 Server stopped")
    }
    // ✅ 新增：清空工具窗口的方法
    private fun clearToolWindow(project: Project) {
        try {
            val toolWindow = ToolWindowManager.getInstance(project)
                .getToolWindow("Line Counter") ?: return

            val content = toolWindow.contentManager.contents.firstOrNull()
            val panel = content?.component as? JPanel
            val scrollPane = panel?.getComponent(0) as? JScrollPane
            val textArea = scrollPane?.viewport?.view as? JTextArea

            textArea?.text = ""  // 清空内容
            serviceLog.info("Cleared tool window content")
        } catch (e: Exception) {
            serviceLog.error("Failed to clear tool window", e)
        }
    }

    companion object {
        fun getInstance(): WebServerService = service()
    }
}