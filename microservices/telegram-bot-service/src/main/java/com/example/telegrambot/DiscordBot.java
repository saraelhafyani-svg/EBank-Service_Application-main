package com.example.telegrambot;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.GatewayIntent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.List;

@Component
public class DiscordBot extends ListenerAdapter {
    private static final Logger log = LoggerFactory.getLogger(DiscordBot.class);
    private final Agent agent;
    private JDA jda;
    @Value("${DISCORD_BOT_TOKEN:}")
    private String token;
    @Value("${DISCORD_ALLOWED_USER_IDS:}")
    private List<String> allowed;

    public DiscordBot(Agent agent) { this.agent = agent; }

    @PostConstruct
    void start() {
        if (token.isBlank()) return;
        jda = JDABuilder.createLight(token, GatewayIntent.DIRECT_MESSAGES, GatewayIntent.MESSAGE_CONTENT)
                .addEventListeners(this).build();
    }

    @PreDestroy
    void stop() { if (jda != null) jda.shutdown(); }

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (event.getAuthor().isBot() || event.isFromGuild()) return;
        String user = event.getAuthor().getId();
        String question = event.getMessage().getContentRaw();
        if (question.isBlank()) return;
        String reply;
        try {
            reply = !allowed.contains(user) ? "Not authorized. Your ID: " + user
                    : agent.ask("discord-" + user, question);
        } catch (RuntimeException e) {
            log.error("Could not answer a Discord message", e);
            reply = "The assistant is not available.";
        }
        event.getChannel().sendMessage(reply.substring(0, Math.min(reply.length(), 2000))).queue();
    }
}
