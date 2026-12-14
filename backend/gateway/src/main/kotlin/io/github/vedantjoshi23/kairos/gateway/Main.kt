package io.github.vedantjoshi23.kairos.gateway

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import org.slf4j.LoggerFactory
import io.ktor.client.engine.java.Java as ClientJava

/** Starts the gateway on KAIROS_HOST:KAIROS_PORT (default 127.0.0.1:8787), plain HTTP behind nginx's TLS. */
fun main() {
    val config = GatewayConfig.fromEnv()
    val gateway = Gateway(config, ClientJava.create())
    LoggerFactory.getLogger("io.github.vedantjoshi23.kairos.gateway.Main").info("kairos gateway {} on {}:{}", GatewayConfig.VERSION, config.host, config.port)
    embeddedServer(CIO, host = config.host, port = config.port) { gatewayModule(gateway) }.start(wait = true)
}
