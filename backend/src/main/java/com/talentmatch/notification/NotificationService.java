package com.talentmatch.notification;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.talentmatch.common.exception.BadRequestException;
import com.talentmatch.common.exception.NotFoundException;
import com.talentmatch.common.web.PageResponse;
import com.talentmatch.common.web.Paging;
import com.talentmatch.security.AuthenticatedUser;
import com.talentmatch.user.User;

@Service
public class NotificationService {

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    /** Created inside the business transaction: committed or rolled back with the event. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void notify(User recipient, NotificationType type, String message, String link) {
        notifications.save(new Notification(recipient, type, message, link));
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(AuthenticatedUser me, boolean unreadOnly, int page, int size) {
        if (page < 0 || size < 1 || size > Paging.MAX_SIZE) {
            throw new BadRequestException("Invalid page or size");
        }
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return PageResponse.of(unreadOnly
            ? notifications.findByRecipientIdAndReadFalse(me.id(), pageable)
            : notifications.findByRecipientId(me.id(), pageable), NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount(AuthenticatedUser me) {
        return notifications.countByRecipientIdAndReadFalse(me.id());
    }

    @Transactional
    public NotificationResponse markRead(Long id, AuthenticatedUser me) {
        Notification n = findOwn(id, me);
        n.markRead();
        return NotificationResponse.from(n);
    }

    @Transactional
    public int markAllRead(AuthenticatedUser me) {
        return notifications.markAllRead(me.id());
    }

    @Transactional
    public void delete(Long id, AuthenticatedUser me) {
        notifications.delete(findOwn(id, me));
    }

    private Notification findOwn(Long id, AuthenticatedUser me) {
        return notifications.findByIdAndRecipientId(id, me.id())
            .orElseThrow(() -> new NotFoundException("Notification not found"));
    }
}