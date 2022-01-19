package com.aa.dexrt.client.example;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;

import com.aa.dexrt.api.request.DexrtRequest;
import com.aa.dexrt.api.request.InstrumentRequest;
import com.aa.dexrt.util.RTServerUtil;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;

/*
    ws ws://localhost:8081/realtime/v1
    {"operation":"ping"}

    {"operation":"subscribe", "instruments":[{"pair" : "SOLBNB",
                                                    tokenId="SOL_TOKEN_ID",
                                                    "quoteCurrencyTokenId"="BNB_TOKEN_ID",
                                                    "quoteCurrencyTokenId"="0.2",
                                                    "dexTokenId"="PANCAKE_DEX_ID"
                                                     },
                                                    {"pair" : "ADABUSD",
                                                    tokenId="ADA_TOKEN_ID",
                                                    "quoteCurrencyTokenId"="BUSD_TOKEN_ID",
                                                    "quoteCurrencyTokenId"="100",
                                                    "dexTokenId"="PANCAKE_DEX_ID"
                                                     }
                                                    ]}
*/
public class RTClientIntTestMain {
    public static void main(String[] args) throws ExecutionException, InterruptedException, IOException {
        WebSocketClient wsClient = new StandardWebSocketClient();

        CountDownLatch latch = new CountDownLatch(10000);
        SimpleClientWebSocketHandler handler = new SimpleClientWebSocketHandler(latch);
        WebSocketSession session = wsClient.doHandshake(handler, "ws://localhost:8081/realtime/v1").get();

//        session.sendMessage(RTServerUtil.toTextMessage(DexrtRequest.builder().operation("ping").build()));

        DexrtRequest subscribeRequest = DexrtRequest.builder()
                .operation("subscribe")
                .instruments(buildInstrumentRequestList())
                .build();
        session.sendMessage(RTServerUtil.toTextMessage(subscribeRequest));

        latch.await();
    }

    private static List<InstrumentRequest> buildInstrumentRequestList() {
        return List.of(
                InstrumentRequest.builder()
                        .pair("SOLBNB")
                        .tokenId("SOL_TOKEN_ID")
                        .amount(0.2)
                        .quoteCurrencyTokenId("BNB_TOKEN_ID")
                        .dex("PANCAKE")
                        .dexTokenId("PANCAKE_DEX_ID")
                        .build(),

                InstrumentRequest.builder()
                        .pair("SOLBUSD")
                        .tokenId("SOL_TOKEN_ID")
                        .amount(100)
                        .quoteCurrencyTokenId("BUSD_TOKEN_ID")
                        .dex("PANCAKE")
                        .dexTokenId("PANCAKE_DEX_ID")
                        .build(),

                InstrumentRequest.builder()
                        .pair("ADABNB")
                        .tokenId("ADA_TOKEN_ID")
                        .amount(0.2)
                        .quoteCurrencyTokenId("BNB_TOKEN_ID")
                        .dex("BISWAP")
                        .dexTokenId("BISWAP_DEX_ID")
                        .build(),

                InstrumentRequest.builder()
                        .pair("ADABUSD")
                        .tokenId("ADA_TOKEN_ID")
                        .amount(100)
                        .quoteCurrencyTokenId("BUSD_TOKEN_ID")
                        .dex("BISWAP")
                        .dexTokenId("BISWAP_DEX_ID")
                        .build()
        );
    }
}
