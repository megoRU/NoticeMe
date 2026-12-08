package main.core.events;

import lombok.AllArgsConstructor;
import main.config.BotStartConfig;
import main.core.core.TrackingPrivacy;
import main.jsonparser.ParserClass;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@AllArgsConstructor
public class SubCommand {

    private static final ParserClass jsonParsers = new ParserClass();

    private final TrackingPrivacy trackingPrivacy;

    public void sub(@NotNull SlashCommandInteractionEvent event) {
        var guildIdString = Objects.requireNonNull(event.getGuild()).getId();
        var guildIdLong = event.getGuild().getIdLong();
        var user = event.getUser();

        event.deferReply().setEphemeral(true).queue();

        User userDest = event.getOption("user", OptionMapping::getAsUser);

        if (userDest == null) {
            event.getHook().sendMessage("user is null").setEphemeral(true).queue();
            return;
        } else if (userDest.getIdLong() == user.getIdLong()) {
            String yourself = jsonParsers.getTranslation("yourself", guildIdString);
            event.getHook().sendMessage(yourself).setEphemeral(true).queue();
            return;
        } else if (userDest.isBot()) {
            String bot = jsonParsers.getTranslation("bot", guildIdString);
            event.getHook().sendMessage(bot).setEphemeral(true).queue();
            return;
        }

        String response = switch (trackingPrivacy.subscribe(guildIdLong, user.getIdLong(), userDest.getIdLong())) {
            case BLOCKED -> jsonParsers.getTranslation("cannot_sub_to_this_user", guildIdString);
            case ALREADY_SUBSCRIBED -> jsonParsers.getTranslation("you_already_tracked", guildIdString);
            case NO_NOTIFICATION_CHANNEL -> String.format(jsonParsers.getTranslation("you_cannot_set_channel", guildIdString),
                    BotStartConfig.getCommandId("check"));
            case SUBSCRIBED -> String.format(jsonParsers.getTranslation("now_you_will_receive", guildIdString), userDest.getIdLong());
        };
        event.getHook().sendMessage(response).setEphemeral(true).queue();
    }
}
