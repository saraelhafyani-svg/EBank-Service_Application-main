package com.example.telegrambot;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;

/** The AI assistant shared by the web page, Telegram and Discord. */
@Service
public class Agent {
    private final ChatClient chat;

    public Agent(ChatClient.Builder builder, ToolCallbackProvider tools) {
        this.chat = builder
                .defaultSystem("You are the E-Bank assistant. Answer only from tool results, in the user's language. "
                        + "If you do not have the information, say so. For credit requests, tell the user to send /credit.")
                .defaultToolCallbacks(tools)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(MessageWindowChatMemory.builder().build()).build())
                .build();
    }

    /** One memory per conversation id, so two users never share their context. */
    public String ask(String conversation, String question) {
        return chat.prompt().user(question)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversation))
                .call().content();
    }
}
