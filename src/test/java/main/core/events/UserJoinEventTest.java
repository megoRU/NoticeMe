package main.core.events;

import net.dv8tion.jda.api.entities.Message;
import net.dv8tion.jda.api.utils.messages.MessageCreateData;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class UserJoinEventTest {

    private static final String TEMPLATE = "%s %s the channel: %s\n%s";

    @Test
    void allowsOnlySubscriberMentions() {
        var notifications = UserJoinEvent.createNotifications(TEMPLATE, "**Member** @everyone",
                "has entered", "Voice <@123> <@&456> [label](https://example.com)", Set.of(789L));

        assertEquals(1, notifications.size());
        var notification = notifications.getFirst();
        assertTrue(notification.getAllowedMentions().isEmpty());
        assertTrue(notification.getMentionedRoles().isEmpty());
        assertEquals(Set.of("789"), notification.getMentionedUsers());
        assertFalse(notification.getContent().contains("@everyone"));
        assertFalse(notification.getContent().contains("<@123>"));
        assertFalse(notification.getContent().contains("<@&456>"));
        assertFalse(notification.getContent().contains("**Member**"));
        assertFalse(notification.getContent().contains("[label]("));
        assertTrue(notification.getContent().endsWith("<@789>"));
    }

    @Test
    void includesEverySubscriberOnceInBatchesWithinDiscordLimits() {
        Set<Long> subscriberIds = new LinkedHashSet<>();
        for (long id = 100000000000000000L; id < 100000000000000250L; id++) {
            subscriberIds.add(id);
        }

        List<MessageCreateData> notifications = UserJoinEvent.createNotifications(
                TEMPLATE, "Member", "has entered", "Voice", subscriberIds);

        assertTrue(notifications.size() > 1);
        for (MessageCreateData notification : notifications) {
            assertTrue(notification.getContent().length() <= Message.MAX_CONTENT_LENGTH);
            assertTrue(notification.getMentionedUsers().size() <= 100);
            assertTrue(notification.getContent().startsWith("Member has entered the channel: Voice\n"));
            for (String id : notification.getMentionedUsers()) {
                assertTrue(subscriberIds.remove(Long.valueOf(id)), "Unexpected or repeated subscriber " + id);
                assertTrue(notification.getContent().contains("<@" + id + ">"));
            }
        }
        assertTrue(subscriberIds.isEmpty());
    }
}
