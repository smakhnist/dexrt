package com.aa.dexrt.service.blockchain;

import com.aa.dexrt.util.ThreadUtil;
import lombok.extern.slf4j.Slf4j;
import org.web3j.protocol.websocket.WebSocketClient;
import org.web3j.protocol.websocket.WebSocketService;

import java.net.ConnectException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
public class BlockchainWebsocketHelper {

    private final WebSocketClient webSocketClient;
    private final WebSocketService webSocketService;
    private final ExecutorService executorService;
    private final int reconnectTimeoutSeconds;
    private boolean isReconnecting = false;

    public BlockchainWebsocketHelper(WebSocketClient webSocketClient, WebSocketService webSocketService, int reconnectTimeoutSeconds) {
        this.webSocketClient = webSocketClient;
        this.webSocketService = webSocketService;
        this.reconnectTimeoutSeconds = reconnectTimeoutSeconds;
        this.executorService = Executors.newSingleThreadExecutor();
    }

    public void onClose() {
        if (!isReconnecting) {
            log.warn("Websocket connection closed. Attempt to reconnect");
            executorService.execute(() -> {
                isReconnecting = true;
                while (!webSocketClient.isOpen()) {
                    ThreadUtil.safeSleep(reconnectTimeoutSeconds * 1000L);
                    if (webSocketClient.isClosed()) {
                        webSocketClient.reconnect();
                    }
                }
                log.info("Reconnected");
                isReconnecting = false;
            });
        }
    }

    public void onError(Throwable throwable) {
        log.error("Websocket error", throwable);
    }

    public void connect() {
        try {
            webSocketService.connect((s) -> {
            }, this::onError, this::onClose);
        }catch (ConnectException e) {
            throw new IllegalStateException("Can't connect to ws", e);
        }
    }
}
;