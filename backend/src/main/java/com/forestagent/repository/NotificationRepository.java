package com.forestagent.repository;

import com.forestagent.model.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from Notification n where n.id=:id")
    java.util.Optional<Notification> lock(@Param("id") long id);
    @Query("select n from Notification n where n.recommendation.plan.forest.isSample=:sample and (:unread=false or n.readAt is null)")
    Page<Notification> search(@Param("sample") boolean sample, @Param("unread") boolean unread, Pageable pageable);
}
