package main.controller;

import main.core.NoticeMeUtils;
import main.model.repository.GuildRepository;
import main.model.repository.LanguageRepository;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.requests.restaction.interactions.ReplyCallbackAction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class UpdateControllerTest {

    private final GuildRepository guilds = mock(GuildRepository.class);
    private final LanguageRepository languages = mock(LanguageRepository.class);
    private final UpdateController controller = new UpdateController(null, guilds, languages, null, null, null, null, null);
    private final Guild guild = mock(Guild.class);
    private final Member member = mock(Member.class);
    private final User user = mock(User.class);
    private final ReplyCallbackAction reply = mock(ReplyCallbackAction.class);

    @ParameterizedTest
    @ValueSource(strings = {"setup", "language", "delete"})
    void deniesAdministrativeCommandsToNonAdministrators(String command) {
        var event = mock(SlashCommandInteractionEvent.class);
        when(event.getName()).thenReturn(command);
        when(event.getGuild()).thenReturn(guild);
        when(guild.getId()).thenReturn("123");
        when(event.getMember()).thenReturn(member);
        when(event.getUser()).thenReturn(user);
        when(event.reply(anyString())).thenReturn(reply);
        when(reply.setEphemeral(true)).thenReturn(reply);

        controller.processEvent(event);

        verify(reply).queue();
        verifyNoInteractions(guilds, languages);
    }

    @Test
    void rechecksAdministratorPermissionWhenDeleteIsConfirmed() {
        var event = mock(ButtonInteractionEvent.class);
        when(event.getButton()).thenReturn(Button.danger(NoticeMeUtils.BUTTON_DELETE, "Delete"));
        when(event.getGuild()).thenReturn(guild);
        when(guild.getId()).thenReturn("123");
        when(event.getMember()).thenReturn(member);
        when(event.getUser()).thenReturn(user);
        when(event.reply(anyString())).thenReturn(reply);
        when(reply.setEphemeral(true)).thenReturn(reply);

        controller.processEvent(event);

        verify(reply).queue();
        verifyNoInteractions(guilds);
    }
}
