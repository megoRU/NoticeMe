package main.core.events;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.core.core.TrackingPrivacy;
import main.jsonparser.ParserClass;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@AllArgsConstructor
@Slf4j
public class LockCommand {

    private static final ParserClass jsonParsers = new ParserClass();

    private final TrackingPrivacy trackingPrivacy;

    public void lock(@NotNull SlashCommandInteractionEvent event) {
        var user = event.getUser();
        var guildIdString = Objects.requireNonNull(event.getGuild()).getId();

        event.deferReply().setEphemeral(true).queue();

        String replyKey = "lock";
        try {
            trackingPrivacy.lock(user.getIdLong());
        } catch (RuntimeException e) {
            log.error("Failed to lock tracking for user {}", user.getId(), e);
            replyKey = "tracking_change_failed";
        }

        event.getHook().sendMessage(jsonParsers.getTranslation(replyKey, guildIdString)).setEphemeral(true).queue();
    }
}
