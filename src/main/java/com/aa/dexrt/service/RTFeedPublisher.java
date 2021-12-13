package com.aa.dexrt.service;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.aa.dexrt.api.IRTDataVO;
import com.aa.dexrt.api.RTDataResponseVO;
import com.aa.dexrt.util.RTServerUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.WebSocketSession;

public class RTFeedPublisher <T, Q extends IRTDataVO> {
    static final Logger LOGGER = LoggerFactory.getLogger(RTFeedPublisher.class);

    private IFeedToVOTransformer<T, Q> transformer;

    public interface IFeedToVOTransformer<T, Q>{
        Q transform(T feedElement);
    }

    private final Map<String, Set<WebSocketSession>> sessionsMap = new HashMap<>();
    private final Map<String, Set<String>> sessionIdToInstruments = new HashMap<>();
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

    public RTFeedPublisher(IFeedToVOTransformer<T, Q> transformer) {
        this.transformer = transformer;
    }

    public void addSession(String instrument, WebSocketSession session){
        sessionIdToInstruments.putIfAbsent(session.getId(), new HashSet<>());
        sessionIdToInstruments.get(session.getId()).add(instrument);

        sessionsMap.putIfAbsent(instrument, Collections.synchronizedSet(new HashSet<>())); // yes synchronizedList is important.
        sessionsMap.get(instrument).add(session);
    }

    public void removeSession(WebSocketSession session){
        for (String instrument : sessionIdToInstruments.getOrDefault(session.getId(), Collections.emptySet())) {
            sessionsMap.get(instrument).remove(session);
        }

        sessionIdToInstruments.remove(session.getId());
    }

    public void onNewFeedUpdate(String instrument, T feedItem){
        executorService.execute(() -> respondToClients(instrument, feedItem));
    }

    private void respondToClients(String iraInstrument, T feedItem) {
        Set<WebSocketSession> webSocketSessions = sessionsMap.getOrDefault(iraInstrument, Collections.emptySet());
        synchronized (webSocketSessions) { // yes. while iterating we must synchronize with list being modified in removeSession() from another thread
            for (WebSocketSession session : webSocketSessions) {
                try {
                    respondToSession(iraInstrument, feedItem, transformer, session);
                } catch (Exception e) { // yes any exception! (IllegalStateException might be thrown)
                    LOGGER.error("Some exception raised: {}", e.getMessage());
                }
            }
        }
    }

    protected void respondToSession(String iraInstrument, T feedItem, IFeedToVOTransformer<T, Q> transformer, WebSocketSession session) throws IOException {
        RTDataResponseVO<Q> responseVO = new RTDataResponseVO<>(transformer.transform(feedItem), iraInstrument);
        session.sendMessage(RTServerUtil.toTextMessage(responseVO));
    }
}
