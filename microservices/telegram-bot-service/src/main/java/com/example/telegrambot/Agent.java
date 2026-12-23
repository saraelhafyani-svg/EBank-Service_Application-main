package com.example.telegrambot;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.web.bind.annotation.*;

@RestController
public class Agent {
    private final ChatClient chat;

    public Agent(ChatClient.Builder builder, ToolCallbackProvider tools) {
        this.chat = builder
                .defaultSystem("You are the E-Bank assistant. Answer only from tool results. "
                        + "If you do not have the information, say so. For credit requests, tell the user to send /credit.")
                .defaultToolCallbacks(tools)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(MessageWindowChatMemory.builder().build()).build())
                .build();
    }

    public String ask(String conversation, String question) {
        return chat.prompt().user(question)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversation))
                .call().content();
    }

    // Local test only: the service listens on 127.0.0.1
    @CrossOrigin(origins = "http://localhost:4200")
    @GetMapping("/chat")
    public String chat(@RequestParam String question) {
        return ask("rest", question);
    }
}
