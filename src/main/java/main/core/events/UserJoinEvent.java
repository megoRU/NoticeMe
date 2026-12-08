package main.core.events;

import jakarta.annotation.Nullable;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import main.config.BotStartConfig;
import main.core.core.NoticeRegistry;
import main.core.core.TrackingPrivacy;
import main.core.core.TrackingUser;
import main.jsonparser.ParserClass;
import main.model.entity.Gender;
import main.model.entity.Server;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.entities.channel.concrete.VoiceChannel;
import net.dv8tion.jda.api.entities.channel.unions.AudioChannelUnion;
import net.dv8tion.jda.api.events.guild.voice.GuildVoiceUpdateEvent;
import net.dv8tion.jda.api.utils.messages.MessageCreateBuilder;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@Slf4j
@AllArgsConstructor
public class UserJoinEvent {

    private static final ParserClass jsonParsers = new ParserClass();
    private final static NoticeRegistry instance = NoticeRegistry.getInstance();
    private static final int MAX_USER_MENTIONS = 100;

    private final TrackingPrivacy trackingPrivacy;

    public void userJoin(@NotNull GuildVoiceUpdateEvent event) {
        Guild guild = event.getGuild();
        Member eventMember = event.getMember();
        User user = eventMember.getUser();
        String userId = user.getId();
        Long userIdLong = user.getIdLong();
        if (trackingPrivacy.isBlocked(userIdLong)) return;

        try {
            VoiceChannel voiceChannel = getAsChannel(event.getChannelJoined());
            if (voiceChannel == null) return;

            String name = voiceChannel.getName();
            Member selfMember = guild.getSelfMember();
            boolean hasPermissionViewChannel = selfMember.hasPermission(voiceChannel, Permission.VIEW_CHANNEL);

            if (!hasPermissionViewChannel || name.contains("AFK")) return;

            TrackingUser instanceUser = instance.getUser(guild.getIdLong(), userIdLong);
            if (instanceUser == null) return;
            Set<Long> subscriberIds = instanceUser.getUserListSet();
            if (subscriberIds.isEmpty() || instanceUser.hasUserJoin()) return;

            Server server = instance.getServer(guild.getIdLong());
            if (server == null) return;

            TextChannel textChannel = guild.getTextChannelById(server.getTextChannelId());
            if (textChannel == null || !selfMember.hasPermission(textChannel, Permission.VIEW_CHANNEL, Permission.MESSAGE_SEND)) {
                return;
            }

            Gender.GenderType genderType = BotStartConfig.getMapGenders().get(userId);
            String genderKey = genderType == Gender.GenderType.FEMALE ? "user_enter_female" : "user_enter_male";
            String genderText = jsonParsers.getTranslation(genderKey, guild.getId());
            String template = jsonParsers.getTranslation("user_enter_to_channel", guild.getId());
            for (MessageCreateData notification : createNotifications(template, eventMember.getEffectiveName(), genderText, name, subscriberIds)) {
                textChannel.sendMessage(notification)
                        .setCheck(() -> !trackingPrivacy.isBlocked(userIdLong))
                        .queue(null, error -> {
                            if (!trackingPrivacy.isBlocked(userIdLong)) {
                                log.warn("Failed to send voice notification to channel {}", textChannel.getId(), error);
                            }
                        });
            }
        } catch (Exception e) {
            log.error("UserJoinEvent: ", e);
        }
    }

    static List<MessageCreateData> createNotifications(String template, String memberName, String genderText,
                                                        String channelName, Set<Long> subscriberIds) {
        String header = String.format(template, escapeText(memberName), genderText, escapeText(channelName), "")
                .stripTrailing() + "\n";
        List<MessageCreateData> notifications = new ArrayList<>();
        StringBuilder content = new StringBuilder(header);
        List<String> mentions = new ArrayList<>();

        for (long subscriberId : subscriberIds) {
            String id = Long.toUnsignedString(subscriberId);
            String mention = "<@" + id + ">";
            if (mentions.size() == MAX_USER_MENTIONS ||
                    (!mentions.isEmpty() && content.length() + 2 + mention.length() > Message.MAX_CONTENT_LENGTH)) {
                notifications.add(buildNotification(content.toString(), mentions));
                content.setLength(header.length());
                mentions.clear();
            }
            if (!mentions.isEmpty()) {
                content.append(", ");
            }
            content.append(mention);
            mentions.add(id);
        }
        if (!mentions.isEmpty()) {
            notifications.add(buildNotification(content.toString(), mentions));
        }
        return notifications;
    }

    private static String escapeText(String text) {
        StringBuilder escaped = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            if ("\\`*_~|>#[]()+-.!".indexOf(character) >= 0) {
                escaped.append('\\');
            }
            escaped.append(character);
            if (character == '<' || character == '@') {
                escaped.append('\u200B');
            }
        }
        return escaped.toString();
    }

    private static MessageCreateData buildNotification(String content, List<String> mentions) {
        return new MessageCreateBuilder()
                .setContent(content)
                .setAllowedMentions(Set.of())
                .mentionUsers(mentions)
                .build();
    }

    @Nullable
    private VoiceChannel getAsChannel(AudioChannelUnion audioChannelUnion) {
        if (audioChannelUnion instanceof VoiceChannel) return audioChannelUnion.asVoiceChannel();
        else {
            log.info("{} is not a VoiceChannel!", audioChannelUnion.getName());
            return null;
        }
    }
}
