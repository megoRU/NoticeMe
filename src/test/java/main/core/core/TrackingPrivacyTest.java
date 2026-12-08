package main.core.core;

import main.model.entity.Lock;
import main.model.repository.LockRepository;
import main.model.repository.NoticeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TrackingPrivacyTest {

    private final LockRepository locks = mock(LockRepository.class);
    private final NoticeRepository notices = mock(NoticeRepository.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final TrackingPrivacy privacy = new TrackingPrivacy(locks, notices, transactions);

    @Test
    void blocksTrackingUntilLocksAreLoadedSuccessfully() {
        when(locks.findAll()).thenThrow(new DataAccessResourceFailureException("DB unavailable"))
                .thenReturn(List.of(new Lock(7L, Lock.Locked.LOCKED)));

        assertTrue(privacy.isBlocked(7L));
        assertThrows(DataAccessResourceFailureException.class, privacy::loadLocks);
        assertEquals(TrackingPrivacy.SubscriptionResult.BLOCKED, privacy.subscribe(1L, 3L, 7L));
        verifyNoInteractions(notices);

        privacy.loadLocks();

        assertTrue(privacy.isBlocked(7L));
        assertFalse(privacy.isBlocked(8L));
    }

    @Test
    void updatesRegistryOnlyAfterLockAndSubscriptionDeletionCommit() {
        long guildId = 101L;
        long targetId = 102L;
        NoticeRegistry registry = NoticeRegistry.getInstance();
        registry.sub(guildId, 103L, targetId);
        var status = new SimpleTransactionStatus();
        when(transactions.getTransaction(any(TransactionDefinition.class))).thenReturn(status);
        doThrow(new DataAccessResourceFailureException("DB unavailable")).doNothing()
                .when(notices).deleteAllByUserTrackingId(Long.toString(targetId));
        privacy.loadLocks();

        try {
            assertThrows(DataAccessResourceFailureException.class, () -> privacy.lock(targetId));
            verify(transactions).rollback(status);
            assertFalse(privacy.isBlocked(targetId));
            assertNotNull(registry.getUser(guildId, targetId));

            privacy.lock(targetId);
            verify(transactions).commit(status);
            assertTrue(privacy.isBlocked(targetId));
            assertNull(registry.getUser(guildId, targetId));
        } finally {
            registry.removeGuild(guildId);
        }
    }
}
