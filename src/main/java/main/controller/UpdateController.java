package main.controller;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import main.core.NoticeMeUtils;
import main.core.events.*;
import main.jsonparser.ParserClass;
import main.model.repository.*;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.events.guild.GuildJoinEvent;
import net.dv8tion.jda.api.events.guild.GuildLeaveEvent;
import net.dv8tion.jda.api.events.guild.voice.GuildVoiceUpdateEvent;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.interactions.callbacks.IReplyCallback;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Getter
@AllArgsConstructor
@Slf4j
@Component
public class UpdateController {

    private static final ParserClass translations = new ParserClass();

    //REPO
    private final NoticeRepository noticeRepository;
    private final GuildRepository guildRepository;
    private final LanguageRepository languageRepository;
    private final GenderRepository genderRepository;
    private final LockCommand lockCommand;
    private final UnlockCommand unlockCommand;
    private final SubCommand subCommand;
    private final UserJoinEvent userJoinEvent;

    public void processEvent(Object event) {
        distributeEventsByType(event);
    }

    private void distributeEventsByType(Object event) {
        if (event instanceof SlashCommandInteractionEvent slashCommandInteractionEvent) {
            log.info(slashCommandInteractionEvent.getName());
            slashEvent(slashCommandInteractionEvent);
        } else if (event instanceof GuildVoiceUpdateEvent guildVoiceUpdateEvent) {
            userJoinChannelEvent(guildVoiceUpdateEvent);
        } else if (event instanceof ButtonInteractionEvent buttonInteractionEvent) {
            log.info(buttonInteractionEvent.getButton().getLabel());
            buttonEvent(buttonInteractionEvent);
        } else if (event instanceof GuildJoinEvent guildJoinEvent) {
            joinEvent(guildJoinEvent);
        } else if (event instanceof GuildLeaveEvent guildLeaveEvent) {
            leaveEvent(guildLeaveEvent);
        }
    }

    private void slashEvent(@NotNull SlashCommandInteractionEvent event) {
        if (event.getUser().isBot()) return;

        switch (event.getName()) {
            case "help" -> {
                HelpCommand helpCommand = new HelpCommand();
                helpCommand.help(event);
            }
            case "language" -> {
                if (requireAdministrator(event)) {
                    new LanguageCommand(languageRepository).language(event);
                }
            }
            case "lock" -> lockCommand.lock(event);
            case "unlock" -> unlockCommand.unlock(event);
            case "donate" -> {
                DonateCommand donateCommand = new DonateCommand();
                donateCommand.donate(event);
            }
            case "delete" -> {
                if (requireAdministrator(event)) {
                    new DeleteCommand().delete(event);
                }
            }
            case "gender" -> {
                GenderCommand genderCommand = new GenderCommand(genderRepository);
                genderCommand.gender(event);
            }
            case "list" -> {
                ListCommand listCommand = new ListCommand();
                listCommand.list(event);
            }
            case "setup" -> {
                if (requireAdministrator(event)) {
                    new SetupCommand(guildRepository).setup(event);
                }
            }
            case "sub" -> subCommand.sub(event);
            case "unsub" -> {
                UnSubCommand unSubCommand = new UnSubCommand(noticeRepository);
                unSubCommand.unsub(event);
            }
            case "unsub-v2" -> {
                UnSubCommand unSubCommand = new UnSubCommand(noticeRepository);
                unSubCommand.unsubV2(event);
            }
            case "check" -> {
                Check check = new Check();
                check.permission(event);
            }
        }
    }

    private void buttonEvent(@NotNull ButtonInteractionEvent event) {
        if (event.getUser().isBot()) return;
        if (event.getGuild() == null) return;

        String buttonId = event.getButton().getCustomId();

        if (Objects.equals(buttonId, NoticeMeUtils.BUTTON_DELETE) && requireAdministrator(event)) {
            DeleteButton deleteButton = new DeleteButton(guildRepository);
            deleteButton.delete(event);
        }
    }

    private boolean requireAdministrator(IReplyCallback event) {
        var guild = event.getGuild();
        var member = event.getMember();
        if (guild != null && member != null && member.hasPermission(Permission.ADMINISTRATOR)) {
            return true;
        }

        String guildId = guild == null ? "" : guild.getId();
        event.reply(translations.getTranslation("administrator_required", guildId)).setEphemeral(true).queue();
        return false;
    }

    private void joinEvent(@NotNull GuildJoinEvent event) {
        JoinEvent joinEvent = new JoinEvent();
        joinEvent.join(event);
    }

    private void leaveEvent(@NotNull GuildLeaveEvent event) {
        LeaveEvent leaveEvent = new LeaveEvent();
        leaveEvent.leave(event);
    }

    private void userJoinChannelEvent(@NotNull GuildVoiceUpdateEvent event) {
        if (event.getMember().getUser().isBot()) return;
        if (event.getChannelJoined() == null) return;

        userJoinEvent.userJoin(event);
    }
}
