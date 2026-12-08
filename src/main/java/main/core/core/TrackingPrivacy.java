package main.core.core;

import main.model.entity.Lock;
import main.model.entity.Server;
import main.model.entity.Subs;
import main.model.repository.LockRepository;
import main.model.repository.NoticeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.HashSet;
import java.util.Set;

@Service
public class TrackingPrivacy {

    private final LockRepository lockRepository;
    private final NoticeRepository noticeRepository;
    private final TransactionTemplate transaction;
    private final NoticeRegistry registry = NoticeRegistry.getInstance();
    private final Set<Long> lockedUsers = new HashSet<>();
    private boolean ready;

    public TrackingPrivacy(LockRepository lockRepository, NoticeRepository noticeRepository,
                           PlatformTransactionManager transactionManager) {
        this.lockRepository = lockRepository;
        this.noticeRepository = noticeRepository;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public synchronized void loadLocks() {
        ready = false;
        lockedUsers.clear();
        for (Lock lock : lockRepository.findAll()) {
            if (lock.getLocked() == Lock.Locked.LOCKED) {
                lockedUsers.add(lock.getUserId());
            }
        }
        ready = true;
    }

    public synchronized boolean isBlocked(long userId) {
        return !ready || lockedUsers.contains(userId);
    }

    public synchronized void lock(long userId) {
        transaction.executeWithoutResult(status -> {
            lockRepository.save(new Lock(userId, Lock.Locked.LOCKED));
            noticeRepository.deleteAllByUserTrackingId(Long.toString(userId));
        });
        lockedUsers.add(userId);
        registry.removeUserFromAllGuild(userId);
    }

    public synchronized void unlock(long userId) {
        lockRepository.deleteLockByUserId(userId);
        lockedUsers.remove(userId);
    }

    public synchronized SubscriptionResult subscribe(long guildId, long subscriberId, long targetId) {
        if (isBlocked(targetId)) {
            return SubscriptionResult.BLOCKED;
        }
        Server server = registry.getServer(guildId);
        if (server == null) {
            return SubscriptionResult.NO_NOTIFICATION_CHANNEL;
        }
        TrackingUser target = registry.getUser(guildId, targetId);
        if (target != null && target.getUserListSet().contains(subscriberId)) {
            return SubscriptionResult.ALREADY_SUBSCRIBED;
        }

        Subs subscription = new Subs();
        subscription.setServer(server);
        subscription.setUserId(subscriberId);
        subscription.setUserTrackingId(Long.toString(targetId));
        noticeRepository.save(subscription);
        registry.sub(guildId, subscriberId, targetId);
        return SubscriptionResult.SUBSCRIBED;
    }

    public enum SubscriptionResult {
        BLOCKED,
        NO_NOTIFICATION_CHANNEL,
        ALREADY_SUBSCRIBED,
        SUBSCRIBED
    }
}
