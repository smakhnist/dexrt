package com.aa.dexrt.service.blockchain;

import lombok.extern.slf4j.Slf4j;
import org.java_websocket.framing.CloseFrame;
import org.web3j.protocol.websocket.WebSocketClient;

import java.net.URI;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Created by katerina on 14-Jan-2022.
 */
@Slf4j
public class BlockchainWebSocketClient extends WebSocketClient {
    private final long reconnectTimeoutSeconds;
    private final ScheduledExecutorService reconnectExecutor;
    private final AtomicReference<ScheduledFuture<?>> reconnectFutureRef = new AtomicReference<>();
    private final AtomicBoolean isClosed = new AtomicBoolean();

    public BlockchainWebSocketClient(URI serverUri, Map<String, String> httpHeaders, long reconnectTimeoutSeconds) {
        super(serverUri, httpHeaders);
        this.reconnectTimeoutSeconds = reconnectTimeoutSeconds;
        this.reconnectExecutor = Executors.newSingleThreadScheduledExecutor();
    }

    private void doReconnect() {
        if (isClosed.get()) return;

        log.warn("Websocket connection closed. Attempt to reconnect");
        ScheduledFuture<?> reconnectFuture = reconnectFutureRef.getAndSet(null);
        if (reconnectFuture != null) {
            reconnectFuture.cancel(true);
        }
        reconnectFutureRef.set(reconnectExecutor.schedule(new Runnable() {
            @Override
            public void run() {
                try {
                    log.info("Try to reconnect");
                    while (!reconnectBlocking()) {
                        if (isClosed.get()) break;

                        reconnectFutureRef.set(reconnectExecutor.schedule(this, reconnectTimeoutSeconds, TimeUnit.SECONDS));
                    }
                    reconnectFutureRef.set(null);
                } catch (InterruptedException ignored) {
                }
            }
        }, reconnectTimeoutSeconds, TimeUnit.SECONDS));
    }

    @Override
    public void close() {
        super.close();
        if (isClosed.compareAndSet(false, true)) {
            ScheduledFuture<?> reconnectFuture = reconnectFutureRef.getAndSet(null);
            if (reconnectFuture != null) {
                reconnectFuture.cancel(true);
            }
            reconnectExecutor.shutdown();
        }
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
        if (remote || code != CloseFrame.NORMAL) {
            doReconnect();
        }
        super.onClose(code, reason, remote);
    }
}
