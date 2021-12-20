package com.aa.dexrt.client.example;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;

import com.aa.dexrt.api.ClientRequestVO;
import com.aa.dexrt.util.RTServerUtil;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;

/*
    ws ws://localhost:8081/realtime/v1
    {"operation":"ping"}

    {"operation":"subscribeBid", "pairs":["SOLBNB", "SOLBUSD", "ADABNB", "ADABUSD"], "amount" : {"BNB" : 0.2, "BUSD" : 100.0}}

    {"operation":"subscribeAsk", "pairs":["SOLBNB", "SOLBUSD", "ADABNB", "ADABUSD"], "amount" : {"BNB" : 0.2, "BUSD" : 100.0}}

    {"operation":"subscribeBidAsk", "pairs":["SOLBNB", "SOLBUSD", "ADABNB", "ADABUSD"], "amount" : {"BNB" : 0.2, "BUSD" : 100.0}}
*/
public class RTClientIntTestMain {
    public static void main(String[] args) throws ExecutionException, InterruptedException, IOException {
        WebSocketClient wsClient = new StandardWebSocketClient();

        CountDownLatch latch = new CountDownLatch(30);
        SimpleClientWebSocketHandler handler = new SimpleClientWebSocketHandler(latch);
        WebSocketSession session = wsClient.doHandshake(handler, "ws://localhost:8081/realtime/v1").get();

        ClientRequestVO subscribeRequest = ClientRequestVO.builder()
                .operation("subscribeBidAsk")
                .dex("pancakeswap")
                .pairs(List.of("SOLBNB", "SOLBUSD", "ADABNB", "ADABUSD"))
                .amount(Map.of("BNB", 0.2, "BUSD", 100))
                .build();
        session.sendMessage(RTServerUtil.toTextMessage(subscribeRequest));

        latch.await();
    }
}
