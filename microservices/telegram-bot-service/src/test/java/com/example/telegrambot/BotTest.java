package com.example.telegrambot;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Runs the bot against a local copy of the Telegram endpoints it uses. */
@ExtendWith(MockitoExtension.class)
class BotTest {
    @Mock
    private TelegramConversation conversation;
    private HttpServer telegram;
    private final List<String> calls = new ArrayList<>();
    private String updates = "[]";
    private int sendStatus = 200;

    @BeforeEach
    void start() throws IOException {
        telegram = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        telegram.createContext("/botTOKEN/", exchange -> {
            String method = exchange.getRequestURI().getPath().substring("/botTOKEN/".length());
            calls.add(method + " " + exchange.getRequestURI().getQuery() + " "
                    + new String(exchange.getRequestBody().readAllBytes()));
            byte[] body = (method.equals("getUpdates") ? "{\"ok\":true,\"result\":" + updates + "}"
                    : method.equals("getFile") ? "{\"ok\":true,\"result\":{\"file_path\":\"photos/big.jpg\"}}"
                    : "{\"ok\":true}").getBytes();
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(method.equals("sendMessage") ? sendStatus : 200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        telegram.createContext("/file/botTOKEN/photos/big.jpg", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "application/octet-stream");
            exchange.sendResponseHeaders(200, 3);
            exchange.getResponseBody().write(new byte[]{1, 2, 3});
            exchange.close();
        });
        telegram.start();
    }

    @AfterEach
    void stop() { telegram.stop(0); }

    private Bot bot(String token) {
        return new Bot(conversation, token, "http://localhost:" + telegram.getAddress().getPort());
    }

    private static String message(int id, String type, String text) {
        return "{\"update_id\":%d,\"message\":{\"chat\":{\"id\":7,\"type\":\"%s\"},\"text\":\"%s\"}}".formatted(id, type, text);
    }

    private long count(String method) { return calls.stream().filter(c -> c.startsWith(method + " ")).count(); }

    @Test
    void doesNothingWithoutAToken() {
        bot("").poll();
        assertTrue(calls.isEmpty());
    }

    @Test
    void answersPrivateMessagesOnlyAndMovesTheOffset() {
        updates = "[" + message(10, "private", "/id") + "," + message(11, "group", "/id") + "]";
        when(conversation.answer(7, "/id")).thenReturn("Your chat ID: 7");
        Bot bot = bot("TOKEN");

        bot.poll();
        updates = "[]";
        bot.poll();

        assertEquals(1, count("sendMessage"));
        assertTrue(calls.get(calls.size() - 1).contains("offset=12"), calls.toString());
    }

    @Test
    void showsTypingWhileTheAiWorks() {
        updates = "[" + message(1, "private", "List the customers") + "]";
        when(conversation.mayUseAi(7)).thenReturn(true);
        when(conversation.answer(anyLong(), anyString())).thenReturn("ok");
        bot("TOKEN").poll();
        assertEquals(1, count("sendChatAction"));
    }

    @Test
    void sendsTheLargestPhotoToTheAi() {
        updates = PHOTO;
        when(conversation.mayUseAi(7)).thenReturn(true);
        when(conversation.answerPhoto(7, "What is it?", new byte[]{1, 2, 3})).thenReturn("A cheque");
        bot("TOKEN").poll();

        assertTrue(calls.stream().anyMatch(c -> c.startsWith("getFile file_id=big")), calls.toString());
        assertTrue(calls.get(calls.size() - 1).contains("A cheque"));
    }

    @Test
    void refusesPhotosFromUnknownChats() {
        updates = PHOTO;
        bot("TOKEN").poll();
        verify(conversation, never()).answerPhoto(anyLong(), any(), any());
        assertEquals(0, count("getFile"));
    }

    private static final String PHOTO = "[{\"update_id\":1,\"message\":{\"chat\":{\"id\":7,\"type\":\"private\"},"
            + "\"caption\":\"What is it?\",\"photo\":[{\"file_id\":\"small\"},{\"file_id\":\"big\"}]}}]";

    @Test
    void shortensLongAnswers() {
        updates = "[" + message(1, "private", "hello") + "]";
        when(conversation.answer(7, "hello")).thenReturn("x".repeat(5000));
        bot("TOKEN").poll();

        String sent = calls.stream().filter(c -> c.startsWith("sendMessage")).findFirst().orElseThrow();
        assertTrue(sent.contains("x".repeat(4096)));
        assertFalse(sent.contains("x".repeat(4097)));
    }

    @Test
    void oneFailedAnswerDoesNotStopTheOthers() {
        updates = "[" + message(1, "private", "a") + "," + message(2, "private", "b") + "]";
        when(conversation.answer(anyLong(), anyString())).thenThrow(new IllegalStateException("down")).thenReturn("ok");
        sendStatus = 500;

        assertDoesNotThrow(() -> bot("TOKEN").poll());
        assertEquals(2, count("sendMessage"));
    }
}
