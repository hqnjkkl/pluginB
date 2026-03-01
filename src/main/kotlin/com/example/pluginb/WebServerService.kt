package com.example.pluginb

import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.Logger
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.request.*  // ✅ 这个包很重要！提供 receiveText()
import io.ktor.server.routing.*
import io.ktor.http.*

@Service
class WebServerService {
    private val log = Logger.getInstance(WebServerService::class.java)

    private var server: ApplicationEngine? = null
    private val instanceId = java.util.UUID.randomUUID().toString().take(8)

    fun startServer(port: Int = 8080) {
        if (server != null) {
            log.info("Server already running")
            return
        }

        try {
            log.info("Starting server on port $port")

            server = embeddedServer(Netty, port = port) {
                routing {
                    get("/") {
                        call.respondText(
                            "PluginB Web Server (Instance: $instanceId) is running!",
                            ContentType.Text.Plain
                        )
                    }

                    get("/health") {
                        call.respond(mapOf(
                            "status" to "ok",
                            "instance" to instanceId,
                            "port" to port
                        ))
                    }

                    get("/test") {
                        call.respond(mapOf(
                            "message" to "Hello from PluginB",
                            "instance" to instanceId
                        ))
                    }

                    post("/echo") {
                        // ✅ receiveText() 现在可用
                        val text = call.receiveText()
                        call.respond(mapOf(
                            "received" to text,
                            "length" to text.length
                        ))
                    }
                }
            }.apply { start(wait = false) }

            log.info("✅ Server started on port $port")
            log.info("Try: http://localhost:$port/")

        } catch (e: Exception) {
            log.error("Failed to start server", e)
            server = null
            throw e
        }
    }

    fun stopServer() {
        server?.stop(1000, 5000)
        server = null
        log.info("🛑 Server stopped")
    }

    fun isRunning(): Boolean = server != null

    fun getInstanceId(): String = instanceId

    companion object {
        fun getInstance(): WebServerService = service()
    }
}